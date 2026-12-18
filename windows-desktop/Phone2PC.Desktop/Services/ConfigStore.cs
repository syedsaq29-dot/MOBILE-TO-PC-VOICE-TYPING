using System.IO;
using System.Text.Json;
using Phone2PC.Core.Networking;
using Phone2PC.Core.Security;

namespace Phone2PC.Desktop.Services;

public sealed class DesktopConfig
{
    public string PcId { get; set; } = Guid.NewGuid().ToString();
    public string PcName { get; set; } = Environment.MachineName;
    public int Port { get; set; } = 49215;
    public string Token { get; set; } = CryptoService.GenerateAuthToken();
    public string EncKeyBase64 { get; set; } = CryptoService.GenerateKeyBase64();
    public string RoomId { get; set; } = Guid.NewGuid().ToString("N")[..12];
    public string RelayUrl { get; set; } = string.Empty;
    public bool LiveTypingEnabled { get; set; } = true;
    public int ClipboardThreshold { get; set; } = 250;
    public bool StartWithWindows { get; set; } = false;
    public bool MinimizeToTray { get; set; } = true;
}

public static class ConfigStore
{
    private static readonly string AppDir = Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData),
        "Phone2PC"
    );
    private static readonly string ConfigPath = Path.Combine(AppDir, "config.json");
    private static readonly string HistoryPath = Path.Combine(AppDir, "history.json");
    private static readonly JsonSerializerOptions JsonOpts = new() { WriteIndented = true };

    public static DesktopConfig LoadConfig()
    {
        Directory.CreateDirectory(AppDir);
        if (!File.Exists(ConfigPath))
        {
            var fresh = new DesktopConfig();
            SaveConfig(fresh);
            return fresh;
        }
        try
        {
            var raw = File.ReadAllText(ConfigPath);
            return JsonSerializer.Deserialize<DesktopConfig>(raw, JsonOpts) ?? new DesktopConfig();
        }
        catch
        {
            var fallback = new DesktopConfig();
            SaveConfig(fallback);
            return fallback;
        }
    }

    public static void SaveConfig(DesktopConfig config)
    {
        Directory.CreateDirectory(AppDir);
        File.WriteAllText(ConfigPath, JsonSerializer.Serialize(config, JsonOpts));
    }

    public static List<ReceivedTextRecord> LoadHistory()
    {
        Directory.CreateDirectory(AppDir);
        if (!File.Exists(HistoryPath)) return new List<ReceivedTextRecord>();
        try
        {
            return JsonSerializer.Deserialize<List<ReceivedTextRecord>>(File.ReadAllText(HistoryPath), JsonOpts)
                ?? new List<ReceivedTextRecord>();
        }
        catch
        {
            return new List<ReceivedTextRecord>();
        }
    }

    public static void SaveHistory(IEnumerable<ReceivedTextRecord> records)
    {
        Directory.CreateDirectory(AppDir);
        File.WriteAllText(HistoryPath, JsonSerializer.Serialize(records.Take(200), JsonOpts));
    }
}
