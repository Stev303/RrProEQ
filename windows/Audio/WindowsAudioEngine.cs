using System.Diagnostics;
using NAudio.CoreAudioApi;
using NAudio.Wave;
using NAudio.Wave.SampleProviders;
using RrProEQ.Windows.Models;
using RrProEQ.Windows.Security;

namespace RrProEQ.Windows.Audio;

public enum CaptureSourceKind
{
    AllBrowsersAuto,
    SpecificProcess,
    HardwareInput,
    EndpointLoopback
}

public sealed class AudioDeviceOption
{
    public string Id { get; init; } = "";
    public string Name { get; init; } = "";
    public CaptureSourceKind Kind { get; init; } = CaptureSourceKind.HardwareInput;
    public uint TargetProcessId { get; init; }
    public string ProcessName { get; init; } = "";

    public override string ToString() => Name;
}

public sealed class WindowsAudioEngine : ISampleProvider, IDisposable
{
    public const int EngineSampleRate = 48000;
    public const int EngineChannels = 2;

    private static readonly Dictionary<string, string> KnownBrowsers = new(StringComparer.OrdinalIgnoreCase)
    {
        ["chrome"] = "Google Chrome",
        ["msedge"] = "Microsoft Edge",
        ["brave"] = "Brave Browser",
        ["firefox"] = "Mozilla Firefox",
        ["opera"] = "Opera Browser",
        ["vivaldi"] = "Vivaldi Browser",
        ["arc"] = "Arc Browser",
        ["waterfox"] = "Waterfox",
        ["chromium"] = "Chromium"
    };

    public WaveFormat WaveFormat { get; } = WaveFormat.CreateIeeeFloatWaveFormat(EngineSampleRate, EngineChannels);

    private readonly object _dspLock = new();
    private readonly BiquadFilter[] _eqFilters = new BiquadFilter[31];
    private readonly BiquadFilter _clarityShelf = new();
    private readonly StereoPitchShifter _pitchShifter = new();
    private readonly FftSpectrumAnalyzer _fftAnalyzer = new();

    private List<EqBandState> _bands = Iso31Bands.CreateDefaultBands();
    private CompressorState _compressor = new();
    private MasterKnobsState _knobs = new();
    private Rotation360State _rotation360 = new();
    private float _transposeSemitones;
    private bool _isPoweredOn = true;

    private double _compEnvelopeDb = -96.0;
    private volatile float _currentGainReductionDb;
    private volatile float _outputLevelLeft;
    private volatile float _outputLevelRight;
    private volatile float _currentRotationAngleDeg;
    private volatile float _currentPanBalance;
    private double _oscillatorPhaseRad;

    private IWaveIn? _hardwareCaptureDevice;
    private ProcessAudioLoopbackCapture? _processCaptureDevice;
    private BufferedWaveProvider? _captureBuffer;
    private ISampleProvider? _captureSampleStream;
    private IWavePlayer? _outputPlayer;

    private readonly object _fileLock = new();
    private AudioFileReader? _audioFileReader;
    private ISampleProvider? _fileSampleStream;
    private volatile bool _isFilePlaying;
    private string _loadedFileName = "";
    private float[] _fileScratch = new float[8192];
    private float[] _captureScratch = new float[8192];

    public string RoutingStatusMessage { get; private set; } = "Siap memproses audio browser";
    public bool IsRoutingActive { get; private set; }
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
        ReconfigureAllFilters();
    }

    public static List<AudioDeviceOption> GetCaptureDevices()
    {
        var list = new List<AudioDeviceOption>();

        if (ProcessAudioLoopbackCapture.IsSupportedOnCurrentOs())
        {
            list.Add(new AudioDeviceOption
            {
                Id = "AUTO_ALL_BROWSERS",
                Name = "[Browser Direct] Otomatis Semua Browser (Chrome / Edge / Brave / Firefox / Opera)",
                Kind = CaptureSourceKind.AllBrowsersAuto
            });

            // Scan active audio sessions for running browsers & apps
            var seenBrowsers = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
            try
            {
                using var enumerator = new MMDeviceEnumerator();
                foreach (var endpoint in enumerator.EnumerateAudioEndPoints(DataFlow.Render, DeviceState.Active))
                {
                    try
                    {
                        var sessions = endpoint.AudioSessionManager.Sessions;
                        for (int i = 0; i < sessions.Count; i++)
                        {
                            var s = sessions[i];
                            uint pid = s.GetProcessID;
                            s.Dispose();
                            if (pid == 0 || pid == (uint)Environment.ProcessId) continue;

                            try
                            {
                                using var proc = Process.GetProcessById((int)pid);
                                string pName = proc.ProcessName;
                                if (KnownBrowsers.TryGetValue(pName, out string? friendlyBrowser) && seenBrowsers.Add(pName))
                                {
                                    list.Add(new AudioDeviceOption
                                    {
                                        Id = $"PROC_{pName}_{pid}",
                                        Name = $"[Browser Direct] {friendlyBrowser} ({pName}.exe)",
                                        Kind = CaptureSourceKind.SpecificProcess,
                                        TargetProcessId = pid,
                                        ProcessName = pName
                                    });
                                }
                            }
                            catch { }
                        }
                    }
                    catch { }
                    finally
                    {
                        endpoint.Dispose();
                    }
                }
            }
            catch { }

            // Also list any currently open known browser even before audio playback starts
            foreach (var kv in KnownBrowsers)
            {
                if (seenBrowsers.Contains(kv.Key)) continue;
                try
                {
                    var procs = Process.GetProcessesByName(kv.Key);
                    if (procs.Length > 0)
                    {
                        // Prefer main browser process (one with a window handle or earliest start)
                        var mainProc = procs.FirstOrDefault(p => p.MainWindowHandle != IntPtr.Zero) ?? procs[0];
                        uint pid = (uint)mainProc.Id;
                        seenBrowsers.Add(kv.Key);
                        list.Add(new AudioDeviceOption
                        {
                            Id = $"PROC_{kv.Key}_{pid}",
                            Name = $"[Browser Direct] {kv.Value} ({kv.Key}.exe)",
                            Kind = CaptureSourceKind.SpecificProcess,
                            TargetProcessId = pid,
                            ProcessName = kv.Key
                        });
                    }
                    foreach (var p in procs) p.Dispose();
                }
                catch { }
            }
        }

        // Physical Microphones / Line-In inputs
        try
        {
            using var enumerator = new MMDeviceEnumerator();
            foreach (var dev in enumerator.EnumerateAudioEndPoints(DataFlow.Capture, DeviceState.Active))
            {
                list.Add(new AudioDeviceOption
                {
                    Id = dev.ID,
                    Name = $"[Mic / Line-In] {dev.FriendlyName}",
                    Kind = CaptureSourceKind.HardwareInput
                });
                dev.Dispose();
            }
        }
        catch { }

        return list;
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
                    Name = dev.FriendlyName,
                    Kind = CaptureSourceKind.EndpointLoopback
                });
                dev.Dispose();
            }
        }
        catch { }
        return list;
    }

    private static (uint Pid, string ProcName, string FriendlyName)? FindActiveBrowserTarget()
    {
        // 1. Prioritize a browser that currently has an active audio session
        try
        {
            using var enumerator = new MMDeviceEnumerator();
            foreach (var endpoint in enumerator.EnumerateAudioEndPoints(DataFlow.Render, DeviceState.Active))
            {
                try
                {
                    var sessions = endpoint.AudioSessionManager.Sessions;
                    for (int i = 0; i < sessions.Count; i++)
                    {
                        var s = sessions[i];
                        uint pid = s.GetProcessID;
                        var state = s.State;
                        s.Dispose();
                        if (pid == 0 || pid == (uint)Environment.ProcessId) continue;

                        try
                        {
                            using var proc = Process.GetProcessById((int)pid);
                            if (KnownBrowsers.TryGetValue(proc.ProcessName, out string? friendly))
                            {
                                if (state == NAudio.CoreAudioApi.Interfaces.AudioSessionState.AudioSessionStateActive)
                                    return (pid, proc.ProcessName, friendly);
                            }
                        }
                        catch { }
                    }
                }
                catch { }
                finally
                {
                    endpoint.Dispose();
                }
            }
        }
        catch { }

        // 2. Otherwise pick any running browser process
        foreach (var kv in KnownBrowsers)
        {
            try
            {
                var procs = Process.GetProcessesByName(kv.Key);
                if (procs.Length > 0)
                {
                    var mainProc = procs.FirstOrDefault(p => p.MainWindowHandle != IntPtr.Zero) ?? procs[0];
                    uint pid = (uint)mainProc.Id;
                    foreach (var p in procs) p.Dispose();
                    return (pid, kv.Key, kv.Value);
                }
            }
            catch { }
        }

        return null;
    }

    public void StartAudioRouting(AudioDeviceOption? captureOpt, AudioDeviceOption? outputOpt)
    {
        StopAudioRouting();

        try
        {
            using var enumerator = new MMDeviceEnumerator();
            MMDevice? outMmDevice = null;
            if (outputOpt != null && !string.IsNullOrWhiteSpace(outputOpt.Id))
            {
                try { outMmDevice = enumerator.GetDevice(outputOpt.Id); } catch { }
            }
            outMmDevice ??= enumerator.GetDefaultAudioEndpoint(DataFlow.Render, Role.Multimedia);

            string sourceStatus = "Output Siap";

            if (captureOpt != null)
            {
                if (captureOpt.Kind == CaptureSourceKind.AllBrowsersAuto)
                {
                    var target = FindActiveBrowserTarget();
                    if (target.HasValue)
                    {
                        StartProcessLoopbackStream(target.Value.Pid, target.Value.ProcName);
                        sourceStatus = $"Browser Direct: {target.Value.FriendlyName} → {outMmDevice.FriendlyName}";
                    }
                    else
                    {
                        sourceStatus = $"Menunggu Browser terbuka (Chrome/Edge/Brave/Firefox) → {outMmDevice.FriendlyName}";
                    }
                }
                else if (captureOpt.Kind == CaptureSourceKind.SpecificProcess && captureOpt.TargetProcessId > 0)
                {
                    StartProcessLoopbackStream(captureOpt.TargetProcessId, captureOpt.ProcessName);
                    sourceStatus = $"Browser Direct: {captureOpt.Name} → {outMmDevice.FriendlyName}";
                }
                else if (captureOpt.Kind == CaptureSourceKind.HardwareInput && !string.IsNullOrWhiteSpace(captureOpt.Id))
                {
                    var capMmDevice = enumerator.GetDevice(captureOpt.Id);
                    _hardwareCaptureDevice = new WasapiCapture(capMmDevice);

                    _captureBuffer = new BufferedWaveProvider(_hardwareCaptureDevice.WaveFormat)
                    {
                        DiscardOnBufferOverflow = true,
                        BufferDuration = TimeSpan.FromMilliseconds(200)
                    };

                    ISampleProvider sp = _captureBuffer.ToSampleProvider();
                    if (sp.WaveFormat.Channels == 1)
                        sp = new MonoToStereoSampleProvider(sp);
                    if (sp.WaveFormat.SampleRate != EngineSampleRate)
                        sp = new WdlResamplingSampleProvider(sp, EngineSampleRate);

                    _captureSampleStream = sp;
                    _hardwareCaptureDevice.DataAvailable += (_, e) =>
                    {
                        if (e.BytesRecorded > 0)
                            _captureBuffer?.AddSamples(e.Buffer, 0, e.BytesRecorded);
                    };
                    _hardwareCaptureDevice.StartRecording();
                    sourceStatus = $"Mic/Line-In: {captureOpt.Name} → {outMmDevice.FriendlyName}";
                }
            }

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

            IsRoutingActive = true;
            RoutingStatusMessage = sourceStatus;
        }
        catch (Exception ex)
        {
            IsRoutingActive = false;
            RoutingStatusMessage = $"Audio Driver Notice: {ex.Message}";
        }
    }

    private void StartProcessLoopbackStream(uint pid, string procName)
    {
        _processCaptureDevice = new ProcessAudioLoopbackCapture(pid, procName);
        _captureBuffer = new BufferedWaveProvider(_processCaptureDevice.WaveFormat)
        {
            DiscardOnBufferOverflow = true,
            BufferDuration = TimeSpan.FromMilliseconds(180)
        };
        _captureSampleStream = _captureBuffer.ToSampleProvider();
        _processCaptureDevice.DataAvailable += (_, e) =>
        {
            if (e.BytesRecorded > 0)
                _captureBuffer?.AddSamples(e.Buffer, 0, e.BytesRecorded);
        };
        _processCaptureDevice.StartRecording();
    }

    public void StopAudioRouting()
    {
        IsRoutingActive = false;
        try { _processCaptureDevice?.StopRecording(); } catch { }
        try { _processCaptureDevice?.Dispose(); } catch { }
        _processCaptureDevice = null;

        try { _hardwareCaptureDevice?.StopRecording(); } catch { }
        try { _hardwareCaptureDevice?.Dispose(); } catch { }
        _hardwareCaptureDevice = null;

        _captureBuffer = null;
        _captureSampleStream = null;

        try { _outputPlayer?.Stop(); } catch { }
        try { _outputPlayer?.Dispose(); } catch { }
        _outputPlayer = null;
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
        for (int i = 0; i < 31 && i < _bands.Count; i++)
        {
            var b = _bands[i];
            if (b.Enabled)
                _eqFilters[i].Configure(b.FilterType, EngineSampleRate, b.FrequencyHz, b.GainDb, b.QFactor);
            else
                _eqFilters[i].Configure(FilterType.BELL, EngineSampleRate, b.FrequencyHz, 0.0, b.QFactor);
        }

        double clarityGainDb = (_knobs.Clarity / 100.0) * 7.5;
        _clarityShelf.Configure(FilterType.HIGH_SHELF, EngineSampleRate, 6500.0, clarityGainDb, 0.75);
    }

    public double ComputeCombinedEqResponseDb(double freqHz)
    {
        lock (_dspLock)
        {
            double totalDb = 0.0;
            for (int i = 0; i < 31 && i < _bands.Count; i++)
            {
                if (_bands[i].Enabled)
                    totalDb += _eqFilters[i].ComputeMagnitudeDb(EngineSampleRate, freqHz);
            }
            return totalDb;
        }
    }

    public float[] GetSpectrumMagnitudes()
    {
        lock (_dspLock)
        {
            return _fftAnalyzer.Compute31Bands(EngineSampleRate);
        }
    }

    public int Read(float[] buffer, int offset, int count)
    {
        Array.Clear(buffer, offset, count);

        var capStream = _captureSampleStream;
        if (capStream != null && _captureBuffer != null && _captureBuffer.BufferedBytes > 0)
        {
            if (_captureScratch.Length < count) _captureScratch = new float[count];
            int readCap = capStream.Read(_captureScratch, 0, count);
            for (int i = 0; i < readCap; i++)
            {
                buffer[offset + i] += _captureScratch[i];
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
                        buffer[offset + i] += _fileScratch[i];
                    }
                }
                else
                {
                    _isFilePlaying = false;
                }
            }
        }

        ProcessDspBuffer(buffer, offset, count);
        return count;
    }

    private void ProcessDspBuffer(float[] buffer, int offset, int count)
    {
        lock (_dspLock)
        {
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
            double attackCoeff = Math.Exp(-1.0 / (Math.Max(0.1, _compressor.AttackMs) * 0.001 * EngineSampleRate));
            double releaseCoeff = Math.Exp(-1.0 / (Math.Max(5.0, _compressor.ReleaseMs) * 0.001 * EngineSampleRate));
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
            double phaseStep = (2.0 * Math.PI * rotSpeed) / EngineSampleRate;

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
        StopAudioRouting();
        lock (_fileLock)
        {
            _isFilePlaying = false;
            _audioFileReader?.Dispose();
            _audioFileReader = null;
        }
    }
}
