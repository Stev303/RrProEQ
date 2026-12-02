using System.Text.Json.Serialization;

namespace RrProEQ.Windows.Models;

public enum FilterType
{
    BELL,
    LOW_SHELF,
    HIGH_SHELF,
    LOW_CUT,
    HIGH_CUT
}

public enum RotationDirection
{
    CLOCKWISE,
    COUNTER_CLOCKWISE,
    PING_PONG
}

public enum PresetCategory
{
    FACTORY,
    USER,
    GEMINI_AI
}

public sealed class EqBandState
{
    [JsonPropertyName("index")]
    public int Index { get; set; }

    [JsonPropertyName("frequencyHz")]
    public float FrequencyHz { get; set; }

    [JsonPropertyName("gainDb")]
    public float GainDb { get; set; }

    [JsonPropertyName("qFactor")]
    public float QFactor { get; set; } = 1.41f;

    [JsonPropertyName("filterType")]
    [JsonConverter(typeof(JsonStringEnumConverter))]
    public FilterType FilterType { get; set; } = FilterType.BELL;

    [JsonPropertyName("enabled")]
    public bool Enabled { get; set; } = true;

    public EqBandState Clone() => new()
    {
        Index = Index,
        FrequencyHz = FrequencyHz,
        GainDb = GainDb,
        QFactor = QFactor,
        FilterType = FilterType,
        Enabled = Enabled
    };
}

public sealed class CompressorState
{
    [JsonPropertyName("enabled")]
    public bool Enabled { get; set; }

    [JsonPropertyName("thresholdDb")]
    public float ThresholdDb { get; set; } = -18f;

    [JsonPropertyName("ratio")]
    public float Ratio { get; set; } = 3.0f;

    [JsonPropertyName("attackMs")]
    public float AttackMs { get; set; } = 15f;

    [JsonPropertyName("releaseMs")]
    public float ReleaseMs { get; set; } = 120f;

    [JsonPropertyName("kneeDb")]
    public float KneeDb { get; set; } = 6f;

    [JsonPropertyName("makeupGainDb")]
    public float MakeupGainDb { get; set; }

    [JsonPropertyName("autoMakeup")]
    public bool AutoMakeup { get; set; }

    public CompressorState Clone() => new()
    {
        Enabled = Enabled,
        ThresholdDb = ThresholdDb,
        Ratio = Ratio,
        AttackMs = AttackMs,
        ReleaseMs = ReleaseMs,
        KneeDb = KneeDb,
        MakeupGainDb = MakeupGainDb,
        AutoMakeup = AutoMakeup
    };
}

public sealed class MasterKnobsState
{
    [JsonPropertyName("clarity")]
    public float Clarity { get; set; }

    [JsonPropertyName("virtualizer")]
    public float Virtualizer { get; set; }

    [JsonPropertyName("limiterCeilingDb")]
    public float LimiterCeilingDb { get; set; } = -0.3f;

    [JsonPropertyName("limiterDriveDb")]
    public float LimiterDriveDb { get; set; }

    [JsonPropertyName("surround")]
    public float Surround { get; set; }

    public MasterKnobsState Clone() => new()
    {
        Clarity = Clarity,
        Virtualizer = Virtualizer,
        LimiterCeilingDb = LimiterCeilingDb,
        LimiterDriveDb = LimiterDriveDb,
        Surround = Surround
    };
}

public sealed class Rotation360State
{
    [JsonPropertyName("enabled")]
    public bool Enabled { get; set; }

    [JsonPropertyName("speedHz")]
    public float SpeedHz { get; set; } = 0.25f;

    [JsonPropertyName("direction")]
    [JsonConverter(typeof(JsonStringEnumConverter))]
    public RotationDirection Direction { get; set; } = RotationDirection.CLOCKWISE;

    [JsonPropertyName("depthPercent")]
    public float DepthPercent { get; set; } = 75f;

    [JsonPropertyName("surroundWidthPercent")]
    public float SurroundWidthPercent { get; set; } = 65f;

    public Rotation360State Clone() => new()
    {
        Enabled = Enabled,
        SpeedHz = SpeedHz,
        Direction = Direction,
        DepthPercent = DepthPercent,
        SurroundWidthPercent = SurroundWidthPercent
    };
}

public sealed class RrProEqPreset
{
    [JsonPropertyName("id")]
    public long Id { get; set; }

    [JsonPropertyName("name")]
    public string Name { get; set; } = "Flat Studio (Reference)";

    [JsonPropertyName("category")]
    [JsonConverter(typeof(JsonStringEnumConverter))]
    public PresetCategory Category { get; set; } = PresetCategory.FACTORY;

    [JsonPropertyName("bands")]
    public List<EqBandState> Bands { get; set; } = Iso31Bands.CreateDefaultBands();

    [JsonPropertyName("compressor")]
    public CompressorState Compressor { get; set; } = new();

    [JsonPropertyName("knobs")]
    public MasterKnobsState Knobs { get; set; } = new();

    [JsonPropertyName("rotation360")]
    public Rotation360State Rotation360 { get; set; } = new();

    [JsonPropertyName("transposeSemitones")]
    public float TransposeSemitones { get; set; }
}

public static class Iso31Bands
{
    public static readonly float[] Frequencies =
    {
        20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f,
        200f, 250f, 315f, 400f, 500f, 630f, 800f, 1000f, 1250f, 1600f,
        2000f, 2500f, 3150f, 4000f, 5000f, 6300f, 8000f, 10000f, 12500f, 16000f, 20000f
    };

    public static List<EqBandState> CreateDefaultBands()
    {
        var list = new List<EqBandState>(31);
        for (int i = 0; i < Frequencies.Length; i++)
        {
            var defaultType = i switch
            {
                0 => FilterType.LOW_SHELF,
                30 => FilterType.HIGH_SHELF,
                _ => FilterType.BELL
            };
            list.Add(new EqBandState
            {
                Index = i,
                FrequencyHz = Frequencies[i],
                GainDb = 0f,
                QFactor = 1.41f,
                FilterType = defaultType,
                Enabled = true
            });
        }
        return list;
    }

    public static string FormatFrequency(float hz) =>
        hz >= 1000f
            ? (hz % 1000f == 0f ? $"{hz / 1000f:0}k" : $"{hz / 1000f:0.##}k")
            : (hz % 1f == 0f ? $"{hz:0}" : $"{hz:0.#}");
}
