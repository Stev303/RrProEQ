using RrProEQ.Windows.Models;

namespace RrProEQ.Windows.Audio;

public sealed class BiquadFilter
{
    private double _b0 = 1.0, _b1 = 0.0, _b2 = 0.0, _a1 = 0.0, _a2 = 0.0;
    private double _z1L, _z2L;
    private double _z1R, _z2R;

    public void ResetState()
    {
        _z1L = _z2L = _z1R = _z2R = 0.0;
    }

    public void Configure(FilterType type, double sampleRate, double freqHz, double gainDb, double qFactor)
    {
        freqHz = Math.Clamp(freqHz, 10.0, sampleRate * 0.48);
        qFactor = Math.Clamp(qFactor, 0.1, 12.0);
        gainDb = Math.Clamp(gainDb, -24.0, 24.0);

        if (type is FilterType.BELL or FilterType.LOW_SHELF or FilterType.HIGH_SHELF && Math.Abs(gainDb) < 0.01)
        {
            _b0 = 1.0; _b1 = 0.0; _b2 = 0.0; _a1 = 0.0; _a2 = 0.0;
            return;
        }

        double w0 = 2.0 * Math.PI * freqHz / sampleRate;
        double cosW0 = Math.Cos(w0);
        double sinW0 = Math.Sin(w0);
        double alpha = sinW0 / (2.0 * qFactor);
        double aAmp = Math.Pow(10.0, gainDb / 40.0);

        double b0, b1, b2, a0, a1, a2;

        switch (type)
        {
            case FilterType.LOW_SHELF:
            {
                double twoSqrtAAlpha = 2.0 * Math.Sqrt(aAmp) * alpha;
                b0 = aAmp * ((aAmp + 1.0) - (aAmp - 1.0) * cosW0 + twoSqrtAAlpha);
                b1 = 2.0 * aAmp * ((aAmp - 1.0) - (aAmp + 1.0) * cosW0);
                b2 = aAmp * ((aAmp + 1.0) - (aAmp - 1.0) * cosW0 - twoSqrtAAlpha);
                a0 = (aAmp + 1.0) + (aAmp - 1.0) * cosW0 + twoSqrtAAlpha;
                a1 = -2.0 * ((aAmp - 1.0) + (aAmp + 1.0) * cosW0);
                a2 = (aAmp + 1.0) + (aAmp - 1.0) * cosW0 - twoSqrtAAlpha;
                break;
            }
            case FilterType.HIGH_SHELF:
            {
                double twoSqrtAAlpha = 2.0 * Math.Sqrt(aAmp) * alpha;
                b0 = aAmp * ((aAmp + 1.0) + (aAmp - 1.0) * cosW0 + twoSqrtAAlpha);
                b1 = -2.0 * aAmp * ((aAmp - 1.0) + (aAmp + 1.0) * cosW0);
                b2 = aAmp * ((aAmp + 1.0) + (aAmp - 1.0) * cosW0 - twoSqrtAAlpha);
                a0 = (aAmp + 1.0) - (aAmp - 1.0) * cosW0 + twoSqrtAAlpha;
                a1 = 2.0 * ((aAmp - 1.0) - (aAmp + 1.0) * cosW0);
                a2 = (aAmp + 1.0) - (aAmp - 1.0) * cosW0 - twoSqrtAAlpha;
                break;
            }
            case FilterType.LOW_CUT:
            {
                b0 = (1.0 + cosW0) / 2.0;
                b1 = -(1.0 + cosW0);
                b2 = (1.0 + cosW0) / 2.0;
                a0 = 1.0 + alpha;
                a1 = -2.0 * cosW0;
                a2 = 1.0 - alpha;
                break;
            }
            case FilterType.HIGH_CUT:
            {
                b0 = (1.0 - cosW0) / 2.0;
                b1 = 1.0 - cosW0;
                b2 = (1.0 - cosW0) / 2.0;
                a0 = 1.0 + alpha;
                a1 = -2.0 * cosW0;
                a2 = 1.0 - alpha;
                break;
            }
            case FilterType.BELL:
            default:
            {
                b0 = 1.0 + alpha * aAmp;
                b1 = -2.0 * cosW0;
                b2 = 1.0 - alpha * aAmp;
                a0 = 1.0 + alpha / aAmp;
                a1 = -2.0 * cosW0;
                a2 = 1.0 - alpha / aAmp;
                break;
            }
        }

        _b0 = b0 / a0;
        _b1 = b1 / a0;
        _b2 = b2 / a0;
        _a1 = a1 / a0;
        _a2 = a2 / a0;
    }

    public float ProcessLeft(float input)
    {
        double outVal = _b0 * input + _z1L;
        _z1L = _b1 * input - _a1 * outVal + _z2L;
        _z2L = _b2 * input - _a2 * outVal;
        return (float)outVal;
    }

    public float ProcessRight(float input)
    {
        double outVal = _b0 * input + _z1R;
        _z1R = _b1 * input - _a1 * outVal + _z2R;
        _z2R = _b2 * input - _a2 * outVal;
        return (float)outVal;
    }

    public double ComputeMagnitudeDb(double sampleRate, double evalFreqHz)
    {
        double w = 2.0 * Math.PI * evalFreqHz / sampleRate;
        double cosW = Math.Cos(w);
        double sinW = Math.Sin(w);
        double cos2W = Math.Cos(2.0 * w);
        double sin2W = Math.Sin(2.0 * w);

        double numRe = _b0 + _b1 * cosW + _b2 * cos2W;
        double numIm = -_b1 * sinW - _b2 * sin2W;
        double denRe = 1.0 + _a1 * cosW + _a2 * cos2W;
        double denIm = -_a1 * sinW - _a2 * sin2W;

        double numMagSq = numRe * numRe + numIm * numIm;
        double denMagSq = Math.Max(1e-18, denRe * denRe + denIm * denIm);
        double mag = Math.Sqrt(numMagSq / denMagSq);
        return 20.0 * Math.Log10(Math.Max(1e-6, mag));
    }
}
