using NAudio.CoreAudioApi;
using NAudio.Wave;
using NAudio.Wave.SampleProviders;
using RrProEQ.Windows.Models;

namespace RrProEQ.Windows.Audio;

public sealed class AudioDeviceOption
{
    public string Id { get; init; } = "";
    public string Name { get; init; } = "";

    public override string ToString() => Name;
}

public sealed class WindowsAudioEngine : ISampleProvider, IDisposable
{
    public const int EngineSampleRate = 48000;
    public const int EngineChannels = 2;

    public WaveFormat WaveFormat { get; } = WaveFormat.CreateIeeeFloatWaveFormat(EngineSampleRate, EngineChannels);

    private readonly object _dspLock = new();
    private readonly BiquadFilter[] _eqFilters = new BiquadFilter[31];
    private readonly BiquadFilter _clarityShelf = new();
    private readonly StereoPitchShifter _pitchShifter = new();
    private readonly FftSpectrumAnalyzer _fftAnalyzer = new();
    private readonly AsioLinkProBridge _asioBridge = new();

    private List<EqBandState> _bands = Iso31Bands.CreateDefaultBands();
    private CompressorState _compressor = new();
    private MasterKnobsState _knobs = new();
    private Rotation360State _rotation360 = new();
    private float _transposeSemitones;
    private bool _isPoweredOn = true;
    private double _activeSampleRate = EngineSampleRate;

    private double _compEnvelopeDb = -96.0;
    private volatile float _currentGainReductionDb;
    private volatile float _outputLevelLeft;
    private volatile float _outputLevelRight;
    private volatile float _currentRotationAngleDeg;
    private volatile float _currentPanBalance;
    private double _oscillatorPhaseRad;

    private IWavePlayer? _outputPlayer;
    private volatile bool _isAsioActive;

    private readonly object _fileLock = new();
    private AudioFileReader? _audioFileReader;
    private ISampleProvider? _fileSampleStream;
    private volatile bool _isFilePlaying;
    private string _loadedFileName = "";
    private float[] _fileScratch = new float[8192];

    public string RoutingStatusMessage { get; private set; } = "Mesin DSP 48kHz Stereo Siap";
    public bool IsOutputActive => _outputPlayer != null || _isAsioActive;
    public bool IsAsioActive => _isAsioActive;
    public string LoadedFileName => _loadedFileName;
    public bool IsFilePlaying => _isFilePlaying;
    public TimeSpan FileDuration => _audioFileReader?.TotalTime ?? TimeSpan.Zero;
    public TimeSpan FilePosition => _audioFileReader?.CurrentTime ?? TimeSpan.Zero;

    public float CurrentGainReductionDb => _currentGainReductionDb;
    public float OutputLevelLeft => _outputLevelLeft;
    public float OutputLevelRight => _outputLevelRight;
    public float CurrentRotationAngleDeg => _currentRotationAngleDeg;
    public float CurrentPanBalance => _currentPanBalance;

    public WindowsAudioEngine()
    {
        for (int i = 0; i < 31; i++)
        {
            _eqFilters[i] = new BiquadFilter();
        }
        _asioBridge.AudioProcessCallback += OnAsioAudioProcess;
        ReconfigureAllFilters();
    }

    public static List<AudioDeviceOption> GetOutputDevices()
    {
        var list = new List<AudioDeviceOption>();
        try
        {
            using var enumerator = new MMDeviceEnumerator();
            foreach (var dev in enumerator.EnumerateAudioEndPoints(DataFlow.Render, DeviceState.Active))
            {
                list.Add(new AudioDeviceOption
                {
                    Id = dev.ID,
                    Name = dev.FriendlyName
                });
                dev.Dispose();
            }
        }
        catch { }
        return list;
    }

    public static List<AsioDriverInfo> GetAsioDrivers() => AsioLinkProBridge.EnumerateInstalledAsioDrivers();

    public void StartOutputEngine(AudioDeviceOption? outputOpt)
    {
        StopAllAudioBackends();
        _activeSampleRate = EngineSampleRate;
        ReconfigureAllFilters();

        try
        {
            using var enumerator = new MMDeviceEnumerator();
            MMDevice? outMmDevice = null;
            if (outputOpt != null && !string.IsNullOrWhiteSpace(outputOpt.Id))
            {
                try { outMmDevice = enumerator.GetDevice(outputOpt.Id); } catch { }
            }
            outMmDevice ??= enumerator.GetDefaultAudioEndpoint(DataFlow.Render, Role.Multimedia);

            try
            {
                var wasapiOut = new WasapiOut(outMmDevice, AudioClientShareMode.Shared, false, 45);
                wasapiOut.Init(this);
                wasapiOut.Play();
                _outputPlayer = wasapiOut;
            }
            catch
            {
                var waveOut = new WaveOutEvent { DesiredLatency = 65 };
                waveOut.Init(this);
                waveOut.Play();
                _outputPlayer = waveOut;
            }

            RoutingStatusMessage = $"Output Aktif: {outMmDevice.FriendlyName} (48kHz Stereo DSP)";
        }
        catch (Exception ex)
        {
            RoutingStatusMessage = $"Audio Output Notice: {ex.Message}";
        }
    }

    public bool StartAsioLinkPro(AsioDriverInfo driver, int inputPairStartZeroBased, int outputPairStartZeroBased)
    {
        StopAllAudioBackends();

        var (ok, msg) = _asioBridge.StartDriver(driver, inputPairStartZeroBased, outputPairStartZeroBased);
        if (ok)
        {
            _isAsioActive = true;
            lock (_dspLock)
            {
                _activeSampleRate = _asioBridge.SampleRate > 8000 ? _asioBridge.SampleRate : EngineSampleRate;
                ReconfigureAllFilters();
            }
            RoutingStatusMessage = msg;
            return true;
        }

        RoutingStatusMessage = msg;
        return false;
    }

    public void ConfigureAsioChannelPairs(int inputPairStartZeroBased, int outputPairStartZeroBased)
    {
        _asioBridge.ConfigureChannelPairs(inputPairStartZeroBased, outputPairStartZeroBased);
    }

    public void OpenAsioControlPanel() => _asioBridge.OpenControlPanel();

    public void StopAllAudioBackends()
    {
        _isAsioActive = false;
        _asioBridge.StopDriver();

        try { _outputPlayer?.Stop(); } catch { }
        try { _outputPlayer?.Dispose(); } catch { }
        _outputPlayer = null;
    }

    private void OnAsioAudioProcess(float[] stereoBuffer, int offset, int count, double asioSampleRate)
    {
        if (Math.Abs(_activeSampleRate - asioSampleRate) > 1.0 && asioSampleRate > 8000)
        {
            lock (_dspLock)
            {
                _activeSampleRate = asioSampleRate;
                ReconfigureAllFilters();
            }
        }

        lock (_fileLock)
        {
            if (_isFilePlaying && _fileSampleStream != null && _audioFileReader != null)
            {
                if (_fileScratch.Length < count) _fileScratch = new float[count];
                int readFile = _fileSampleStream.Read(_fileScratch, 0, count);
                if (readFile > 0)
                {
                    for (int i = 0; i < readFile; i++)
                    {
                        stereoBuffer[offset + i] += _fileScratch[i];
                    }
                }
                else
                {
                    _isFilePlaying = false;
                }
            }
        }

        ProcessDspBuffer(stereoBuffer, offset, count, asioSampleRate > 8000 ? asioSampleRate : _activeSampleRate);
    }

    public void LoadAudioFile(string filePath)
    {
        lock (_fileLock)
        {
            _isFilePlaying = false;
            _audioFileReader?.Dispose();
            _audioFileReader = null;
            _fileSampleStream = null;

            var reader = new AudioFileReader(filePath);
            ISampleProvider sp = reader;
            if (sp.WaveFormat.Channels == 1)
                sp = new MonoToStereoSampleProvider(sp);
            if (sp.WaveFormat.SampleRate != EngineSampleRate)
                sp = new WdlResamplingSampleProvider(sp, EngineSampleRate);

            _audioFileReader = reader;
            _fileSampleStream = sp;
            _loadedFileName = System.IO.Path.GetFileName(filePath);
            _isFilePlaying = true;
        }
    }

    public void ToggleFilePlayPause()
    {
        lock (_fileLock)
        {
            if (_audioFileReader == null) return;
            if (!_isFilePlaying && _audioFileReader.CurrentTime >= _audioFileReader.TotalTime - TimeSpan.FromMilliseconds(150))
            {
                _audioFileReader.Position = 0;
            }
            _isFilePlaying = !_isFilePlaying;
        }
    }

    public void StopFilePlayback()
    {
        lock (_fileLock)
        {
            _isFilePlaying = false;
            if (_audioFileReader != null)
                _audioFileReader.Position = 0;
        }
    }

    public void SeekFile(double progressNormalized)
    {
        lock (_fileLock)
        {
            if (_audioFileReader == null || _audioFileReader.Length <= 0) return;
            long targetByte = (long)(Math.Clamp(progressNormalized, 0.0, 1.0) * _audioFileReader.Length);
            targetByte -= targetByte % _audioFileReader.WaveFormat.BlockAlign;
            _audioFileReader.Position = Math.Clamp(targetByte, 0, _audioFileReader.Length);
        }
    }

    public void UpdateParameters(
        bool isPoweredOn,
        List<EqBandState> bands,
        CompressorState compressor,
        MasterKnobsState knobs,
        Rotation360State rotation360,
        float transposeSemitones)
    {
        lock (_dspLock)
        {
            _isPoweredOn = isPoweredOn;
            _bands = bands;
            _compressor = compressor;
            _knobs = knobs;
            _rotation360 = rotation360;
            _transposeSemitones = Math.Clamp(transposeSemitones, -12f, 12f);
            ReconfigureAllFilters();
        }
    }

    private void ReconfigureAllFilters()
    {
        double sr = _activeSampleRate > 8000 ? _activeSampleRate : EngineSampleRate;
        for (int i = 0; i < 31 && i < _bands.Count; i++)
        {
            var b = _bands[i];
            if (b.Enabled)
                _eqFilters[i].Configure(b.FilterType, sr, b.FrequencyHz, b.GainDb, b.QFactor);
            else
                _eqFilters[i].Configure(FilterType.BELL, sr, b.FrequencyHz, 0.0, b.QFactor);
        }

        double clarityGainDb = (_knobs.Clarity / 100.0) * 7.5;
        _clarityShelf.Configure(FilterType.HIGH_SHELF, sr, 6500.0, clarityGainDb, 0.75);
    }

    public double ComputeCombinedEqResponseDb(double freqHz)
    {
        lock (_dspLock)
        {
            double sr = _activeSampleRate > 8000 ? _activeSampleRate : EngineSampleRate;
            double totalDb = 0.0;
            for (int i = 0; i < 31 && i < _bands.Count; i++)
            {
                if (_bands[i].Enabled)
                    totalDb += _eqFilters[i].ComputeMagnitudeDb(sr, freqHz);
            }
            return totalDb;
        }
    }

    public float[] GetSpectrumMagnitudes()
    {
        lock (_dspLock)
        {
            double sr = _activeSampleRate > 8000 ? _activeSampleRate : EngineSampleRate;
            return _fftAnalyzer.Compute31Bands(sr);
        }
    }

    public int Read(float[] buffer, int offset, int count)
    {
        Array.Clear(buffer, offset, count);

        lock (_fileLock)
        {
            if (_isFilePlaying && _fileSampleStream != null && _audioFileReader != null)
            {
                if (_fileScratch.Length < count) _fileScratch = new float[count];
                int readFile = _fileSampleStream.Read(_fileScratch, 0, count);
                if (readFile > 0)
                {
                    for (int i = 0; i < readFile; i++)
                    {
                        buffer[offset + i] += _fileScratch[i];
                    }
                }
                else
                {
                    _isFilePlaying = false;
                }
            }
        }

        ProcessDspBuffer(buffer, offset, count, _activeSampleRate);
        return count;
    }

    private void ProcessDspBuffer(float[] buffer, int offset, int count, double sampleRate)
    {
        lock (_dspLock)
        {
            double sr = sampleRate > 8000 ? sampleRate : EngineSampleRate;
            int frames = count / 2;
            float peakL = 0f;
            float peakR = 0f;

            if (!_isPoweredOn)
            {
                for (int f = 0; f < frames; f++)
                {
                    int idx = offset + f * 2;
                    float l = buffer[idx];
                    float r = buffer[idx + 1];
                    _fftAnalyzer.PushMonoSample((l + r) * 0.5f);
                    peakL = Math.Max(peakL, Math.Abs(l));
                    peakR = Math.Max(peakR, Math.Abs(r));
                }
                _outputLevelLeft = peakL;
                _outputLevelRight = peakR;
                _currentGainReductionDb = 0f;
                return;
            }

            if (Math.Abs(_transposeSemitones) >= 0.05f)
            {
                for (int f = 0; f < frames; f++)
                {
                    int pIdx = offset + f * 2;
                    float pL = buffer[pIdx];
                    float pR = buffer[pIdx + 1];
                    _pitchShifter.ProcessStereo(ref pL, ref pR, _transposeSemitones);
                    buffer[pIdx] = pL;
                    buffer[pIdx + 1] = pR;
                }
            }

            bool compEnabled = _compressor.Enabled;
            double threshDb = _compressor.ThresholdDb;
            double ratio = Math.Max(1.0, _compressor.Ratio);
            double kneeDb = Math.Max(0.0, _compressor.KneeDb);
            double halfKnee = kneeDb * 0.5;
            double attackCoeff = Math.Exp(-1.0 / (Math.Max(0.1, _compressor.AttackMs) * 0.001 * sr));
            double releaseCoeff = Math.Exp(-1.0 / (Math.Max(5.0, _compressor.ReleaseMs) * 0.001 * sr));
            double autoMakeupDb = _compressor.AutoMakeup
                ? Math.Clamp((-threshDb) * (1.0 - 1.0 / ratio) * 0.45, 0.0, 12.0)
                : 0.0;
            double makeupLinear = DbToLinear(_compressor.MakeupGainDb + autoMakeupDb);

            bool clarityActive = _knobs.Clarity > 0.5f;
            double widthAmount = Math.Clamp((_knobs.Virtualizer * 0.6 + _knobs.Surround * 0.8) / 100.0, 0.0, 1.4);
            double driveLinear = DbToLinear(_knobs.LimiterDriveDb);
            double ceilingLinear = DbToLinear(Math.Clamp(_knobs.LimiterCeilingDb, -12.0f, 0.0f));

            bool rotEnabled = _rotation360.Enabled;
            double rotSpeed = Math.Clamp(_rotation360.SpeedHz, 0.05, 2.0);
            double rotDepth = Math.Clamp(_rotation360.DepthPercent / 100.0, 0.0, 1.0);
            double rotWidth = Math.Clamp(_rotation360.SurroundWidthPercent / 100.0, 0.0, 1.0);
            var rotDir = _rotation360.Direction;
            double phaseStep = (2.0 * Math.PI * rotSpeed) / sr;

            double maxGrDb = 0.0;

            for (int f = 0; f < frames; f++)
            {
                int idx = offset + f * 2;
                double l = buffer[idx];
                double r = buffer[idx + 1];

                float sL = (float)l;
                float sR = (float)r;

                for (int b = 0; b < 31 && b < _bands.Count; b++)
                {
                    if (_bands[b].Enabled && (Math.Abs(_bands[b].GainDb) > 0.02f ||
                        _bands[b].FilterType == FilterType.LOW_CUT ||
                        _bands[b].FilterType == FilterType.HIGH_CUT))
                    {
                        sL = _eqFilters[b].ProcessLeft(sL);
                        sR = _eqFilters[b].ProcessRight(sR);
                    }
                }

                if (clarityActive)
                {
                    sL = _clarityShelf.ProcessLeft(sL);
                    sR = _clarityShelf.ProcessRight(sR);
                }

                l = sL;
                r = sR;

                if (compEnabled)
                {
                    double level = Math.Max(Math.Abs(l), Math.Abs(r));
                    double levelDb = 20.0 * Math.Log10(level + 1e-12);
                    double coeff = levelDb > _compEnvelopeDb ? attackCoeff : releaseCoeff;
                    _compEnvelopeDb = coeff * _compEnvelopeDb + (1.0 - coeff) * levelDb;

                    double overDb = _compEnvelopeDb - threshDb;
                    double gainReductionDb = 0.0;
                    if (kneeDb > 0.0 && overDb > -halfKnee && overDb < halfKnee)
                    {
                        double x = overDb + halfKnee;
                        gainReductionDb = ((1.0 - 1.0 / ratio) * x * x) / (2.0 * kneeDb);
                    }
                    else if (overDb >= halfKnee)
                    {
                        gainReductionDb = overDb * (1.0 - 1.0 / ratio);
                    }

                    maxGrDb = Math.Max(maxGrDb, gainReductionDb);
                    double compGain = DbToLinear(-gainReductionDb) * makeupLinear;
                    l *= compGain;
                    r *= compGain;
                }

                if (widthAmount > 0.01)
                {
                    double mid = 0.5 * (l + r);
                    double side = 0.5 * (l - r) * (1.0 + widthAmount * 0.75);
                    l = mid + side;
                    r = mid - side;
                }

                if (rotEnabled)
                {
                    _oscillatorPhaseRad += phaseStep;
                    if (_oscillatorPhaseRad > 2.0 * Math.PI * 1000.0)
                        _oscillatorPhaseRad -= 2.0 * Math.PI * 1000.0;

                    double angleRad = rotDir switch
                    {
                        RotationDirection.CLOCKWISE => _oscillatorPhaseRad,
                        RotationDirection.COUNTER_CLOCKWISE => -_oscillatorPhaseRad,
                        RotationDirection.PING_PONG => Math.Sin(_oscillatorPhaseRad) * (Math.PI * 0.5),
                        _ => _oscillatorPhaseRad
                    };

                    double azimuth = Math.Sin(angleRad) * rotDepth;
                    double frontRear = Math.Cos(angleRad);
                    double panAngle = (azimuth + 1.0) * (Math.PI * 0.25);
                    double gainL = Math.Cos(panAngle) * Math.Sqrt(2.0);
                    double gainR = Math.Sin(panAngle) * Math.Sqrt(2.0);

                    double rearAtten = 1.0 - (0.18 * rotDepth * (1.0 - frontRear) * 0.5);
                    double cross = (l - r) * (0.22 * rotWidth * Math.Abs(azimuth));

                    double newL = (l * gainL + cross) * rearAtten;
                    double newR = (r * gainR - cross) * rearAtten;
                    l = newL;
                    r = newR;

                    if (f == frames - 1)
                    {
                        double deg = (angleRad * 180.0 / Math.PI) % 360.0;
                        if (deg < 0) deg += 360.0;
                        _currentRotationAngleDeg = (float)deg;
                        _currentPanBalance = (float)azimuth;
                    }
                }

                l = SoftLimit(l * driveLinear, ceilingLinear);
                r = SoftLimit(r * driveLinear, ceilingLinear);

                float outL = (float)l;
                float outR = (float)r;
                buffer[idx] = outL;
                buffer[idx + 1] = outR;

                _fftAnalyzer.PushMonoSample((outL + outR) * 0.5f);
                peakL = Math.Max(peakL, Math.Abs(outL));
                peakR = Math.Max(peakR, Math.Abs(outR));
            }

            _currentGainReductionDb = (float)maxGrDb;
            _outputLevelLeft = peakL;
            _outputLevelRight = peakR;
        }
    }

    private static double SoftLimit(double sample, double ceiling)
    {
        if (ceiling <= 1e-6) return 0.0;
        double norm = sample / ceiling;
        if (Math.Abs(norm) <= 0.85) return sample;
        return Math.Tanh(norm) * ceiling;
    }

    private static double DbToLinear(double db) => Math.Pow(10.0, db / 20.0);

    public void Dispose()
    {
        StopAllAudioBackends();
        _asioBridge.Dispose();
        lock (_fileLock)
        {
            _isFilePlaying = false;
            _audioFileReader?.Dispose();
            _audioFileReader = null;
        }
    }
}
