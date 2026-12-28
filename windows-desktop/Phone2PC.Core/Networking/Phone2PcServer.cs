using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Net.WebSockets;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using Phone2PC.Core.Input;
using Phone2PC.Core.Protocol;
using Phone2PC.Core.Security;

namespace Phone2PC.Core.Networking;

public sealed record ConnectedDeviceInfo(
    string DeviceId,
    string DeviceName,
    string Transport,
    DateTimeOffset ConnectedAt
);

public sealed record ReceivedTextRecord(
    string Id,
    string Source,
    string Text,
    string DeviceName,
    string TargetWindow,
    DateTimeOffset Timestamp
);

public sealed class Phone2PcServer : IDisposable
{
    private readonly ITextInjector _injector;
    private readonly DeduplicationCache _dedup = new();
    private readonly DocumentChunkAssembler _chunks = new();
    private readonly JsonSerializerOptions _jsonOptions = new() { PropertyNamingPolicy = null };

    private CancellationTokenSource? _cts;
    private TcpListener? _tcpListener;
    private UdpClient? _udpResponder;
    private readonly List<WebSocket> _activeSockets = new();
    private readonly Dictionary<WebSocket, ConnectedDeviceInfo> _socketDevices = new();
    private readonly Dictionary<WebSocket, SemaphoreSlim> _sendLocks = new();
    private readonly object _socketsLock = new();

    public string PcId { get; private set; } = string.Empty;
    public string PcName { get; private set; } = Environment.MachineName;
    public int Port { get; private set; } = 49215;
    public int DiscoveryPort { get; } = 49216;
    public string AuthToken { get; private set; } = string.Empty;
    public string EncKeyBase64 { get; private set; } = string.Empty;
    public string RoomId { get; private set; } = string.Empty;
    public string RelayUrl { get; private set; } = string.Empty;

    public bool IsTypingPaused { get; set; }
    public bool LiveTypingEnabled { get; set; } = true;
    public int ClipboardThreshold { get; set; } = 250;

    public event Action<ConnectedDeviceInfo?>? ConnectionChanged;
    public event Action<string>? RelayStatusChanged;
    public event Action<ReceivedTextRecord>? TextReceived;
    public event Action<string>? LogMessage;

    public Phone2PcServer(ITextInjector injector)
    {
        _injector = injector;
    }

    public void Configure(
        string pcId,
        string pcName,
        int port,
        string token,
        string encKeyBase64,
        string roomId,
        string relayUrl)
    {
        PcId = pcId;
        PcName = pcName;
        Port = port;
        AuthToken = token;
        EncKeyBase64 = encKeyBase64;
        RoomId = roomId;
        RelayUrl = relayUrl;
    }

    public PairingPayload BuildPairingPayload()
    {
        var normalizedRelay = NormalizeRelayUrl(RelayUrl);
        return new PairingPayload
        {
            Version = 1,
            PcId = PcId,
            PcName = PcName,
            LanUrls = GetLocalIPv4Addresses().Select(ip => $"ws://{ip}:{Port}/ws").ToList(),
            RelayUrl = string.IsNullOrWhiteSpace(normalizedRelay) ? null : normalizedRelay,
            RoomId = string.IsNullOrWhiteSpace(RoomId) ? null : RoomId.Trim(),
            Token = AuthToken,
            EncKey = EncKeyBase64
        };
    }

    public static string NormalizeRelayUrl(string? raw)
    {
        var trimmed = (raw ?? string.Empty).Trim();
        if (string.IsNullOrEmpty(trimmed)) return string.Empty;

        if (trimmed.StartsWith("https://", StringComparison.OrdinalIgnoreCase))
            trimmed = "wss://" + trimmed["https://".Length..];
        else if (trimmed.StartsWith("http://", StringComparison.OrdinalIgnoreCase))
            trimmed = "ws://" + trimmed["http://".Length..];
        else if (!trimmed.StartsWith("wss://", StringComparison.OrdinalIgnoreCase) &&
                 !trimmed.StartsWith("ws://", StringComparison.OrdinalIgnoreCase))
            trimmed = "wss://" + trimmed;

        trimmed = trimmed.TrimEnd('/');
        if (!trimmed.EndsWith("/ws", StringComparison.OrdinalIgnoreCase))
            trimmed += "/ws";

        return trimmed;
    }

    public void Start()
    {
        Stop();
        _cts = new CancellationTokenSource();
        var ct = _cts.Token;

        _tcpListener = new TcpListener(IPAddress.Any, Port);
        _tcpListener.Start();
        LogMessage?.Invoke($"LAN WebSocket server listening on port {Port}");

        _ = Task.Run(() => AcceptTcpLoopAsync(_tcpListener, ct), ct);
        _ = Task.Run(() => RunUdpDiscoveryResponderAsync(ct), ct);

        if (!string.IsNullOrWhiteSpace(RelayUrl) && !string.IsNullOrWhiteSpace(RoomId))
        {
            RelayStatusChanged?.Invoke("Connecting to Encrypted Relay…");
            _ = Task.Run(() => RunRelayClientLoopAsync(ct), ct);
        }
        else
        {
            RelayStatusChanged?.Invoke("Not configured — LAN / Hotspot only");
        }
    }

    public void Stop()
    {
        _cts?.Cancel();
        try { _tcpListener?.Stop(); } catch { }
        try { _udpResponder?.Dispose(); } catch { }
        DisconnectAllClients();
    }

    public void DisconnectAllClients()
    {
        List<WebSocket> snapshot;
        lock (_socketsLock)
        {
            snapshot = _activeSockets.ToList();
            _activeSockets.Clear();
            _socketDevices.Clear();
            _sendLocks.Clear();
        }
        foreach (var ws in snapshot)
        {
            try
            {
                if (ws.State == WebSocketState.Open)
                    ws.CloseAsync(WebSocketCloseStatus.NormalClosure, "Disconnected by PC", CancellationToken.None).Wait(500);
                ws.Dispose();
            }
            catch { }
        }
        ConnectionChanged?.Invoke(null);
    }

    public async Task BroadcastStatusAsync()
    {
        var normalizedRelay = NormalizeRelayUrl(RelayUrl);
        var status = new InnerMessage
        {
            Id = Guid.NewGuid().ToString(),
            Seq = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds(),
            MsgType = "pc_status",
            Paused = IsTypingPaused,
            LiveTypingEnabled = LiveTypingEnabled,
            ActiveWindowTitle = _injector.GetActiveWindowTitle(),
            RelayUrl = string.IsNullOrWhiteSpace(normalizedRelay) ? null : normalizedRelay,
            RoomId = string.IsNullOrWhiteSpace(RoomId) ? null : RoomId.Trim()
        };
        List<WebSocket> snapshot;
        lock (_socketsLock) { snapshot = _activeSockets.ToList(); }
        foreach (var ws in snapshot)
        {
            try
            {
                await SendEncryptedAsync(ws, status, CancellationToken.None);
            }
            catch (Exception ex)
            {
                LogMessage?.Invoke($"Status broadcast skipped: {ex.Message}");
            }
        }
    }

    private async Task AcceptTcpLoopAsync(TcpListener listener, CancellationToken ct)
    {
        while (!ct.IsCancellationRequested)
        {
            try
            {
                var client = await listener.AcceptTcpClientAsync(ct);
                _ = Task.Run(() => HandleIncomingTcpClientAsync(client, ct), ct);
            }
            catch (OperationCanceledException) { break; }
            catch (Exception ex)
            {
                LogMessage?.Invoke($"TCP accept warning: {ex.Message}");
            }
        }
    }

    private async Task HandleIncomingTcpClientAsync(TcpClient tcpClient, CancellationToken ct)
    {
        var remoteEndpoint = tcpClient.Client.RemoteEndPoint?.ToString() ?? "unknown";
        using (tcpClient)
        {
            try
            {
                tcpClient.NoDelay = true;
                using var stream = tcpClient.GetStream();
                using var headerBuffer = new MemoryStream();
                var temp = new byte[2048];
                string requestText = string.Empty;
                while (headerBuffer.Length < 16 * 1024)
                {
                    var read = await stream.ReadAsync(temp, 0, temp.Length, ct);
                    if (read <= 0) return;
                    headerBuffer.Write(temp, 0, read);
                    requestText = Encoding.UTF8.GetString(headerBuffer.GetBuffer(), 0, (int)headerBuffer.Length);
                    if (requestText.Contains("\r\n\r\n", StringComparison.Ordinal))
                        break;
                }

                var headerSection = requestText.Split("\r\n\r\n", 2)[0];
                var lines = headerSection.Split("\r\n", StringSplitOptions.RemoveEmptyEntries);
                var secKey = lines
                    .FirstOrDefault(l => l.StartsWith("Sec-WebSocket-Key:", StringComparison.OrdinalIgnoreCase))
                    ?.Split(':', 2)[1]
                    .Trim();

                if (string.IsNullOrEmpty(secKey))
                {
                    var badResp = Encoding.ASCII.GetBytes("HTTP/1.1 400 Bad Request\r\nConnection: close\r\n\r\n");
                    await stream.WriteAsync(badResp, ct);
                    LogMessage?.Invoke($"Rejected non-WebSocket request from {remoteEndpoint}");
                    return;
                }

                var acceptHash = Convert.ToBase64String(
                    SHA1.HashData(Encoding.UTF8.GetBytes(secKey + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"))
                );
                var handshakeResponse =
                    "HTTP/1.1 101 Switching Protocols\r\n" +
                    "Connection: Upgrade\r\n" +
                    "Upgrade: websocket\r\n" +
                    $"Sec-WebSocket-Accept: {acceptHash}\r\n\r\n";

                await stream.WriteAsync(Encoding.ASCII.GetBytes(handshakeResponse), ct);
                await stream.FlushAsync(ct);
                LogMessage?.Invoke($"WebSocket connected from {remoteEndpoint}");
                using var webSocket = WebSocket.CreateFromStream(stream, isServer: true, subProtocol: null, TimeSpan.FromSeconds(25));
                await HandleWebSocketSessionAsync(webSocket, "Wi-Fi LAN", ct);
            }
            catch (OperationCanceledException) { }
            catch (Exception ex)
            {
                LogMessage?.Invoke($"Client session closed ({remoteEndpoint}): {ex.Message}");
            }
        }
    }

    private async Task RunRelayClientLoopAsync(CancellationToken ct)
    {
        var normalizedUrl = NormalizeRelayUrl(RelayUrl);
        if (!Uri.TryCreate(normalizedUrl, UriKind.Absolute, out var relayUri) ||
            (relayUri.Scheme != "wss" && relayUri.Scheme != "ws"))
        {
            RelayStatusChanged?.Invoke("Invalid Relay URL — use wss://your-relay/ws");
            LogMessage?.Invoke($"Invalid Relay URL: {RelayUrl}");
            return;
        }

        var attempt = 0;
        while (!ct.IsCancellationRequested)
        {
            try
            {
                using var ws = new ClientWebSocket();
                ws.Options.KeepAliveInterval = TimeSpan.FromSeconds(20);
                RelayStatusChanged?.Invoke("Connecting to Encrypted Relay…");
                await ws.ConnectAsync(relayUri, ct);
                var join = new WireEnvelope
                {
                    Version = 1,
                    Type = "relay_join",
                    RoomId = RoomId.Trim(),
                    Role = "pc"
                };
                await SendRawAsync(ws, JsonSerializer.Serialize(join, _jsonOptions), ct);
                RelayStatusChanged?.Invoke("Relay online — ready for mobile data & different networks");
                LogMessage?.Invoke($"Connected to Encrypted Relay ({normalizedUrl})");
                attempt = 0;
                await HandleWebSocketSessionAsync(ws, "Encrypted Relay", ct);
            }
            catch (OperationCanceledException) { break; }
            catch (Exception ex)
            {
                RelayStatusChanged?.Invoke($"Relay reconnecting ({ex.Message})");
                LogMessage?.Invoke($"Relay reconnect pending: {ex.Message}");
            }

            var delayMs = Math.Min(10_000, 1500 * (1 << Math.Min(attempt, 3)));
            attempt++;
            try { await Task.Delay(delayMs, ct); } catch { break; }
        }
    }

    private async Task HandleWebSocketSessionAsync(WebSocket ws, string transportLabel, CancellationToken ct)
    {
        var authenticated = false;
        ConnectedDeviceInfo? deviceInfo = null;
        var buffer = new byte[64 * 1024];

        try
        {
            while (ws.State == WebSocketState.Open && !ct.IsCancellationRequested)
            {
                using var ms = new MemoryStream();
                WebSocketReceiveResult result;
                do
                {
                    result = await ws.ReceiveAsync(buffer, ct);
                    if (result.MessageType == WebSocketMessageType.Close)
                        return;
                    ms.Write(buffer, 0, result.Count);
                } while (!result.EndOfMessage);

                var raw = Encoding.UTF8.GetString(ms.ToArray());
                var env = JsonSerializer.Deserialize<WireEnvelope>(raw, _jsonOptions);
                if (env == null) continue;

                if (env.Type == "auth")
                {
                    if (CryptoService.ConstantTimeEquals(env.Token, AuthToken))
                    {
                        authenticated = true;
                        deviceInfo = new ConnectedDeviceInfo(
                            env.DeviceId ?? "unknown",
                            string.IsNullOrWhiteSpace(env.DeviceName) ? "Android Phone" : env.DeviceName,
                            transportLabel,
                            DateTimeOffset.Now
                        );
                        lock (_socketsLock)
                        {
                            _activeSockets.Add(ws);
                            _socketDevices[ws] = deviceInfo;
                            if (!_sendLocks.ContainsKey(ws))
                                _sendLocks[ws] = new SemaphoreSlim(1, 1);
                        }
                        ConnectionChanged?.Invoke(deviceInfo);
                        await SendRawAsync(ws, JsonSerializer.Serialize(new WireEnvelope { Type = "auth_ok" }, _jsonOptions), ct);
                        await BroadcastStatusAsync();
                        LogMessage?.Invoke($"Authenticated {deviceInfo.DeviceName} via {transportLabel}");
                    }
                    else
                    {
                        LogMessage?.Invoke($"Rejected auth from {env.DeviceName ?? "Android"} (token mismatch)");
                        await SendRawAsync(ws, JsonSerializer.Serialize(new WireEnvelope
                        {
                            Type = "auth_err",
                            Reason = "Invalid pairing token"
                        }, _jsonOptions), ct);
                        await ws.CloseAsync(WebSocketCloseStatus.PolicyViolation, "Invalid token", ct);
                        return;
                    }
                }
                else if (env.Type == "enc")
                {
                    if (!authenticated || string.IsNullOrEmpty(env.Nonce) || string.IsNullOrEmpty(env.Ciphertext))
                        continue;

                    string innerJson;
                    try
                    {
                        innerJson = CryptoService.Decrypt(env.Nonce, env.Ciphertext, EncKeyBase64);
                    }
                    catch
                    {
                        LogMessage?.Invoke("Rejected packet with invalid encryption tag");
                        continue;
                    }

                    var inner = JsonSerializer.Deserialize<InnerMessage>(innerJson, _jsonOptions);
                    if (inner == null) continue;

                    await ProcessInnerMessageAsync(ws, inner, deviceInfo?.DeviceName ?? "Android", ct);
                }
                else if (env.Type == "relay_peer_online")
                {
                    LogMessage?.Invoke("Mobile peer joined relay room");
                }
                else if (env.Type == "relay_peer_offline")
                {
                    LogMessage?.Invoke("Mobile peer disconnected from relay room");
                }
            }
        }
        finally
        {
            ConnectedDeviceInfo? remainingDevice = null;
            var shouldNotify = false;
            lock (_socketsLock)
            {
                _activeSockets.Remove(ws);
                _socketDevices.Remove(ws);
                _sendLocks.Remove(ws);
                if (authenticated)
                {
                    shouldNotify = true;
                    remainingDevice = _activeSockets.Count > 0 && _socketDevices.TryGetValue(_activeSockets[^1], out var info)
                        ? info
                        : null;
                }
            }
            if (shouldNotify)
            {
                ConnectionChanged?.Invoke(remainingDevice);
            }
        }
    }

    private async Task ProcessInnerMessageAsync(WebSocket ws, InnerMessage msg, string deviceName, CancellationToken ct)
    {
        if (msg.MsgType == "ping")
        {
            var pong = new InnerMessage
            {
                Id = msg.Id,
                Seq = msg.Seq,
                MsgType = "pong",
                Paused = IsTypingPaused,
                ActiveWindowTitle = _injector.GetActiveWindowTitle()
            };
            await SendEncryptedAsync(ws, pong, ct);
            return;
        }

        if (!_dedup.TryAccept(msg.Id))
        {
            await SendAckAsync(ws, msg.Id, msg.Seq, "ok", null, ct);
            return;
        }

        if (IsTypingPaused)
        {
            await SendAckAsync(ws, msg.Id, msg.Seq, "paused", "PC typing is paused", ct);
            return;
        }

        try
        {
            switch (msg.MsgType)
            {
                case "text_commit":
                {
                    var text = msg.Text ?? string.Empty;
                    var usePaste = msg.UseClipboardPaste || text.Length >= ClipboardThreshold;
                    _injector.InsertText(text, usePaste, msg.AppendNewline);
                    RecordHistory(msg.Id, msg.Source ?? "keyboard", text, deviceName);
                    await SendAckAsync(ws, msg.Id, msg.Seq, "ok", null, ct);
                    break;
                }
                case "doc_chunk":
                {
                    var (complete, combined, usePaste, appendNewline, source) = _chunks.AddChunk(msg);
                    if (complete)
                    {
                        _injector.InsertText(combined, usePaste || combined.Length >= ClipboardThreshold, appendNewline);
                        RecordHistory(msg.TransferId ?? msg.Id, source, combined, deviceName);
                    }
                    await SendAckAsync(ws, msg.Id, msg.Seq, "ok", null, ct);
                    break;
                }
                case "live_diff":
                {
                    if (LiveTypingEnabled)
                    {
                        _injector.ApplyLiveDiff(msg.BackspaceCount, msg.InsertText ?? string.Empty);
                    }
                    break;
                }
                case "key_command":
                {
                    if (!string.IsNullOrEmpty(msg.Key))
                    {
                        _injector.SendKeyCommand(msg.Key, msg.Repeat);
                    }
                    await SendAckAsync(ws, msg.Id, msg.Seq, "ok", null, ct);
                    break;
                }
            }
        }
        catch (Exception ex)
        {
            await SendAckAsync(ws, msg.Id, msg.Seq, "error", ex.Message, ct);
        }
    }

    private void RecordHistory(string id, string source, string text, string deviceName)
    {
        if (string.IsNullOrWhiteSpace(text)) return;
        TextReceived?.Invoke(new ReceivedTextRecord(
            Id: id,
            Source: source,
            Text: text,
            DeviceName: deviceName,
            TargetWindow: _injector.GetActiveWindowTitle(),
            Timestamp: DateTimeOffset.Now
        ));
    }

    private async Task SendAckAsync(WebSocket ws, string id, long seq, string status, string? err, CancellationToken ct)
    {
        await SendEncryptedAsync(ws, new InnerMessage
        {
            Id = id,
            Seq = seq,
            MsgType = "ack",
            Status = status,
            ErrorMessage = err
        }, ct);
    }

    private async Task SendEncryptedAsync(WebSocket ws, InnerMessage msg, CancellationToken ct)
    {
        if (ws.State != WebSocketState.Open) return;
        var json = JsonSerializer.Serialize(msg, _jsonOptions);
        var (nonce, cipher) = CryptoService.Encrypt(json, EncKeyBase64);
        var env = new WireEnvelope
        {
            Version = 1,
            Type = "enc",
            Nonce = nonce,
            Ciphertext = cipher
        };
        await SendRawAsync(ws, JsonSerializer.Serialize(env, _jsonOptions), ct);
    }

    private async Task SendRawAsync(WebSocket ws, string payload, CancellationToken ct)
    {
        if (ws.State != WebSocketState.Open) return;
        SemaphoreSlim gate;
        lock (_socketsLock)
        {
            if (!_sendLocks.TryGetValue(ws, out gate!))
            {
                gate = new SemaphoreSlim(1, 1);
                _sendLocks[ws] = gate;
            }
        }

        await gate.WaitAsync(ct);
        try
        {
            if (ws.State != WebSocketState.Open) return;
            var bytes = Encoding.UTF8.GetBytes(payload);
            await ws.SendAsync(bytes, WebSocketMessageType.Text, endOfMessage: true, ct);
        }
        finally
        {
            gate.Release();
        }
    }

    private async Task RunUdpDiscoveryResponderAsync(CancellationToken ct)
    {
        try
        {
            _udpResponder = new UdpClient(DiscoveryPort);
            while (!ct.IsCancellationRequested)
            {
                var result = await _udpResponder.ReceiveAsync(ct);
                var query = Encoding.UTF8.GetString(result.Buffer).Trim();
                if (query == "PHONE2PC_DISCOVER_V1")
                {
                    var ips = GetLocalIPv4Addresses();
                    var primaryIp = ips.FirstOrDefault() ?? "127.0.0.1";
                    var beacon = new LanBeacon
                    {
                        PcId = PcId,
                        PcName = PcName,
                        WsUrl = $"ws://{primaryIp}:{Port}/ws",
                        Port = Port,
                        RequiresPairing = true,
                        LanUrls = ips.Select(ip => $"ws://{ip}:{Port}/ws").ToList()
                    };
                    var bytes = Encoding.UTF8.GetBytes(JsonSerializer.Serialize(beacon, _jsonOptions));
                    await _udpResponder.SendAsync(bytes, bytes.Length, result.RemoteEndPoint);
                }
            }
        }
        catch (OperationCanceledException) { }
        catch (Exception ex)
        {
            LogMessage?.Invoke($"LAN discovery listener stopped: {ex.Message}");
        }
    }

    public static List<string> GetLocalIPv4Addresses()
    {
        var preferred = new List<string>();
        var fallback = new List<string>();
        foreach (var ni in NetworkInterface.GetAllNetworkInterfaces())
        {
            if (ni.OperationalStatus != OperationalStatus.Up) continue;
            if (ni.NetworkInterfaceType == NetworkInterfaceType.Loopback) continue;
            var desc = (ni.Description ?? string.Empty).ToLowerInvariant();
            var isVirtual = desc.Contains("virtual") || desc.Contains("wsl") || desc.Contains("hyper-v") || desc.Contains("vmware") || desc.Contains("vbox");
            foreach (var addr in ni.GetIPProperties().UnicastAddresses)
            {
                if (addr.Address.AddressFamily != AddressFamily.InterNetwork) continue;
                var ip = addr.Address.ToString();
                if (ip.StartsWith("169.254.") || isVirtual)
                {
                    fallback.Add(ip);
                }
                else
                {
                    preferred.Add(ip);
                }
            }
        }
        return preferred.Concat(fallback).Distinct().ToList();
    }

    public void Dispose()
    {
        Stop();
        _cts?.Dispose();
    }
}
