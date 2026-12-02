using RrProEQ.Windows.Models;

namespace RrProEQ.Windows.Audio;

public sealed class FftSpectrumAnalyzer
{
    private const int FftSize = 1024;
    private readonly float[] _ringBuffer = new float[FftSize];
    private readonly double[] _hannWindow = new double[FftSize];
    private readonly double[] _re = new double[FftSize];
    private readonly double[] _im = new double[FftSize];
    private readonly float[] _smoothedBands = new float[31];
    private int _writePos;

    public FftSpectrumAnalyzer()
    {
        for (int i = 0; i < FftSize; i++)
        {
            _hannWindow[i] = 0.5 * (1.0 - Math.Cos(2.0 * Math.PI * i / (FftSize - 1)));
        }
    }

    public void PushMonoSample(float sample)
    {
        _ringBuffer[_writePos] = sample;
        _writePos = (_writePos + 1) & (FftSize - 1);
    }

    public float[] Compute31Bands(double sampleRate)
    {
        for (int i = 0; i < FftSize; i++)
        {
            int idx = (_writePos + i) & (FftSize - 1);
            _re[i] = _ringBuffer[idx] * _hannWindow[i];
            _im[i] = 0.0;
        }

        RunRadix2Fft(_re, _im);

        double binWidth = sampleRate / FftSize;
        int halfBins = FftSize / 2;

        for (int b = 0; b < 31; b++)
        {
            float centerFreq = Iso31Bands.Frequencies[b];
            float lowFreq = b == 0 ? 15f : (Iso31Bands.Frequencies[b - 1] + centerFreq) * 0.5f;
            float highFreq = b == 30 ? 22000f : (centerFreq + Iso31Bands.Frequencies[b + 1]) * 0.5f;

            int startBin = Math.Clamp((int)(lowFreq / binWidth), 1, halfBins - 1);
            int endBin = Math.Clamp((int)(highFreq / binWidth), startBin, halfBins - 1);

            double peakMag = 0.0;
            for (int k = startBin; k <= endBin; k++)
            {
                double mag = Math.Sqrt(_re[k] * _re[k] + _im[k] * _im[k]) / (FftSize * 0.25);
                if (mag > peakMag) peakMag = mag;
            }

            double db = 20.0 * Math.Log10(Math.Max(1e-5, peakMag));
            float normalized = (float)Math.Clamp((db + 64.0) / 64.0, 0.0, 1.0);

            if (normalized > _smoothedBands[b])
                _smoothedBands[b] = _smoothedBands[b] * 0.35f + normalized * 0.65f;
            else
                _smoothedBands[b] = _smoothedBands[b] * 0.84f + normalized * 0.16f;
        }

        return (float[])_smoothedBands.Clone();
    }

    private static void RunRadix2Fft(double[] re, double[] im)
    {
        int n = re.Length;
        int j = 0;
        for (int i = 0; i < n - 1; i++)
        {
            if (i < j)
            {
                (re[i], re[j]) = (re[j], re[i]);
                (im[i], im[j]) = (im[j], im[i]);
            }
            int k = n >> 1;
            while (k <= j)
            {
                j -= k;
                k >>= 1;
            }
            j += k;
        }

        for (int len = 2; len <= n; len <<= 1)
        {
            double ang = -2.0 * Math.PI / len;
            double wLenRe = Math.Cos(ang);
            double wLenIm = Math.Sin(ang);

            for (int i = 0; i < n; i += len)
            {
                double wRe = 1.0;
                double wIm = 0.0;
                int half = len >> 1;
                for (int k = 0; k < half; k++)
                {
                    double uRe = re[i + k];
                    double uIm = im[i + k];
                    double vRe = re[i + k + half] * wRe - im[i + k + half] * wIm;
                    double vIm = re[i + k + half] * wIm + im[i + k + half] * wRe;

                    re[i + k] = uRe + vRe;
                    im[i + k] = uIm + vIm;
                    re[i + k + half] = uRe - vRe;
                    im[i + k + half] = uIm - vIm;

                    double nextWRe = wRe * wLenRe - wIm * wLenIm;
                    wIm = wRe * wLenIm + wIm * wLenRe;
                    wRe = nextWRe;
                }
            }
        }
    }
}
