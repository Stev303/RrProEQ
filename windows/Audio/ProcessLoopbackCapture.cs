using System.Diagnostics;
using System.Runtime.InteropServices;
using NAudio.CoreAudioApi;
using NAudio.Wave;

namespace RrProEQ.Windows.Audio;

/// <summary>
/// Captures audio directly from a specific Windows process (e.g., Chrome, Edge, Brave, Firefox, Opera)
/// using Windows 10 (Build 20348+) / Windows 11 WASAPI Process Loopback API without requiring VB-CABLE
/// or system-wide speaker loopback. Also mutes the browser's raw output session so only EQ-processed audio is heard.
/// </summary>
public sealed class ProcessAudioLoopbackCapture : IDisposable
{
    public const string VirtualLoopbackDeviceId = "VIRTUAL_AUDIO_DEVICE_PROCESS_LOOPBACK";

    private const int AUDIOCLIENT_ACTIVATION_TYPE_PROCESS_LOOPBACK = 1;
    private const int PROCESS_LOOPBACK_MODE_INCLUDE_TARGET_PROCESS_TREE = 0;

    private const int AUDCLNT_SHAREMODE_SHARED = 0;
    private const int AUDCLNT_STREAMFLAGS_LOOPBACK = 0x00020000;
    private const int AUDCLNT_STREAMFLAGS_EVENTCALLBACK = 0x00040000;
    private const int AUDCLNT_STREAMFLAGS_AUTOCONVERTPCM = unchecked((int)0x80000000);
    private const int AUDCLNT_STREAMFLAGS_SRC_DEFAULT_QUALITY = 0x08000000;

    private static readonly Guid IID_IAudioClient = new("1CB9AD4C-DBFA-4c32-B178-C2F568A703B2");
    private static readonly Guid IID_IAudioCaptureClient = new("C8ADBD64-E71E-48a0-A4DE-185C395CD317");

    private readonly uint _targetProcessId;
    private readonly string _processName;
    private Thread? _captureThread;
    private volatile bool _isRunning;
    private readonly List<AudioSessionControl> _mutedSessions = new();

    public WaveFormat WaveFormat { get; } = WaveFormat.CreateIeeeFloatWaveFormat(48000, 2);
    public event EventHandler<WaveInEventArgs>? DataAvailable;
    public event EventHandler<StoppedEventArgs>? RecordingStopped;

    public ProcessAudioLoopbackCapture(uint targetProcessId, string processName)
    {
        _targetProcessId = targetProcessId;
        _processName = processName;
    }

    public static bool IsSupportedOnCurrentOs() => OperatingSystem.IsWindowsVersionAtLeast(10, 0, 20348);

    public void StartRecording()
    {
        if (_isRunning) return;
        _isRunning = true;

        MuteBrowserRawSessions(true);

        _captureThread = new Thread(CaptureThreadProc)
        {
            IsBackground = true,
            Name = $"ProcessLoopback-{_processName}-{_targetProcessId}"
        };
        _captureThread.SetApartmentState(ApartmentState.MTA);
        _captureThread.Start();
    }

    public void StopRecording()
    {
        _isRunning = false;
        try
        {
            if (_captureThread != null && _captureThread.IsAlive && Thread.CurrentThread != _captureThread)
            {
                _captureThread.Join(600);
            }
        }
        catch { }
        finally
        {
            MuteBrowserRawSessions(false);
        }
    }

    private void MuteBrowserRawSessions(bool mute)
    {
        try
        {
            if (!mute)
            {
                foreach (var session in _mutedSessions)
                {
                    try { session.SimpleAudioVolume.Mute = false; } catch { }
                    try { session.Dispose(); } catch { }
                }
                _mutedSessions.Clear();
                return;
            }

            // Find all PIDs sharing the same browser executable name (main + utility/audio service child processes)
            var matchingPids = new HashSet<uint> { _targetProcessId };
            try
            {
                foreach (var p in Process.GetProcessesByName(_processName))
                {
                    try { matchingPids.Add((uint)p.Id); } catch { }
                    finally { p.Dispose(); }
                }
            }
            catch { }

            using var enumerator = new MMDeviceEnumerator();
            foreach (var endpoint in enumerator.EnumerateAudioEndPoints(DataFlow.Render, DeviceState.Active))
            {
                try
                {
                    var sessionManager = endpoint.AudioSessionManager;
                    var sessions = sessionManager.Sessions;
                    for (int i = 0; i < sessions.Count; i++)
                    {
                        var s = sessions[i];
                        uint pid = s.GetProcessID;
                        if (pid != 0 && pid != (uint)Environment.ProcessId && matchingPids.Contains(pid))
                        {
                            if (!s.SimpleAudioVolume.Mute)
                            {
                                s.SimpleAudioVolume.Mute = true;
                                _mutedSessions.Add(s);
                                continue;
                            }
                        }
                        s.Dispose();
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
    }

    private void CaptureThreadProc()
    {
        Exception? threadError = null;
        IAudioClient? audioClient = null;
        IAudioCaptureClient? captureClient = null;
        IntPtr eventHandle = IntPtr.Zero;
        IntPtr blobPtr = IntPtr.Zero;
        IntPtr formatPtr = IntPtr.Zero;

        try
        {
            var activationParams = new AUDIOCLIENT_ACTIVATION_PARAMS
            {
                ActivationType = AUDIOCLIENT_ACTIVATION_TYPE_PROCESS_LOOPBACK,
                ProcessLoopbackParams = new AUDIOCLIENT_PROCESS_LOOPBACK_PARAMS
                {
                    TargetProcessId = _targetProcessId,
                    ProcessLoopbackMode = PROCESS_LOOPBACK_MODE_INCLUDE_TARGET_PROCESS_TREE
                }
            };

            int paramsSize = Marshal.SizeOf<AUDIOCLIENT_ACTIVATION_PARAMS>();
            blobPtr = Marshal.AllocCoTaskMem(paramsSize);
            Marshal.StructureToPtr(activationParams, blobPtr, false);

            var propVariant = new PROPVARIANT
            {
                vt = 65, // VT_BLOB
                blob = new BLOB
                {
                    cbSize = (uint)paramsSize,
                    pBlobData = blobPtr
                }
            };

            var completionHandler = new ActivationCompletionHandler();
            Guid iidAudioClient = IID_IAudioClient;
            int hr = ActivateAudioInterfaceAsync(
                VirtualLoopbackDeviceId,
                ref iidAudioClient,
                ref propVariant,
                completionHandler,
                out _
            );
            Marshal.ThrowExceptionForHR(hr);

            audioClient = completionHandler.WaitForClient(4000);

            // Allocate WAVEFORMATEX for 48kHz 32-bit IEEE Float Stereo
            formatPtr = Marshal.AllocCoTaskMem(18);
            Marshal.WriteInt16(formatPtr, 0, 3);      // wFormatTag = WAVE_FORMAT_IEEE_FLOAT
            Marshal.WriteInt16(formatPtr, 2, 2);      // nChannels = 2
            Marshal.WriteInt32(formatPtr, 4, 48000);  // nSamplesPerSec = 48000
            Marshal.WriteInt32(formatPtr, 8, 384000); // nAvgBytesPerSec = 48000 * 2 * 4
            Marshal.WriteInt16(formatPtr, 12, 8);     // nBlockAlign = 8
            Marshal.WriteInt16(formatPtr, 14, 32);    // wBitsPerSample = 32
            Marshal.WriteInt16(formatPtr, 16, 0);     // cbSize = 0

            int streamFlags = AUDCLNT_STREAMFLAGS_LOOPBACK |
                              AUDCLNT_STREAMFLAGS_EVENTCALLBACK |
                              AUDCLNT_STREAMFLAGS_AUTOCONVERTPCM |
                              AUDCLNT_STREAMFLAGS_SRC_DEFAULT_QUALITY;

            long hnsBufferDuration = 200_000; // 20 ms
            hr = audioClient.Initialize(
                AUDCLNT_SHAREMODE_SHARED,
                streamFlags,
                hnsBufferDuration,
                0,
                formatPtr,
                Guid.Empty
            );
            Marshal.ThrowExceptionForHR(hr);

            eventHandle = CreateEvent(IntPtr.Zero, false, false, null);
            if (eventHandle == IntPtr.Zero)
                Marshal.ThrowExceptionForHR(Marshal.GetHRForLastWin32Error());

            hr = audioClient.SetEventHandle(eventHandle);
            Marshal.ThrowExceptionForHR(hr);

            Guid iidCapture = IID_IAudioCaptureClient;
            hr = audioClient.GetService(ref iidCapture, out object captureObj);
            Marshal.ThrowExceptionForHR(hr);
            captureClient = (IAudioCaptureClient)captureObj;

            hr = audioClient.Start();
            Marshal.ThrowExceptionForHR(hr);

            byte[] managedBuffer = new byte[48000 * 8];

            while (_isRunning)
            {
                WaitForSingleObject(eventHandle, 50);
                if (!_isRunning) break;

                while (_isRunning)
                {
                    int packetHr = captureClient.GetNextPacketSize(out uint numFramesInNextPacket);
                    if (packetHr < 0 || numFramesInNextPacket == 0)
                        break;

                    int getHr = captureClient.GetBuffer(
                        out IntPtr dataPtr,
                        out uint numFramesAvailable,
                        out uint flags,
                        out _,
                        out _
                    );
                    if (getHr < 0)
                        break;

                    int bytesToCopy = (int)(numFramesAvailable * 8);
                    if (bytesToCopy > 0)
                    {
                        if (managedBuffer.Length < bytesToCopy)
                            managedBuffer = new byte[bytesToCopy];

                        if ((flags & 0x2) != 0) // AUDCLNT_BUFFERFLAGS_SILENT
                        {
                            Array.Clear(managedBuffer, 0, bytesToCopy);
                        }
                        else
                        {
                            Marshal.Copy(dataPtr, managedBuffer, 0, bytesToCopy);
                        }

                        DataAvailable?.Invoke(this, new WaveInEventArgs(managedBuffer, bytesToCopy));
                    }

                    captureClient.ReleaseBuffer(numFramesAvailable);
                }
            }

            try { audioClient.Stop(); } catch { }
        }
        catch (Exception ex)
        {
            threadError = ex;
        }
        finally
        {
            if (captureClient != null) Marshal.ReleaseComObject(captureClient);
            if (audioClient != null) Marshal.ReleaseComObject(audioClient);
            if (eventHandle != IntPtr.Zero) CloseHandle(eventHandle);
            if (formatPtr != IntPtr.Zero) Marshal.FreeCoTaskMem(formatPtr);
            if (blobPtr != IntPtr.Zero) Marshal.FreeCoTaskMem(blobPtr);

            _isRunning = false;
            RecordingStopped?.Invoke(this, new StoppedEventArgs(threadError));
        }
    }

    public void Dispose()
    {
        StopRecording();
    }

    #region Win32 & WASAPI COM Interop

    [DllImport("Mmdevapi.dll", ExactSpelling = true, PreserveSig = true)]
    private static extern int ActivateAudioInterfaceAsync(
        [MarshalAs(UnmanagedType.LPWStr)] string deviceInterfacePath,
        ref Guid riid,
        ref PROPVARIANT activationParams,
        IActivateAudioInterfaceCompletionHandler completionHandler,
        out IntPtr activationOperation
    );

    [DllImport("kernel32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
    private static extern IntPtr CreateEvent(IntPtr lpEventAttributes, bool bManualReset, bool bInitialState, string? lpName);

    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern uint WaitForSingleObject(IntPtr hHandle, uint dwMilliseconds);

    [DllImport("kernel32.dll", SetLastError = true)]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static extern bool CloseHandle(IntPtr hObject);

    [StructLayout(LayoutKind.Sequential)]
    private struct AUDIOCLIENT_PROCESS_LOOPBACK_PARAMS
    {
        public uint TargetProcessId;
        public int ProcessLoopbackMode;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct AUDIOCLIENT_ACTIVATION_PARAMS
    {
        public int ActivationType;
        public AUDIOCLIENT_PROCESS_LOOPBACK_PARAMS ProcessLoopbackParams;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct BLOB
    {
        public uint cbSize;
        public IntPtr pBlobData;
    }

    [StructLayout(LayoutKind.Explicit)]
    private struct PROPVARIANT
    {
        [FieldOffset(0)] public ushort vt;
        [FieldOffset(8)] public BLOB blob;
    }

    [ComImport]
    [Guid("41D949AB-9862-444A-80F6-C261334DA5EB")]
    [InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    private interface IActivateAudioInterfaceCompletionHandler
    {
        void ActivateCompleted(IActivateAudioInterfaceAsyncOperation activateOperation);
    }

    [ComImport]
    [Guid("72A22D78-CDE4-431D-B8CC-843A71199B6D")]
    [InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    private interface IActivateAudioInterfaceAsyncOperation
    {
        void GetActivateResult(out int activateResult, [MarshalAs(UnmanagedType.IUnknown)] out object activatedInterface);
    }

    [ComImport]
    [Guid("1CB9AD4C-DBFA-4c32-B178-C2F568A703B2")]
    [InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    private interface IAudioClient
    {
        int Initialize(int shareMode, int streamFlags, long hnsBufferDuration, long hnsPeriodicity, IntPtr pFormat, [MarshalAs(UnmanagedType.LPStruct)] Guid audioSessionGuid);
        int GetBufferSize(out uint pNumBufferFrames);
        int GetStreamLatency(out long phnsLatency);
        int GetCurrentPadding(out uint pNumPaddingFrames);
        int Start();
        int Stop();
        int Reset();
        int SetEventHandle(IntPtr eventHandle);
        int GetService(ref Guid riid, [MarshalAs(UnmanagedType.IUnknown)] out object ppv);
    }

    [ComImport]
    [Guid("C8ADBD64-E71E-48a0-A4DE-185C395CD317")]
    [InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    private interface IAudioCaptureClient
    {
        int GetBuffer(out IntPtr ppData, out uint pNumFramesToRead, out uint pdwFlags, out ulong pu64DevicePosition, out ulong pu64QPCPosition);
        int ReleaseBuffer(uint numFramesRead);
        int GetNextPacketSize(out uint pNumFramesInNextPacket);
    }

    private sealed class ActivationCompletionHandler : IActivateAudioInterfaceCompletionHandler
    {
        private readonly ManualResetEventSlim _completedEvent = new(false);
        private IAudioClient? _client;
        private Exception? _exception;

        public void ActivateCompleted(IActivateAudioInterfaceAsyncOperation activateOperation)
        {
            try
            {
                activateOperation.GetActivateResult(out int hr, out object activatedInterface);
                Marshal.ThrowExceptionForHR(hr);
                _client = (IAudioClient)activatedInterface;
            }
            catch (Exception ex)
            {
                _exception = ex;
            }
            finally
            {
                _completedEvent.Set();
            }
        }

        public IAudioClient WaitForClient(int timeoutMs)
        {
            if (!_completedEvent.Wait(timeoutMs))
                throw new TimeoutException("Timeout menunggu WASAPI Process Loopback dari Windows.");
            if (_exception != null)
                throw _exception;
            return _client ?? throw new InvalidOperationException("IAudioClient null dari Process Loopback.");
        }
    }

    #endregion
}
