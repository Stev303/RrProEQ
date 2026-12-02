using System.Diagnostics;
using System.Runtime.InteropServices;
using Microsoft.Win32;

namespace RrProEQ.Windows.Audio;

public sealed class AsioDriverInfo
{
    public string Name { get; init; } = "";
    public Guid Clsid { get; init; }
    public bool IsAsioLinkPro => Name.Contains("ASIO Link Pro", StringComparison.OrdinalIgnoreCase)
                                  || Name.Contains("Link Pro", StringComparison.OrdinalIgnoreCase)
                                  || Name.Contains("ASIO4ALL", StringComparison.OrdinalIgnoreCase);

    public override string ToString() => IsAsioLinkPro ? $"{Name} [ASIO Link Pro]" : Name;
}

public sealed class AsioLinkProBridge : IDisposable
{
    private const int kAsioSuccess = 0x3f4847a0; // ASE_OK
    private const int kAsioSuccessTrue = 1;      // ASE_SUCCESS

    private const int kAsioSelectorSupported = 1;
    private const int kAsioEngineVersion = 2;
    private const int kAsioResetRequest = 3;
    private const int kAsioBufferSizeChange = 4;
    private const int kAsioLatenciesChanged = 6;
    private const int kAsioSupportsTimeInfo = 7;

    private const int ASIOSTInt16LSB = 16;
    private const int ASIOSTInt24LSB = 18;
    private const int ASIOSTInt32LSB = 19;
    private const int ASIOSTFloat32LSB = 20;
    private const int ASIOSTFloat64LSB = 21;

    private readonly object _stateLock = new();
    private IntPtr _asioComPtr = IntPtr.Zero;
    private AsioVtbl? _vtbl;
    private bool _isInitialized;
    private bool _isRunning;
    private bool _buffersCreated;

    private int _inputChannels;
    private int _outputChannels;
    private int _preferredBufferSize = 512;
    private double _sampleRate = 48000.0;

    private int _selectedInputPairStart;
    private int _selectedOutputPairStart;

    private AsioBufferInfo[]? _bufferInfos;
    private GCHandle _bufferInfosHandle;
    private IntPtr _asioCallbacksPtr = IntPtr.Zero;
    private GCHandle _callbacksHandle;

    private BufferSwitchDelegate? _bufferSwitchPin;
    private SampleRateDidChangeDelegate? _sampleRateChangedPin;
    private AsioMessageDelegate? _asioMessagePin;
    private BufferSwitchTimeInfoDelegate? _bufferSwitchTimeInfoPin;

    private float[] _inputInterleavedScratch = new float[8192];
    private float[] _outputInterleavedScratch = new float[8192];

    public event Action<float[], int, int, double>? AudioProcessCallback;

    public bool IsInitialized => _isInitialized;
    public bool IsRunning => _isRunning;
    public int InputChannelCount => _inputChannels;
    public int OutputChannelCount => _outputChannels;
    public int BufferSize => _preferredBufferSize;
    public double SampleRate => _sampleRate;
    public string ActiveDriverName { get; private set; } = "";

    public static List<AsioDriverInfo> EnumerateInstalledAsioDrivers()
    {
        var result = new List<AsioDriverInfo>();
        try
        {
            using var asioKey = Registry.LocalMachine.OpenSubKey(@"SOFTWARE\ASIO");
            if (asioKey == null) return result;

            foreach (var subKeyName in asioKey.GetSubKeyNames())
            {
                try
                {
                    using var driverKey = asioKey.OpenSubKey(subKeyName);
                    string? clsidStr = driverKey?.GetValue("CLSID")?.ToString();
                    if (!string.IsNullOrWhiteSpace(clsidStr) && Guid.TryParse(clsidStr, out Guid guid))
                    {
                        result.Add(new AsioDriverInfo
                        {
                            Name = subKeyName,
                            Clsid = guid
                        });
                    }
                }
                catch { }
            }
        }
        catch { }

        return result
            .OrderByDescending(d => d.IsAsioLinkPro)
            .ThenBy(d => d.Name, StringComparer.OrdinalIgnoreCase)
            .ToList();
    }

    public void ConfigureChannelPairs(int inputPairStartZeroBased, int outputPairStartZeroBased)
    {
        lock (_stateLock)
        {
            _selectedInputPairStart = Math.Max(0, inputPairStartZeroBased);
            _selectedOutputPairStart = Math.Max(0, outputPairStartZeroBased);
        }
    }

    public (bool Ok, string Message) StartDriver(AsioDriverInfo driver, int inputPairStartZeroBased, int outputPairStartZeroBased)
    {
        StopDriver();

        lock (_stateLock)
        {
            try
            {
                _selectedInputPairStart = Math.Max(0, inputPairStartZeroBased);
                _selectedOutputPairStart = Math.Max(0, outputPairStartZeroBased);

                IntPtr hWnd = Process.GetCurrentProcess().MainWindowHandle;
                if (hWnd == IntPtr.Zero)
                {
                    try
                    {
                        hWnd = System.Windows.Application.Current?.MainWindow != null
                            ? new System.Windows.Interop.WindowInteropHelper(System.Windows.Application.Current.MainWindow).Handle
                            : IntPtr.Zero;
                    }
                    catch { }
                }

                Guid clsid = driver.Clsid;
                Guid iid = driver.Clsid;
                int hr = CoCreateInstance(ref clsid, IntPtr.Zero, CLSCTX_INPROC_SERVER, ref iid, out IntPtr comPtr);
                if (hr != 0 || comPtr == IntPtr.Zero)
                {
                    return (false, $"Gagal memuat COM driver ASIO '{driver.Name}' (HRESULT 0x{hr:X8}).");
                }

                _asioComPtr = comPtr;
                _vtbl = ReadVtbl(comPtr);

                int initOk = _vtbl.init(_asioComPtr, hWnd);
                if (initOk == 0)
                {
                    ReleaseComOnly();
                    return (false, $"Driver ASIO '{driver.Name}' gagal diinisialisasi.");
                }

                _isInitialized = true;
                ActiveDriverName = driver.Name;

                int inCh = 0, outCh = 0;
                _vtbl.getChannels(_asioComPtr, ref inCh, ref outCh);
                _inputChannels = Math.Max(0, inCh);
                _outputChannels = Math.Max(0, outCh);

                int minSize = 0, maxSize = 0, prefSize = 512, gran = 0;
                _vtbl.getBufferSize(_asioComPtr, ref minSize, ref maxSize, ref prefSize, ref gran);
                _preferredBufferSize = prefSize > 0 ? prefSize : 512;

                double sr = 48000.0;
                int srStatus = _vtbl.getSampleRate(_asioComPtr, ref sr);
                if (srStatus != kAsioSuccess && srStatus != kAsioSuccessTrue && srStatus != 0)
                {
                    if (_vtbl.canSampleRate(_asioComPtr, 48000.0) == kAsioSuccess)
                    {
                        _vtbl.setSampleRate(_asioComPtr, 48000.0);
                    }
                    sr = 48000.0;
                }
                _sampleRate = sr > 8000 ? sr : 48000.0;

                CreateAsioBuffers();

                int startStatus = _vtbl.start(_asioComPtr);
                if (startStatus != kAsioSuccess && startStatus != kAsioSuccessTrue && startStatus != 0)
                {
                    DisposeBuffersInternal();
                    _vtbl.exit(_asioComPtr);
                    ReleaseComOnly();
                    return (false, $"Gagal menjalankan ASIO stream '{driver.Name}' (code {startStatus}).");
                }

                _isRunning = true;
                return (true, $"ASIO Link Pro Aktif: {driver.Name} • {_sampleRate:0} Hz • Buf {_preferredBufferSize} • In {_inputChannels}ch / Out {_outputChannels}ch");
            }
            catch (Exception ex)
            {
                StopDriver();
                return (false, $"Error ASIO Link Pro: {ex.Message}");
            }
        }
    }

    public void OpenControlPanel()
    {
        lock (_stateLock)
        {
            if (_asioComPtr != IntPtr.Zero && _vtbl != null && _isInitialized)
            {
                try { _vtbl.controlPanel(_asioComPtr); } catch { }
            }
        }
    }

    private void CreateAsioBuffers()
    {
        if (_vtbl == null || _asioComPtr == IntPtr.Zero) return;

        int totalBufs = _inputChannels + _outputChannels;
        if (totalBufs <= 0)
        {
            _outputChannels = Math.Max(2, _outputChannels);
            totalBufs = _inputChannels + _outputChannels;
        }

        _bufferInfos = new AsioBufferInfo[totalBufs];
        for (int i = 0; i < totalBufs; i++)
        {
            bool isInput = i < _inputChannels;
            int chNum = isInput ? i : (i - _inputChannels);
            _bufferInfos[i] = new AsioBufferInfo
            {
                isInput = isInput ? 1 : 0,
                channelNum = chNum,
                buffers0 = IntPtr.Zero,
                buffers1 = IntPtr.Zero
            };
        }

        _bufferInfosHandle = GCHandle.Alloc(_bufferInfos, GCHandleType.Pinned);
        IntPtr pInfos = _bufferInfosHandle.AddrOfPinnedObject();

        _bufferSwitchPin = OnBufferSwitch;
        _sampleRateChangedPin = OnSampleRateDidChange;
        _asioMessagePin = OnAsioMessage;
        _bufferSwitchTimeInfoPin = OnBufferSwitchTimeInfo;

        var callbacks = new AsioCallbacks
        {
            bufferSwitch = Marshal.GetFunctionPointerForDelegate(_bufferSwitchPin),
            sampleRateDidChange = Marshal.GetFunctionPointerForDelegate(_sampleRateChangedPin),
            asioMessage = Marshal.GetFunctionPointerForDelegate(_asioMessagePin),
            bufferSwitchTimeInfo = Marshal.GetFunctionPointerForDelegate(_bufferSwitchTimeInfoPin)
        };

        _callbacksHandle = GCHandle.Alloc(callbacks, GCHandleType.Pinned);
        _asioCallbacksPtr = _callbacksHandle.AddrOfPinnedObject();

        int createCode = _vtbl.createBuffers(_asioComPtr, pInfos, totalBufs, _preferredBufferSize, _asioCallbacksPtr);
        if (createCode != kAsioSuccess && createCode != kAsioSuccessTrue && createCode != 0)
        {
            throw new InvalidOperationException($"createBuffers gagal dengan kode {createCode}.");
        }

        _buffersCreated = true;
    }

    private void OnBufferSwitch(int doubleBufferIndex, int directProcess)
    {
        ProcessAsioBuffer(doubleBufferIndex);
    }

    private IntPtr OnBufferSwitchTimeInfo(IntPtr paramsPtr, int doubleBufferIndex, int directProcess)
    {
        ProcessAsioBuffer(doubleBufferIndex);
        return IntPtr.Zero;
    }

    private void ProcessAsioBuffer(int doubleBufferIndex)
    {
        if (!_isRunning || _bufferInfos == null) return;

        int frames = _preferredBufferSize;
        int stereoSamples = frames * 2;
        if (_inputInterleavedScratch.Length < stereoSamples)
            _inputInterleavedScratch = new float[stereoSamples];
        if (_outputInterleavedScratch.Length < stereoSamples)
            _outputInterleavedScratch = new float[stereoSamples];

        Array.Clear(_inputInterleavedScratch, 0, stereoSamples);

        int inStart = _selectedInputPairStart;
        int outStart = _selectedOutputPairStart;

        if (_inputChannels > 0 && inStart < _inputChannels)
        {
            int chL = inStart;
            int chR = (inStart + 1 < _inputChannels) ? (inStart + 1) : inStart;

            IntPtr ptrL = doubleBufferIndex == 0 ? _bufferInfos[chL].buffers0 : _bufferInfos[chL].buffers1;
            IntPtr ptrR = doubleBufferIndex == 0 ? _bufferInfos[chR].buffers0 : _bufferInfos[chR].buffers1;

            int stL = GetChannelSampleType(chL);
            int stR = GetChannelSampleType(chR);

            for (int f = 0; f < frames; f++)
            {
                float sL = ptrL != IntPtr.Zero ? ReadSampleFromAsioBuffer(ptrL, f, stL) : 0f;
                float sR = ptrR != IntPtr.Zero ? ReadSampleFromAsioBuffer(ptrR, f, stR) : sL;
                _inputInterleavedScratch[f * 2] = sL;
                _inputInterleavedScratch[f * 2 + 1] = sR;
            }
        }

        Array.Copy(_inputInterleavedScratch, _outputInterleavedScratch, stereoSamples);
        AudioProcessCallback?.Invoke(_outputInterleavedScratch, 0, stereoSamples, _sampleRate);

        if (_outputChannels > 0)
        {
            int chOutL = outStart < _outputChannels ? outStart : 0;
            int chOutR = (outStart + 1 < _outputChannels) ? (outStart + 1) : chOutL;

            int outIdxL = _inputChannels + chOutL;
            int outIdxR = _inputChannels + chOutR;

            IntPtr outPtrL = outIdxL < _bufferInfos.Length
                ? (doubleBufferIndex == 0 ? _bufferInfos[outIdxL].buffers0 : _bufferInfos[outIdxL].buffers1)
                : IntPtr.Zero;
            IntPtr outPtrR = outIdxR < _bufferInfos.Length
                ? (doubleBufferIndex == 0 ? _bufferInfos[outIdxR].buffers0 : _bufferInfos[outIdxR].buffers1)
                : IntPtr.Zero;

            int stOutL = GetChannelSampleType(outIdxL);
            int stOutR = GetChannelSampleType(outIdxR);

            for (int f = 0; f < frames; f++)
            {
                float sL = _outputInterleavedScratch[f * 2];
                float sR = _outputInterleavedScratch[f * 2 + 1];
                if (outPtrL != IntPtr.Zero) WriteSampleToAsioBuffer(outPtrL, f, stOutL, sL);
                if (outPtrR != IntPtr.Zero) WriteSampleToAsioBuffer(outPtrR, f, stOutR, sR);
            }
        }
    }

    private int GetChannelSampleType(int bufferInfoIndex)
    {
        if (_vtbl == null || _asioComPtr == IntPtr.Zero || _bufferInfos == null) return ASIOSTFloat32LSB;
        if (bufferInfoIndex < 0 || bufferInfoIndex >= _bufferInfos.Length) return ASIOSTFloat32LSB;

        try
        {
            var info = new AsioChannelInfo
            {
                channel = _bufferInfos[bufferInfoIndex].channelNum,
                isInput = _bufferInfos[bufferInfoIndex].isInput,
                isActive = 1,
                channelGroup = 0,
                type = 0,
                name = ""
            };
            if (_vtbl.getChannelInfo(_asioComPtr, ref info) == kAsioSuccess && info.type != 0)
                return info.type;
        }
        catch { }
        return ASIOSTFloat32LSB;
    }

    private static float ReadSampleFromAsioBuffer(IntPtr bufPtr, int frameIndex, int sampleType)
    {
        return sampleType switch
        {
            ASIOSTInt16LSB => Marshal.ReadInt16(bufPtr, frameIndex * 2) / 32768f,
            ASIOSTInt24LSB => ReadInt24AsFloat(bufPtr, frameIndex * 3),
            ASIOSTInt32LSB => Marshal.ReadInt32(bufPtr, frameIndex * 4) / 2147483648f,
            ASIOSTFloat64LSB => (float)ReadDouble(bufPtr, frameIndex * 8),
            _ => ReadSingle(bufPtr, frameIndex * 4)
        };
    }

    private static void WriteSampleToAsioBuffer(IntPtr bufPtr, int frameIndex, int sampleType, float value)
    {
        float clamped = Math.Clamp(value, -1f, 1f);
        switch (sampleType)
        {
            case ASIOSTInt16LSB:
                Marshal.WriteInt16(bufPtr, frameIndex * 2, (short)(clamped * 32767f));
                break;
            case ASIOSTInt24LSB:
                WriteInt24FromFloat(bufPtr, frameIndex * 3, clamped);
                break;
            case ASIOSTInt32LSB:
                Marshal.WriteInt32(bufPtr, frameIndex * 4, (int)(clamped * 2147483647f));
                break;
            case ASIOSTFloat64LSB:
                WriteDouble(bufPtr, frameIndex * 8, clamped);
                break;
            default:
                WriteSingle(bufPtr, frameIndex * 4, clamped);
                break;
        }
    }

    private static float ReadInt24AsFloat(IntPtr ptr, int byteOffset)
    {
        byte b0 = Marshal.ReadByte(ptr, byteOffset);
        byte b1 = Marshal.ReadByte(ptr, byteOffset + 1);
        sbyte b2 = (sbyte)Marshal.ReadByte(ptr, byteOffset + 2);
        int val = (b2 << 16) | (b1 << 8) | b0;
        return val / 8388608f;
    }

    private static void WriteInt24FromFloat(IntPtr ptr, int byteOffset, float value)
    {
        int val = (int)(value * 8388607f);
        Marshal.WriteByte(ptr, byteOffset, (byte)(val & 0xFF));
        Marshal.WriteByte(ptr, byteOffset + 1, (byte)((val >> 8) & 0xFF));
        Marshal.WriteByte(ptr, byteOffset + 2, (byte)((val >> 16) & 0xFF));
    }

    private static float ReadSingle(IntPtr ptr, int byteOffset)
    {
        int raw = Marshal.ReadInt32(ptr, byteOffset);
        return BitConverter.Int32BitsToSingle(raw);
    }

    private static void WriteSingle(IntPtr ptr, int byteOffset, float value)
    {
        int raw = BitConverter.SingleToInt32Bits(value);
        Marshal.WriteInt32(ptr, byteOffset, raw);
    }

    private static double ReadDouble(IntPtr ptr, int byteOffset)
    {
        long raw = Marshal.ReadInt64(ptr, byteOffset);
        return BitConverter.Int64BitsToDouble(raw);
    }

    private static void WriteDouble(IntPtr ptr, int byteOffset, double value)
    {
        long raw = BitConverter.DoubleToInt64Bits(value);
        Marshal.WriteInt64(ptr, byteOffset, raw);
    }

    private void OnSampleRateDidChange(double sRate)
    {
        if (sRate > 8000)
            _sampleRate = sRate;
    }

    private int OnAsioMessage(int selector, int value, IntPtr message, IntPtr opt)
    {
        return selector switch
        {
            kAsioSelectorSupported => value is kAsioEngineVersion or kAsioResetRequest or kAsioBufferSizeChange or kAsioLatenciesChanged or kAsioSupportsTimeInfo ? 1 : 0,
            kAsioEngineVersion => 2,
            kAsioSupportsTimeInfo => 1,
            kAsioResetRequest or kAsioBufferSizeChange or kAsioLatenciesChanged => 1,
            _ => 0
        };
    }

    public void StopDriver()
    {
        lock (_stateLock)
        {
            _isRunning = false;
            try
            {
                if (_vtbl != null && _asioComPtr != IntPtr.Zero && _isInitialized)
                {
                    _vtbl.stop(_asioComPtr);
                }
            }
            catch { }

            DisposeBuffersInternal();

            try
            {
                if (_vtbl != null && _asioComPtr != IntPtr.Zero && _isInitialized)
                {
                    _vtbl.exit(_asioComPtr);
                }
            }
            catch { }

            _isInitialized = false;
            ActiveDriverName = "";
            ReleaseComOnly();
        }
    }

    private void DisposeBuffersInternal()
    {
        try
        {
            if (_buffersCreated && _vtbl != null && _asioComPtr != IntPtr.Zero)
            {
                _vtbl.disposeBuffers(_asioComPtr);
            }
        }
        catch { }

        _buffersCreated = false;
        _bufferInfos = null;

        if (_bufferInfosHandle.IsAllocated) _bufferInfosHandle.Free();
        if (_callbacksHandle.IsAllocated) _callbacksHandle.Free();
        _asioCallbacksPtr = IntPtr.Zero;
    }

    private void ReleaseComOnly()
    {
        if (_asioComPtr != IntPtr.Zero)
        {
            try { Marshal.Release(_asioComPtr); } catch { }
            _asioComPtr = IntPtr.Zero;
        }
        _vtbl = null;
    }

    public void Dispose()
    {
        StopDriver();
    }

    #region ASIO COM Interop Definitions

    private const uint CLSCTX_INPROC_SERVER = 1;

    [DllImport("ole32.dll", ExactSpelling = true)]
    private static extern int CoCreateInstance(
        ref Guid rclsid,
        IntPtr pUnkOuter,
        uint dwClsContext,
        ref Guid riid,
        out IntPtr ppv);

    private static AsioVtbl ReadVtbl(IntPtr comObj)
    {
        IntPtr vtblPtr = Marshal.ReadIntPtr(comObj);
        int idx = 3;
        return new AsioVtbl
        {
            init = Marshal.GetDelegateForFunctionPointer<AsioInitFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            getDriverName = Marshal.GetDelegateForFunctionPointer<AsioGetDriverNameFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            getDriverVersion = Marshal.GetDelegateForFunctionPointer<AsioGetDriverVersionFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            getErrorMessage = Marshal.GetDelegateForFunctionPointer<AsioGetErrorMessageFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            start = Marshal.GetDelegateForFunctionPointer<AsioStartFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            stop = Marshal.GetDelegateForFunctionPointer<AsioStopFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            getChannels = Marshal.GetDelegateForFunctionPointer<AsioGetChannelsFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            getLatencies = Marshal.GetDelegateForFunctionPointer<AsioGetLatenciesFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            getBufferSize = Marshal.GetDelegateForFunctionPointer<AsioGetBufferSizeFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            canSampleRate = Marshal.GetDelegateForFunctionPointer<AsioCanSampleRateFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            getSampleRate = Marshal.GetDelegateForFunctionPointer<AsioGetSampleRateFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            setSampleRate = Marshal.GetDelegateForFunctionPointer<AsioSetSampleRateFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            getClockSources = Marshal.GetDelegateForFunctionPointer<AsioGetClockSourcesFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            setClockSource = Marshal.GetDelegateForFunctionPointer<AsioSetClockSourceFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            getSamplePosition = Marshal.GetDelegateForFunctionPointer<AsioGetSamplePositionFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            getChannelInfo = Marshal.GetDelegateForFunctionPointer<AsioGetChannelInfoFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            createBuffers = Marshal.GetDelegateForFunctionPointer<AsioCreateBuffersFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            disposeBuffers = Marshal.GetDelegateForFunctionPointer<AsioDisposeBuffersFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            controlPanel = Marshal.GetDelegateForFunctionPointer<AsioControlPanelFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            future = Marshal.GetDelegateForFunctionPointer<AsioFutureFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            outputReady = Marshal.GetDelegateForFunctionPointer<AsioOutputReadyFn>(Marshal.ReadIntPtr(vtblPtr, idx++ * IntPtr.Size)),
            exit = Marshal.GetDelegateForFunctionPointer<AsioExitFn>(Marshal.ReadIntPtr(vtblPtr, idx * IntPtr.Size))
        };
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct AsioBufferInfo
    {
        public int isInput;
        public int channelNum;
        public IntPtr buffers0;
        public IntPtr buffers1;
    }

    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Ansi, Pack = 4)]
    private struct AsioChannelInfo
    {
        public int channel;
        public int isInput;
        public int isActive;
        public int channelGroup;
        public int type;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 32)]
        public string name;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct AsioCallbacks
    {
        public IntPtr bufferSwitch;
        public IntPtr sampleRateDidChange;
        public IntPtr asioMessage;
        public IntPtr bufferSwitchTimeInfo;
    }

    [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
    private delegate void BufferSwitchDelegate(int doubleBufferIndex, int directProcess);

    [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
    private delegate void SampleRateDidChangeDelegate(double sampleRate);

    [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
    private delegate int AsioMessageDelegate(int selector, int value, IntPtr message, IntPtr opt);

    [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
    private delegate IntPtr BufferSwitchTimeInfoDelegate(IntPtr timeInfoPtr, int doubleBufferIndex, int directProcess);

    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioInitFn(IntPtr self, IntPtr sysHandle);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate void AsioGetDriverNameFn(IntPtr self, IntPtr name);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioGetDriverVersionFn(IntPtr self);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate void AsioGetErrorMessageFn(IntPtr self, IntPtr error);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioStartFn(IntPtr self);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioStopFn(IntPtr self);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioGetChannelsFn(IntPtr self, ref int numInputChannels, ref int numOutputChannels);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioGetLatenciesFn(IntPtr self, ref int inputLatency, ref int outputLatency);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioGetBufferSizeFn(IntPtr self, ref int minSize, ref int maxSize, ref int preferredSize, ref int granularity);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioCanSampleRateFn(IntPtr self, double sampleRate);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioGetSampleRateFn(IntPtr self, ref double sampleRate);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioSetSampleRateFn(IntPtr self, double sampleRate);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioGetClockSourcesFn(IntPtr self, IntPtr clocks, ref int numSources);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioSetClockSourceFn(IntPtr self, int reference);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioGetSamplePositionFn(IntPtr self, ref long samplePos, ref long timeStamp);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioGetChannelInfoFn(IntPtr self, ref AsioChannelInfo info);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioCreateBuffersFn(IntPtr self, IntPtr bufferInfos, int numChannels, int bufferSize, IntPtr asioCallbacks);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioDisposeBuffersFn(IntPtr self);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioControlPanelFn(IntPtr self);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioFutureFn(IntPtr self, int selector, IntPtr opt);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioOutputReadyFn(IntPtr self);
    [UnmanagedFunctionPointer(CallingConvention.ThisCall)] private delegate int AsioExitFn(IntPtr self);

    private sealed class AsioVtbl
    {
        public AsioInitFn init = null!;
        public AsioGetDriverNameFn getDriverName = null!;
        public AsioGetDriverVersionFn getDriverVersion = null!;
        public AsioGetErrorMessageFn getErrorMessage = null!;
        public AsioStartFn start = null!;
        public AsioStopFn stop = null!;
        public AsioGetChannelsFn getChannels = null!;
        public AsioGetLatenciesFn getLatencies = null!;
        public AsioGetBufferSizeFn getBufferSize = null!;
        public AsioCanSampleRateFn canSampleRate = null!;
        public AsioGetSampleRateFn getSampleRate = null!;
        public AsioSetSampleRateFn setSampleRate = null!;
        public AsioGetClockSourcesFn getClockSources = null!;
        public AsioSetClockSourceFn setClockSource = null!;
        public AsioGetSamplePositionFn getSamplePosition = null!;
        public AsioGetChannelInfoFn getChannelInfo = null!;
        public AsioCreateBuffersFn createBuffers = null!;
        public AsioDisposeBuffersFn disposeBuffers = null!;
        public AsioControlPanelFn controlPanel = null!;
        public AsioFutureFn future = null!;
        public AsioOutputReadyFn outputReady = null!;
        public AsioExitFn exit = null!;
    }

    #endregion
}
