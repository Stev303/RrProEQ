using System.Text.Json;
using System.Text.Json.Nodes;
using RrProEQ.Windows.Models;

namespace RrProEQ.Windows.Data;

public static class GeminiPresetParser
{
    public static string BuildGeminiPromptTemplate(string userGoal)
    {
        string goalText = string.IsNullOrWhiteSpace(userGoal)
            ? "musik pop/akustik dengan vokal jernih, bass dalam namun bulat, dan panggung 360 derajat luas"
            : userGoal.Trim();

        return
            $"Buatkan preset audio profesional untuk aplikasi \"Rr Pro EQ\" (31-Band Pro EQ + Studio Compressor + 4 Master Knobs + Auto 360° 3D Audio Rotation) dengan karakter suara: \"{goalText}\".\n\n" +
            "WAJIB keluarkan HANYA JSON valid tanpa penjelasan tambahan dengan struktur persis seperti berikut:\n" +
            "{\n" +
            "  \"preset_name\": \"Nama Preset Singkat\",\n" +
            "  \"eq_bands\": [\n" +
            "    {\"band\": 1, \"freq\": 20, \"gain\": 0.0, \"q\": 1.41, \"type\": \"LOW_SHELF\", \"enabled\": true}\n" +
            "  ],\n" +
            "  \"compressor\": {\n" +
            "    \"enabled\": true,\n" +
            "    \"threshold\": -18.0,\n" +
            "    \"ratio\": 3.0,\n" +
            "    \"attack\": 15.0,\n" +
            "    \"release\": 120.0,\n" +
            "    \"knee\": 6.0,\n" +
            "    \"makeup\": 2.0,\n" +
            "    \"auto_makeup\": false\n" +
            "  },\n" +
            "  \"knobs\": {\n" +
            "    \"clarity\": 40,\n" +
            "    \"virtualizer\": 30,\n" +
            "    \"limiter_ceiling\": -0.3,\n" +
            "    \"limiter_drive\": 1.0,\n" +
            "    \"surround\": 20\n" +
            "  },\n" +
            "  \"rotation_360\": {\n" +
            "    \"enabled\": false,\n" +
            "    \"speed_hz\": 0.25,\n" +
            "    \"direction\": \"CLOCKWISE\",\n" +
            "    \"depth\": 75,\n" +
            "    \"surround_width\": 65\n" +
            "  }\n" +
            "}\n\n" +
            "Aturan parameter:\n" +
            "- \"eq_bands\" berisi hingga 31 objek (band 1..31 untuk frekuensi ISO: 20, 25, 31.5, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400, 500, 630, 800, 1000, 1250, 1600, 2000, 2500, 3150, 4000, 5000, 6300, 8000, 10000, 12500, 16000, 20000). Band yang flat 0 dB boleh dihilangkan atau diisi 0.0.\n" +
            "- \"gain\": -24.0 sampai 24.0 (dB)\n" +
            "- \"q\": 0.1 sampai 10.0\n" +
            "- \"type\": salah satu dari \"BELL\", \"LOW_SHELF\", \"HIGH_SHELF\", \"LOW_CUT\", \"HIGH_CUT\"\n" +
            "- \"compressor\": threshold (-60..0), ratio (1..20), attack (0.1..200 ms), release (10..1000 ms), knee (0..24 dB), makeup (0..24 dB)\n" +
            "- \"knobs\": clarity (0..100), virtualizer (0..100), limiter_ceiling (-12..0 dB), limiter_drive (0..12 dB), surround (0..100)\n" +
            "- \"rotation_360\": enabled (true/false), speed_hz (0.05..2.0), direction (\"CLOCKWISE\", \"COUNTER_CLOCKWISE\", \"PING_PONG\"), depth (0..100), surround_width (0..100)";
    }

    public static (bool Success, RrProEqPreset? Preset, string? ErrorMessage) ParseFromGeminiResponse(string rawInput)
    {
        try
        {
            string? cleanedJson = ExtractJsonObject(rawInput);
            if (string.IsNullOrWhiteSpace(cleanedJson))
            {
                return (false, null, "Format JSON tidak ditemukan. Pastikan Anda menyalin seluruh blok JSON dari Gemini AI.");
            }

            var node = JsonNode.Parse(cleanedJson, documentOptions: new JsonDocumentOptions
            {
                AllowTrailingCommas = true,
                CommentHandling = JsonCommentHandling.Skip
            });

            if (node is not JsonObject root)
            {
                return (false, null, "Format objek JSON tidak valid.");
            }

            string presetName = GetString(root, "preset_name")
                ?? GetString(root, "name")
                ?? "Gemini AI Studio Preset";

            var defaultBands = Iso31Bands.CreateDefaultBands();
            var eqArray = (root["eq_bands"] ?? root["bands"]) as JsonArray;

            if (eqArray != null)
            {
                foreach (var element in eqArray)
                {
                    if (element is not JsonObject obj) continue;

                    int? bandNum = GetInt(obj, "band");
                    int? idxNullable = GetInt(obj, "index");
                    float? freqRaw = GetFloat(obj, "freq") ?? GetFloat(obj, "frequencyHz") ?? GetFloat(obj, "frequency");

                    int idx;
                    if (bandNum.HasValue && bandNum.Value >= 1 && bandNum.Value <= 31)
                        idx = bandNum.Value - 1;
                    else if (idxNullable.HasValue)
                        idx = Math.Clamp(idxNullable.Value, 0, 30);
                    else if (freqRaw.HasValue)
                        idx = FindNearestBandIndex(freqRaw.Value);
                    else
                        continue;

                    var baseBand = defaultBands[idx];
                    float freq = freqRaw.HasValue ? Math.Clamp(freqRaw.Value, 20f, 20000f) : baseBand.FrequencyHz;
                    float gain = Math.Clamp(GetFloat(obj, "gain") ?? GetFloat(obj, "gainDb") ?? baseBand.GainDb, -24f, 24f);
                    float q = Math.Clamp(GetFloat(obj, "q") ?? GetFloat(obj, "qFactor") ?? baseBand.QFactor, 0.1f, 10f);

                    string typeStr = (GetString(obj, "type") ?? GetString(obj, "filterType") ?? baseBand.FilterType.ToString())
                        .ToUpperInvariant().Replace("-", "_").Replace(" ", "_");
                    if (!Enum.TryParse<FilterType>(typeStr, out var filterType))
                        filterType = baseBand.FilterType;

                    bool enabled = GetBool(obj, "enabled") ?? true;

                    defaultBands[idx] = new EqBandState
                    {
                        Index = idx,
                        FrequencyHz = freq,
                        GainDb = gain,
                        QFactor = q,
                        FilterType = filterType,
                        Enabled = enabled
                    };
                }
            }

            var compressor = new CompressorState();
            if (root["compressor"] is JsonObject compObj)
            {
                compressor = new CompressorState
                {
                    Enabled = GetBool(compObj, "enabled") ?? true,
                    ThresholdDb = Math.Clamp(GetFloat(compObj, "threshold") ?? GetFloat(compObj, "thresholdDb") ?? -18f, -60f, 0f),
                    Ratio = Math.Clamp(GetFloat(compObj, "ratio") ?? 3.0f, 1f, 20f),
                    AttackMs = Math.Clamp(GetFloat(compObj, "attack") ?? GetFloat(compObj, "attackMs") ?? 15f, 0.1f, 200f),
                    ReleaseMs = Math.Clamp(GetFloat(compObj, "release") ?? GetFloat(compObj, "releaseMs") ?? 120f, 10f, 1000f),
                    KneeDb = Math.Clamp(GetFloat(compObj, "knee") ?? GetFloat(compObj, "kneeDb") ?? 6f, 0f, 24f),
                    MakeupGainDb = Math.Clamp(GetFloat(compObj, "makeup") ?? GetFloat(compObj, "makeupGainDb") ?? 0f, 0f, 24f),
                    AutoMakeup = GetBool(compObj, "auto_makeup") ?? GetBool(compObj, "autoMakeup") ?? false
                };
            }

            var knobs = new MasterKnobsState();
            if (root["knobs"] is JsonObject knobsObj)
            {
                knobs = new MasterKnobsState
                {
                    Clarity = Math.Clamp(GetFloat(knobsObj, "clarity") ?? 0f, 0f, 100f),
                    Virtualizer = Math.Clamp(GetFloat(knobsObj, "virtualizer") ?? 0f, 0f, 100f),
                    LimiterCeilingDb = Math.Clamp(
                        GetFloat(knobsObj, "limiter_ceiling")
                        ?? GetFloat(knobsObj, "limiterCeilingDb")
                        ?? GetFloat(knobsObj, "limiter")
                        ?? -0.3f, -12f, 0f),
                    LimiterDriveDb = Math.Clamp(
                        GetFloat(knobsObj, "limiter_drive")
                        ?? GetFloat(knobsObj, "limiterDriveDb")
                        ?? 0f, 0f, 12f),
                    Surround = Math.Clamp(GetFloat(knobsObj, "surround") ?? 0f, 0f, 100f)
                };
            }

            var rotation360 = new Rotation360State();
            if ((root["rotation_360"] ?? root["rotation360"]) is JsonObject rotObj)
            {
                string dirRaw = (GetString(rotObj, "direction") ?? "CLOCKWISE")
                    .ToUpperInvariant().Replace("-", "_").Replace(" ", "_");
                if (!Enum.TryParse<RotationDirection>(dirRaw, out var dir))
                    dir = RotationDirection.CLOCKWISE;

                rotation360 = new Rotation360State
                {
                    Enabled = GetBool(rotObj, "enabled") ?? false,
                    SpeedHz = Math.Clamp(GetFloat(rotObj, "speed_hz") ?? GetFloat(rotObj, "speedHz") ?? 0.25f, 0.05f, 2.0f),
                    Direction = dir,
                    DepthPercent = Math.Clamp(GetFloat(rotObj, "depth") ?? GetFloat(rotObj, "depthPercent") ?? 75f, 0f, 100f),
                    SurroundWidthPercent = Math.Clamp(
                        GetFloat(rotObj, "surround_width")
                        ?? GetFloat(rotObj, "surroundWidthPercent")
                        ?? 65f, 0f, 100f)
                };
            }

            float transpose = Math.Clamp(GetFloat(root, "transpose") ?? GetFloat(root, "transposeSemitones") ?? 0f, -12f, 12f);

            var preset = new RrProEqPreset
            {
                Id = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds(),
                Name = presetName.Trim(),
                Category = PresetCategory.GEMINI_AI,
                Bands = defaultBands,
                Compressor = compressor,
                Knobs = knobs,
                Rotation360 = rotation360,
                TransposeSemitones = transpose
            };

            return (true, preset, null);
        }
        catch (Exception ex)
        {
            return (false, null, $"Gagal membaca JSON preset: {ex.Message}");
        }
    }

    public static string ExportPresetToAndroidCompatibleJson(RrProEqPreset preset)
    {
        var exportObj = new
        {
            preset_name = preset.Name,
            eq_bands = preset.Bands.Select(b => new
            {
                band = b.Index + 1,
                freq = Math.Round(b.FrequencyHz, 1),
                gain = Math.Round(b.GainDb, 2),
                q = Math.Round(b.QFactor, 2),
                type = b.FilterType.ToString(),
                enabled = b.Enabled
            }).ToList(),
            compressor = new
            {
                enabled = preset.Compressor.Enabled,
                threshold = Math.Round(preset.Compressor.ThresholdDb, 1),
                ratio = Math.Round(preset.Compressor.Ratio, 1),
                attack = Math.Round(preset.Compressor.AttackMs, 1),
                release = Math.Round(preset.Compressor.ReleaseMs, 0),
                knee = Math.Round(preset.Compressor.KneeDb, 1),
                makeup = Math.Round(preset.Compressor.MakeupGainDb, 1),
                auto_makeup = preset.Compressor.AutoMakeup
            },
            knobs = new
            {
                clarity = Math.Round(preset.Knobs.Clarity, 0),
                virtualizer = Math.Round(preset.Knobs.Virtualizer, 0),
                limiter_ceiling = Math.Round(preset.Knobs.LimiterCeilingDb, 1),
                limiter_drive = Math.Round(preset.Knobs.LimiterDriveDb, 1),
                surround = Math.Round(preset.Knobs.Surround, 0)
            },
            rotation_360 = new
            {
                enabled = preset.Rotation360.Enabled,
                speed_hz = Math.Round(preset.Rotation360.SpeedHz, 2),
                direction = preset.Rotation360.Direction.ToString(),
                depth = Math.Round(preset.Rotation360.DepthPercent, 0),
                surround_width = Math.Round(preset.Rotation360.SurroundWidthPercent, 0)
            }
        };

        return JsonSerializer.Serialize(exportObj, new JsonSerializerOptions { WriteIndented = true });
    }

    private static string? ExtractJsonObject(string raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return null;
        int start = raw.IndexOf('{');
        int end = raw.LastIndexOf('}');
        if (start == -1 || end == -1 || end <= start) return null;
        return raw.Substring(start, end - start + 1);
    }

    private static int FindNearestBandIndex(float freq)
    {
        int bestIdx = 0;
        float bestDiff = float.MaxValue;
        for (int i = 0; i < Iso31Bands.Frequencies.Length; i++)
        {
            float diff = Math.Abs(Iso31Bands.Frequencies[i] - freq);
            if (diff < bestDiff)
            {
                bestDiff = diff;
                bestIdx = i;
            }
        }
        return bestIdx;
    }

    private static string? GetString(JsonObject obj, string key)
    {
        if (obj[key] is JsonValue val && val.TryGetValue<string>(out var s) && !string.IsNullOrWhiteSpace(s))
            return s;
        return null;
    }

    private static int? GetInt(JsonObject obj, string key)
    {
        if (obj[key] is JsonValue val)
        {
            if (val.TryGetValue<int>(out var i)) return i;
            if (val.TryGetValue<double>(out var d)) return (int)Math.Round(d);
            if (val.TryGetValue<string>(out var s) && int.TryParse(s, out var parsed)) return parsed;
        }
        return null;
    }

    private static float? GetFloat(JsonObject obj, string key)
    {
        if (obj[key] is JsonValue val)
        {
            if (val.TryGetValue<float>(out var f)) return f;
            if (val.TryGetValue<double>(out var d)) return (float)d;
            if (val.TryGetValue<int>(out var i)) return i;
            if (val.TryGetValue<string>(out var s) && float.TryParse(s, System.Globalization.NumberStyles.Float, System.Globalization.CultureInfo.InvariantCulture, out var parsed))
                return parsed;
        }
        return null;
    }

    private static bool? GetBool(JsonObject obj, string key)
    {
        if (obj[key] is JsonValue val)
        {
            if (val.TryGetValue<bool>(out var b)) return b;
            if (val.TryGetValue<string>(out var s) && bool.TryParse(s, out var parsed)) return parsed;
        }
        return null;
    }
}
