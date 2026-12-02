namespace RrProEQ.Windows.Audio;

public sealed class StereoPitchShifter
{
    private const int BufferSize = 8192;
    private const int WindowSamples = 2048;

    private readonly float[] _delayL = new float[BufferSize];
    private readonly float[] _delayR = new float[BufferSize];
    private int _writeIndex;
    private double _phase;

    public void Reset()
    {
        Array.Clear(_delayL);
        Array.Clear(_delayR);
        _writeIndex = 0;
        _phase = 0.0;
    }

    public void ProcessStereo(ref float left, ref float right, float semitones)
    {
        _delayL[_writeIndex] = left;
        _delayR[_writeIndex] = right;

        if (Math.Abs(semitones) < 0.05f)
        {
            _writeIndex = (_writeIndex + 1) & (BufferSize - 1);
            return;
        }

        double pitchRatio = Math.Pow(2.0, Math.Clamp(semitones, -12f, 12f) / 12.0);
        double phaseStep = (1.0 - pitchRatio) / WindowSamples;

        _phase += phaseStep;
        if (_phase >= 1.0) _phase -= 1.0;
        else if (_phase < 0.0) _phase += 1.0;

        double phaseA = _phase;
        double phaseB = (_phase + 0.5) % 1.0;

        double delayA = phaseA * WindowSamples;
        double delayB = phaseB * WindowSamples;

        double weightA = 0.5 * (1.0 - Math.Cos(2.0 * Math.PI * phaseA));
        double weightB = 0.5 * (1.0 - Math.Cos(2.0 * Math.PI * phaseB));

        float outLA = ReadInterpolated(_delayL, _writeIndex - delayA);
        float outLB = ReadInterpolated(_delayL, _writeIndex - delayB);

        float outRA = ReadInterpolated(_delayR, _writeIndex - delayA);
        float outRB = ReadInterpolated(_delayR, _writeIndex - delayB);

        left = (float)(outLA * weightA + outLB * weightB);
        right = (float)(outRA * weightA + outRB * weightB);

        _writeIndex = (_writeIndex + 1) & (BufferSize - 1);
    }

    private static float ReadInterpolated(float[] buffer, double readPos)
    {
        while (readPos < 0.0) readPos += BufferSize;
        int idx0 = ((int)readPos) & (BufferSize - 1);
        int idx1 = (idx0 + 1) & (BufferSize - 1);
        double frac = readPos - Math.Floor(readPos);
        return (float)(buffer[idx0] * (1.0 - frac) + buffer[idx1] * frac);
    }
}
