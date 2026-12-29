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
    public string ThemeMode { get; set; } = "System";
}

public static class ConfigStore
{
    private static readonly string AppDataRoot =
        Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData);

    private static readonly string AppDir = Path.Combine(AppDataRoot, "NEXVORA");
    private static readonly string LegacyDir = Path.Combine(AppDataRoot, "Phone2PC");
    private static readonly string ConfigPath = Path.Combine(AppDir, "config.json");
    private static readonly string HistoryPath = Path.Combine(AppDir, "history.json");
    private static readonly JsonSerializerOptions JsonOpts = new() { WriteIndented = true };

    private static void MigrateLegacyIfNeeded()
    {
        Directory.CreateDirectory(AppDir);
        var legacyConfig = Path.Combine(LegacyDir, "config.json");
        var legacyHistory = Path.Combine(LegacyDir, "history.json");
        if (!File.Exists(ConfigPath) && File.Exists(legacyConfig))
        {
            File.Copy(legacyConfig, ConfigPath, overwrite: false);
        }
        if (!File.Exists(HistoryPath) && File.Exists(legacyHistory))
        {
            File.Copy(legacyHistory, HistoryPath, overwrite: false);
        }
    }

    public static DesktopConfig LoadConfig()
    {
        MigrateLegacyIfNeeded();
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
        MigrateLegacyIfNeeded();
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
