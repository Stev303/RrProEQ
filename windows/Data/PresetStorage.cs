using System.IO;
using System.Text.Json;
using RrProEQ.Windows.Models;

namespace RrProEQ.Windows.Data;

public static class PresetStorage
{
    private static readonly string AppDir = Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
        "RrProEQ"
    );

    private static readonly string UserPresetsFile = Path.Combine(AppDir, "user_presets.json");
    private static readonly string LastSessionFile = Path.Combine(AppDir, "last_session.json");

    private static readonly JsonSerializerOptions JsonOpts = new()
    {
        WriteIndented = true,
        PropertyNameCaseInsensitive = true
    };

    public static List<RrProEqPreset> LoadUserPresets()
    {
        try
        {
            if (!File.Exists(UserPresetsFile)) return new List<RrProEqPreset>();
            var json = File.ReadAllText(UserPresetsFile);
            return JsonSerializer.Deserialize<List<RrProEqPreset>>(json, JsonOpts) ?? new List<RrProEqPreset>();
        }
        catch
        {
            return new List<RrProEqPreset>();
        }
    }

    public static void SaveUserPresets(List<RrProEqPreset> presets)
    {
        try
        {
            Directory.CreateDirectory(AppDir);
            File.WriteAllText(UserPresetsFile, JsonSerializer.Serialize(presets, JsonOpts));
        }
        catch { }
    }

    public static RrProEqPreset? LoadLastSession()
    {
        try
        {
            if (!File.Exists(LastSessionFile)) return null;
            var json = File.ReadAllText(LastSessionFile);
            return JsonSerializer.Deserialize<RrProEqPreset>(json, JsonOpts);
        }
        catch
        {
            return null;
        }
    }

    public static void SaveLastSession(RrProEqPreset preset)
    {
        try
        {
            Directory.CreateDirectory(AppDir);
            File.WriteAllText(LastSessionFile, JsonSerializer.Serialize(preset, JsonOpts));
        }
        catch { }
    }

    public static string ExportPresetJson(RrProEqPreset preset) =>
        GeminiPresetParser.ExportPresetToAndroidCompatibleJson(preset);

    public static RrProEqPreset? ImportPresetJson(string rawJson)
    {
        var res = GeminiPresetParser.ParseFromGeminiResponse(rawJson);
        return res.Success ? res.Preset : null;
    }
}
