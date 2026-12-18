using System.Collections.ObjectModel;
using System.ComponentModel;
using System.Runtime.CompilerServices;
using System.Text.Json;
using System.Windows;
using System.Windows.Media.Imaging;
using Phone2PC.Core.Networking;
using Phone2PC.Core.Security;
using Phone2PC.Desktop.Services;

namespace Phone2PC.Desktop.ViewModels;

public sealed class MainViewModel : INotifyPropertyChanged, IDisposable
{
    private readonly DesktopConfig _config;
    private readonly Phone2PcServer _server;
    private ConnectedDeviceInfo? _connectedDevice;
    private bool _isTypingPaused;
    private BitmapImage? _qrImage;
    private string _lanEndpointsText = string.Empty;
    private string _relayUrlText;
    private string _roomIdText;
    private bool _liveTypingEnabled;
    private int _clipboardThreshold;
    private bool _startWithWindows;
    private bool _minimizeToTray;
    private string _keyboardActivityText = "Idle — ready for live or paragraph input";
    private string _voiceInputStatusText = "Standby — tap Voice on Android to dictate";
    private string _lastTargetWindowText = "Click inside Word, Notepad, Excel, or Chrome";
    private int _selectedNavIndex;

    public ObservableCollection<ReceivedTextRecord> History { get; } = new();
    public ObservableCollection<string> DiagnosticsLog { get; } = new();

    public event PropertyChangedEventHandler? PropertyChanged;

    public MainViewModel()
    {
        _config = ConfigStore.LoadConfig();
        _relayUrlText = _config.RelayUrl;
        _roomIdText = _config.RoomId;
        _liveTypingEnabled = _config.LiveTypingEnabled;
        _clipboardThreshold = _config.ClipboardThreshold;
        _startWithWindows = _config.StartWithWindows;
        _minimizeToTray = _config.MinimizeToTray;

        foreach (var rec in ConfigStore.LoadHistory())
        {
            History.Add(rec);
        }

        _server = new Phone2PcServer(new Win32InputInjector())
        {
            LiveTypingEnabled = _liveTypingEnabled,
            ClipboardThreshold = _clipboardThreshold,
            IsTypingPaused = false
        };

        _server.ConnectionChanged += device =>
        {
            System.Windows.Application.Current?.Dispatcher.Invoke(() =>
            {
                _connectedDevice = device;
                if (device == null)
                {
                    KeyboardActivityText = "Offline — waiting for mobile link";
                    VoiceInputStatusText = "Standby — connect phone to start";
                }
                else
                {
                    KeyboardActivityText = "Active — ready for mobile typing";
                    VoiceInputStatusText = "Ready — awaiting voice dictation";
                }
                OnPropertyChanged(nameof(IsConnected));
                OnPropertyChanged(nameof(StatusLabel));
                OnPropertyChanged(nameof(StatusColorHex));
                OnPropertyChanged(nameof(ConnectionBadgeText));
                OnPropertyChanged(nameof(ConnectedDeviceName));
                OnPropertyChanged(nameof(ConnectedDeviceSummary));
            });
        };

        _server.TextReceived += record =>
        {
            System.Windows.Application.Current?.Dispatcher.Invoke(() =>
            {
                History.Insert(0, record);
                while (History.Count > 200) History.RemoveAt(History.Count - 1);
                ConfigStore.SaveHistory(History);

                LastTargetWindowText = string.IsNullOrWhiteSpace(record.TargetWindow)
                    ? "Active Windows App"
                    : record.TargetWindow;

                if (record.Source.Equals("voice", StringComparison.OrdinalIgnoreCase))
                {
                    VoiceInputStatusText = $"Voice typed {record.Text.Length} chars at {record.Timestamp:HH:mm:ss}";
                }
                else if (record.Source.Equals("ocr", StringComparison.OrdinalIgnoreCase))
                {
                    KeyboardActivityText = $"OCR inserted {record.Text.Length} chars at {record.Timestamp:HH:mm:ss}";
                }
                else
                {
                    KeyboardActivityText = $"Typed {record.Text.Length} chars at {record.Timestamp:HH:mm:ss}";
                }
                OnPropertyChanged(nameof(TransferCountText));
            });
        };

        _server.LogMessage += msg =>
        {
            System.Windows.Application.Current?.Dispatcher.Invoke(() =>
            {
                DiagnosticsLog.Insert(0, $"[{DateTime.Now:HH:mm:ss}] {msg}");
                while (DiagnosticsLog.Count > 50) DiagnosticsLog.RemoveAt(DiagnosticsLog.Count - 1);
            });
        };

        ApplyConfigAndRestartServer();
    }

    public string PcName => _config.PcName;
    public int Port => _config.Port;
    public string AuthToken => _config.Token;
    public string EncKeyBase64 => _config.EncKeyBase64;
    public bool IsConnected => _connectedDevice != null;

    public string StatusLabel => IsConnected ? "Connected" : "Waiting for Phone";
    public string StatusColorHex => IsConnected ? "#10B981" : "#EF4444";

    public string ConnectedDeviceName =>
        _connectedDevice?.DeviceName ?? "No Mobile Device Connected";

    public string ConnectionBadgeText =>
        _connectedDevice != null
            ? $"Connected • {_connectedDevice.DeviceName} ({_connectedDevice.Transport})"
            : "Ready to Pair • Scan QR Code from Android";

    public string ConnectedDeviceSummary =>
        _connectedDevice != null
            ? $"Transport: {_connectedDevice.Transport} • Connected since {_connectedDevice.ConnectedAt:HH:mm:ss}"
            : "Open Phone2PC on your Android phone and scan the QR code.";

    public string TransferCountText => $"{History.Count} transferred item(s)";

    public string KeyboardActivityText
    {
        get => _keyboardActivityText;
        private set { _keyboardActivityText = value; OnPropertyChanged(); }
    }

    public string VoiceInputStatusText
    {
        get => _voiceInputStatusText;
        private set { _voiceInputStatusText = value; OnPropertyChanged(); }
    }

    public string LastTargetWindowText
    {
        get => _lastTargetWindowText;
        private set { _lastTargetWindowText = value; OnPropertyChanged(); }
    }

    public int SelectedNavIndex
    {
        get => _selectedNavIndex;
        set { _selectedNavIndex = value; OnPropertyChanged(); }
    }

    public BitmapImage? QrImage
    {
        get => _qrImage;
        private set { _qrImage = value; OnPropertyChanged(); }
    }

    public string LanEndpointsText
    {
        get => _lanEndpointsText;
        private set { _lanEndpointsText = value; OnPropertyChanged(); }
    }

    public bool IsTypingPaused
    {
        get => _isTypingPaused;
        set
        {
            if (_isTypingPaused == value) return;
            _isTypingPaused = value;
            _server.IsTypingPaused = value;
            _ = _server.BroadcastStatusAsync();
            OnPropertyChanged();
            OnPropertyChanged(nameof(PauseButtonLabel));
        }
    }

    public string PauseButtonLabel => IsTypingPaused ? "Resume Typing" : "Pause Typing";

    public bool LiveTypingEnabled
    {
        get => _liveTypingEnabled;
        set
        {
            _liveTypingEnabled = value;
            _config.LiveTypingEnabled = value;
            _server.LiveTypingEnabled = value;
            ConfigStore.SaveConfig(_config);
            OnPropertyChanged();
        }
    }

    public int ClipboardThreshold
    {
        get => _clipboardThreshold;
        set
        {
            _clipboardThreshold = Math.Clamp(value, 50, 2000);
            _config.ClipboardThreshold = _clipboardThreshold;
            _server.ClipboardThreshold = _clipboardThreshold;
            ConfigStore.SaveConfig(_config);
            OnPropertyChanged();
        }
    }

    public string RelayUrlText
    {
        get => _relayUrlText;
        set { _relayUrlText = value; OnPropertyChanged(); }
    }

    public string RoomIdText
    {
        get => _roomIdText;
        set { _roomIdText = value; OnPropertyChanged(); }
    }

    public bool StartWithWindows
    {
        get => _startWithWindows;
        set
        {
            _startWithWindows = value;
            _config.StartWithWindows = value;
            ConfigStore.SaveConfig(_config);
            try { StartupManager.SetStartWithWindows(value); } catch { }
            OnPropertyChanged();
        }
    }

    public bool MinimizeToTray
    {
        get => _minimizeToTray;
        set
        {
            _minimizeToTray = value;
            _config.MinimizeToTray = value;
            ConfigStore.SaveConfig(_config);
            OnPropertyChanged();
        }
    }

    public void SaveRelayAndRestart()
    {
        _config.RelayUrl = RelayUrlText.Trim();
        _config.RoomId = string.IsNullOrWhiteSpace(RoomIdText)
            ? Guid.NewGuid().ToString("N")[..12]
            : RoomIdText.Trim();
        RoomIdText = _config.RoomId;
        ConfigStore.SaveConfig(_config);
        ApplyConfigAndRestartServer();
    }

    public void RotateSecurityKeys()
    {
        _config.Token = CryptoService.GenerateAuthToken();
        _config.EncKeyBase64 = CryptoService.GenerateKeyBase64();
        ConfigStore.SaveConfig(_config);
        OnPropertyChanged(nameof(AuthToken));
        OnPropertyChanged(nameof(EncKeyBase64));
        ApplyConfigAndRestartServer();
    }

    public void DisconnectDevice()
    {
        _server.DisconnectAllClients();
    }

    public void ClearHistory()
    {
        History.Clear();
        ConfigStore.SaveHistory(History);
        OnPropertyChanged(nameof(TransferCountText));
    }

    public void CopyPairingJsonToClipboard()
    {
        var payloadJson = JsonSerializer.Serialize(_server.BuildPairingPayload());
        System.Windows.Clipboard.SetText(payloadJson);
    }

    private void ApplyConfigAndRestartServer()
    {
        _server.Configure(
            _config.PcId,
            _config.PcName,
            _config.Port,
            _config.Token,
            _config.EncKeyBase64,
            _config.RoomId,
            _config.RelayUrl
        );
        _server.Start();

        var pairing = _server.BuildPairingPayload();
        var qrJson = JsonSerializer.Serialize(pairing);
        QrImage = QrCodeRenderer.RenderQrBitmap(qrJson);
        LanEndpointsText = pairing.LanUrls.Count > 0
            ? string.Join("   |   ", pairing.LanUrls)
            : "No active IPv4 LAN interface detected";
    }

    public void Dispose()
    {
        _server.Dispose();
    }

    private void OnPropertyChanged([CallerMemberName] string? name = null) =>
        PropertyChanged?.Invoke(this, new PropertyChangedEventArgs(name));
}
