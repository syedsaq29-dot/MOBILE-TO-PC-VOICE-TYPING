using System.Text.Json.Serialization;

namespace Phone2PC.Core.Protocol;

public sealed class PairingPayload
{
    [JsonPropertyName("v")]
    public int Version { get; set; } = 1;

    [JsonPropertyName("pcId")]
    public string PcId { get; set; } = string.Empty;

    [JsonPropertyName("pcName")]
    public string PcName { get; set; } = string.Empty;

    [JsonPropertyName("lanUrls")]
    public List<string> LanUrls { get; set; } = new();

    [JsonPropertyName("relayUrl")]
    public string? RelayUrl { get; set; }

    [JsonPropertyName("roomId")]
    public string? RoomId { get; set; }

    [JsonPropertyName("token")]
    public string Token { get; set; } = string.Empty;

    [JsonPropertyName("encKey")]
    public string EncKey { get; set; } = string.Empty;
}

public sealed class WireEnvelope
{
    [JsonPropertyName("v")]
    public int Version { get; set; } = 1;

    [JsonPropertyName("type")]
    public string Type { get; set; } = string.Empty;

    [JsonPropertyName("roomId")]
    public string? RoomId { get; set; }

    [JsonPropertyName("role")]
    public string? Role { get; set; }

    [JsonPropertyName("deviceId")]
    public string? DeviceId { get; set; }

    [JsonPropertyName("deviceName")]
    public string? DeviceName { get; set; }

    [JsonPropertyName("token")]
    public string? Token { get; set; }

    [JsonPropertyName("nonce")]
    public string? Nonce { get; set; }

    [JsonPropertyName("ciphertext")]
    public string? Ciphertext { get; set; }

    [JsonPropertyName("reason")]
    public string? Reason { get; set; }
}

public sealed class InnerMessage
{
    [JsonPropertyName("id")]
    public string Id { get; set; } = string.Empty;

    [JsonPropertyName("seq")]
    public long Seq { get; set; }

    [JsonPropertyName("msgType")]
    public string MsgType { get; set; } = string.Empty;

    [JsonPropertyName("text")]
    public string? Text { get; set; }

    [JsonPropertyName("source")]
    public string? Source { get; set; }

    [JsonPropertyName("appendNewline")]
    public bool AppendNewline { get; set; }

    [JsonPropertyName("useClipboardPaste")]
    public bool UseClipboardPaste { get; set; }

    [JsonPropertyName("backspaceCount")]
    public int BackspaceCount { get; set; }

    [JsonPropertyName("insertText")]
    public string? InsertText { get; set; }

    [JsonPropertyName("key")]
    public string? Key { get; set; }

    [JsonPropertyName("repeat")]
    public int Repeat { get; set; } = 1;

    [JsonPropertyName("transferId")]
    public string? TransferId { get; set; }

    [JsonPropertyName("chunkIndex")]
    public int ChunkIndex { get; set; }

    [JsonPropertyName("totalChunks")]
    public int TotalChunks { get; set; } = 1;

    [JsonPropertyName("timestampMs")]
    public long TimestampMs { get; set; }

    [JsonPropertyName("status")]
    public string? Status { get; set; }

    [JsonPropertyName("errorMessage")]
    public string? ErrorMessage { get; set; }

    [JsonPropertyName("paused")]
    public bool? Paused { get; set; }

    [JsonPropertyName("activeWindowTitle")]
    public string? ActiveWindowTitle { get; set; }

    [JsonPropertyName("liveTypingEnabled")]
    public bool? LiveTypingEnabled { get; set; }

    [JsonPropertyName("relayUrl")]
    public string? RelayUrl { get; set; }

    [JsonPropertyName("roomId")]
    public string? RoomId { get; set; }
}

public sealed class LanBeacon
{
    [JsonPropertyName("pcId")]
    public string PcId { get; set; } = string.Empty;

    [JsonPropertyName("pcName")]
    public string PcName { get; set; } = string.Empty;

    [JsonPropertyName("wsUrl")]
    public string WsUrl { get; set; } = string.Empty;

    [JsonPropertyName("port")]
    public int Port { get; set; }

    [JsonPropertyName("requiresPairing")]
    public bool RequiresPairing { get; set; } = true;

    [JsonPropertyName("lanUrls")]
    public List<string> LanUrls { get; set; } = new();
}
