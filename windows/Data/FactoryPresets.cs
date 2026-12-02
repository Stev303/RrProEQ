using RrProEQ.Windows.Models;

namespace RrProEQ.Windows.Data;

public static class FactoryPresets
{
    public static List<RrProEqPreset> GetAll() => new()
    {
        new RrProEqPreset
        {
            Id = -1,
            Name = "Flat Studio (Reference)",
            Category = PresetCategory.FACTORY,
            Bands = Iso31Bands.CreateDefaultBands(),
            Compressor = new CompressorState { Enabled = false },
            Knobs = new MasterKnobsState { Clarity = 0f, Virtualizer = 0f, LimiterCeilingDb = -0.3f, LimiterDriveDb = 0f, Surround = 0f },
            Rotation360 = new Rotation360State { Enabled = false, SpeedHz = 0.25f, Direction = RotationDirection.CLOCKWISE, DepthPercent = 75f, SurroundWidthPercent = 65f }
        },
        new RrProEqPreset
        {
            Id = -2,
            Name = "Vocal Presence & Air",
            Category = PresetCategory.FACTORY,
            Bands = BuildCustomCurve(new Dictionary<int, float>
            {
                [0] = -4.0f, [1] = -3.0f, [2] = -2.0f, [3] = -1.0f,
                [11] = -2.5f, [12] = -2.0f,
                [21] = 2.5f, [22] = 3.5f, [23] = 3.0f,
                [27] = 2.5f, [28] = 3.5f, [29] = 4.0f
            }, lowCutIndex: 2),
            Compressor = new CompressorState
            {
                Enabled = true, ThresholdDb = -20f, Ratio = 3.2f,
                AttackMs = 12f, ReleaseMs = 110f, KneeDb = 8f, MakeupGainDb = 2.0f
            },
            Knobs = new MasterKnobsState { Clarity = 48f, Virtualizer = 20f, LimiterCeilingDb = -0.5f, LimiterDriveDb = 1.5f, Surround = 15f }
        },
        new RrProEqPreset
        {
            Id = -3,
            Name = "Deep Punchy Bass",
            Category = PresetCategory.FACTORY,
            Bands = BuildCustomCurve(new Dictionary<int, float>
            {
                [1] = 4.5f, [2] = 6.0f, [3] = 5.5f, [4] = 4.0f, [5] = 2.5f,
                [11] = -2.0f, [12] = -2.5f, [13] = -1.5f,
                [22] = 1.5f, [25] = 2.5f, [28] = 3.0f
            }),
            Compressor = new CompressorState
            {
                Enabled = true, ThresholdDb = -16f, Ratio = 4.0f,
                AttackMs = 22f, ReleaseMs = 140f, KneeDb = 6f, MakeupGainDb = 2.5f
            },
            Knobs = new MasterKnobsState { Clarity = 30f, Virtualizer = 25f, LimiterCeilingDb = -0.3f, LimiterDriveDb = 2.0f, Surround = 10f }
        },
        new RrProEqPreset
        {
            Id = -4,
            Name = "Acoustic & Pop Warmth",
            Category = PresetCategory.FACTORY,
            Bands = BuildCustomCurve(new Dictionary<int, float>
            {
                [3] = 2.0f, [4] = 2.5f, [6] = 1.5f,
                [14] = -1.5f, [15] = -1.5f,
                [20] = 1.5f, [23] = 2.0f, [26] = 2.5f, [28] = 3.0f
            }),
            Compressor = new CompressorState
            {
                Enabled = true, ThresholdDb = -21f, Ratio = 2.5f,
                AttackMs = 18f, ReleaseMs = 160f, KneeDb = 10f, MakeupGainDb = 1.5f
            },
            Knobs = new MasterKnobsState { Clarity = 35f, Virtualizer = 35f, LimiterCeilingDb = -0.5f, LimiterDriveDb = 1.0f, Surround = 25f }
        },
        new RrProEqPreset
        {
            Id = -5,
            Name = "360° Live Concert Orbit",
            Category = PresetCategory.FACTORY,
            Bands = BuildCustomCurve(new Dictionary<int, float>
            {
                [2] = 3.5f, [3] = 4.0f, [4] = 2.5f,
                [12] = -2.0f, [16] = -1.5f,
                [22] = 2.5f, [24] = 3.5f, [27] = 4.0f, [29] = 3.5f
            }),
            Compressor = new CompressorState
            {
                Enabled = true, ThresholdDb = -17f, Ratio = 3.5f,
                AttackMs = 10f, ReleaseMs = 130f, KneeDb = 6f, MakeupGainDb = 2.5f
            },
            Knobs = new MasterKnobsState { Clarity = 45f, Virtualizer = 65f, LimiterCeilingDb = -0.4f, LimiterDriveDb = 2.5f, Surround = 55f },
            Rotation360 = new Rotation360State
            {
                Enabled = true, SpeedHz = 0.22f, Direction = RotationDirection.CLOCKWISE,
                DepthPercent = 82f, SurroundWidthPercent = 85f
            }
        },
        new RrProEqPreset
        {
            Id = -6,
            Name = "Gaming Footsteps & Detail",
            Category = PresetCategory.FACTORY,
            Bands = BuildCustomCurve(new Dictionary<int, float>
            {
                [0] = -6.0f, [1] = -5.0f, [2] = -4.0f, [3] = -2.5f,
                [19] = 3.0f, [20] = 4.5f, [21] = 5.5f, [22] = 5.0f, [23] = 4.0f, [25] = 3.0f
            }, lowCutIndex: 2),
            Compressor = new CompressorState
            {
                Enabled = true, ThresholdDb = -26f, Ratio = 5.0f,
                AttackMs = 4f, ReleaseMs = 80f, KneeDb = 4f, MakeupGainDb = 4.5f
            },
            Knobs = new MasterKnobsState { Clarity = 75f, Virtualizer = 70f, LimiterCeilingDb = -0.2f, LimiterDriveDb = 3.0f, Surround = 45f }
        }
    };

    private static List<EqBandState> BuildCustomCurve(Dictionary<int, float> gains, int? lowCutIndex = null)
    {
        var bands = Iso31Bands.CreateDefaultBands();
        foreach (var b in bands)
        {
            if (gains.TryGetValue(b.Index, out float g))
                b.GainDb = g;
            if (lowCutIndex.HasValue && b.Index == lowCutIndex.Value)
                b.FilterType = FilterType.LOW_CUT;
        }
        return bands;
    }
}
