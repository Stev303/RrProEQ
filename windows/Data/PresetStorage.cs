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
        JsonSerializer.Serialize(preset, JsonOpts);

    public static RrProEqPreset? ImportPresetJson(string rawJson)
    {
        try
        {
            var clean = rawJson.Trim();
            int firstBrace = clean.IndexOf('{');
            int lastBrace = clean.LastIndexOf('}');
            if (firstBrace >= 0 && lastBrace > firstBrace)
            {
                clean = clean.Substring(firstBrace, lastBrace - firstBrace + 1);
            }
            var parsed = JsonSerializer.Deserialize<RrProEqPreset>(clean, JsonOpts);
            if (parsed == null || parsed.Bands == null || parsed.Bands.Count == 0)
                return null;

            if (parsed.Bands.Count != 31)
            {
                var normalized = Iso31Bands.CreateDefaultBands();
                for (int i = 0; i < Math.Min(31, parsed.Bands.Count); i++)
                {
                    normalized[i].GainDb = Math.Clamp(parsed.Bands[i].GainDb, -24f, 24f);
                    normalized[i].QFactor = Math.Clamp(parsed.Bands[i].QFactor <= 0 ? 1.41f : parsed.Bands[i].QFactor, 0.1f, 10f);
                    normalized[i].FilterType = parsed.Bands[i].FilterType;
                    normalized[i].Enabled = parsed.Bands[i].Enabled;
                }
                parsed.Bands = normalized;
            }
            parsed.Category = PresetCategory.GEMINI_AI;
            if (string.IsNullOrWhiteSpace(parsed.Name))
                parsed.Name = "Gemini AI Studio Preset";
            return parsed;
        }
        catch
        {
            return null;
        }
    }
}
