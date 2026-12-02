using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Shapes;
using System.Windows.Threading;
using Microsoft.Win32;
using RrProEQ.Windows.Audio;
using RrProEQ.Windows.Data;
using RrProEQ.Windows.Models;
using RrProEQ.Windows.Security;

namespace RrProEQ.Windows;

public partial class MainWindow : Window
{
    private readonly WindowsAudioEngine _audioEngine = new();
    private readonly DispatcherTimer _uiTimer;

    private List<EqBandState> _bands = Iso31Bands.CreateDefaultBands();
    private CompressorState _compressor = new();
    private MasterKnobsState _knobs = new();
    private Rotation360State _rotation360 = new();
    private float _transposeSemitones;
    private bool _isPoweredOn = true;
    private int _selectedBandIndex = 17;

    private readonly Slider[] _faderSliders = new Slider[31];
    private readonly TextBlock[] _faderGainLabels = new TextBlock[31];
    private readonly Button[] _faderFreqButtons = new Button[31];

    private List<RrProEqPreset> _allPresets = new();
    private bool _suppressUiEvents;
    private bool _isDraggingBandNode;
    private bool _mandatoryLockShown;

    public MainWindow()
    {
        InitializeComponent();

        Build31GraphicFaders();
        try { LoadInitialState(); } catch { }
        try { PopulateAudioTargets(); } catch { }
        try { StartSelectedAudioTarget(); } catch { }

        _uiTimer = new DispatcherTimer
        {
            Interval = TimeSpan.FromMilliseconds(33)
        };
        _uiTimer.Tick += OnUiTimerTick;
        _uiTimer.Start();
    }

    private void Build31GraphicFaders()
    {
        FaderBankGrid.Children.Clear();
        for (int i = 0; i < 31; i++)
        {
            int bandIdx = i;
            var stack = new Grid { Margin = new Thickness(1, 0, 1, 0) };
            stack.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
            stack.RowDefinitions.Add(new RowDefinition { Height = new GridLength(1, GridUnitType.Star) });
            stack.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });

            var gainLbl = new TextBlock
            {
                Text = "0",
                FontSize = 9,
                Foreground = new SolidColorBrush(Color.FromRgb(0x8E, 0x99, 0xA8)),
                HorizontalAlignment = HorizontalAlignment.Center
            };
            Grid.SetRow(gainLbl, 0);

            var slider = new Slider
            {
                Orientation = Orientation.Vertical,
                Minimum = -24,
                Maximum = 24,
                Value = 0,
                HorizontalAlignment = HorizontalAlignment.Center,
                Margin = new Thickness(0, 3, 0, 3)
            };
            slider.PreviewMouseDown += (_, _) => SelectBand(bandIdx);
            slider.ValueChanged += (_, e) =>
            {
                if (_suppressUiEvents) return;
                _bands[bandIdx].GainDb = (float)Math.Round(e.NewValue, 1);
                _selectedBandIndex = bandIdx;
                SyncBandInspectorFromState();
                UpdateFaderVisuals();
                PushDspParameters();
                DrawEqGraph();
            };
            Grid.SetRow(slider, 1);

            var freqBtn = new Button
            {
                Content = Iso31Bands.FormatFrequency(Iso31Bands.Frequencies[i]),
                FontSize = 8.5,
                Padding = new Thickness(1, 2, 1, 2),
                Background = Brushes.Transparent,
                BorderThickness = new Thickness(0),
                Foreground = new SolidColorBrush(Color.FromRgb(0x8E, 0x99, 0xA8))
            };
            freqBtn.Click += (_, _) => SelectBand(bandIdx);
            Grid.SetRow(freqBtn, 2);

            stack.Children.Add(gainLbl);
            stack.Children.Add(slider);
            stack.Children.Add(freqBtn);

            _faderSliders[i] = slider;
            _faderGainLabels[i] = gainLbl;
            _faderFreqButtons[i] = freqBtn;
            FaderBankGrid.Children.Add(stack);
        }
    }

    private void LoadInitialState()
    {
        RefreshPresetDropdown();

        var last = PresetStorage.LoadLastSession();
        if (last != null)
            ApplyPresetToState(last);
        else
            ApplyPresetToState(FactoryPresets.GetAll()[0]);

        var trialState = TrialLicenseManager.Instance.EvaluateAndHeartbeat();
        UpdateLicenseBadge(trialState);
    }

    private void RefreshPresetDropdown()
    {
        _suppressUiEvents = true;
        _allPresets = new List<RrProEqPreset>();
        _allPresets.AddRange(FactoryPresets.GetAll());
        _allPresets.AddRange(PresetStorage.LoadUserPresets());

        PresetComboBox.Items.Clear();
        foreach (var p in _allPresets)
        {
            string tag = p.Category switch
            {
                PresetCategory.FACTORY => "[Studio]",
                PresetCategory.GEMINI_AI => "[Gemini AI]",
                _ => "[User]"
            };
            PresetComboBox.Items.Add($"{tag} {p.Name}");
        }
        if (PresetComboBox.Items.Count > 0)
            PresetComboBox.SelectedIndex = 0;
        _suppressUiEvents = false;
    }

    private void ApplyPresetToState(RrProEqPreset preset)
    {
        _suppressUiEvents = true;

        _bands = preset.Bands.Select(b => b.Clone()).ToList();
        while (_bands.Count < 31)
        {
            int idx = _bands.Count;
            _bands.Add(new EqBandState { Index = idx, FrequencyHz = Iso31Bands.Frequencies[idx] });
        }
        _compressor = preset.Compressor.Clone();
        _knobs = preset.Knobs.Clone();
        _rotation360 = preset.Rotation360.Clone();
        _transposeSemitones = Math.Clamp(preset.TransposeSemitones, -12f, 12f);

        TransposeSlider.Value = _transposeSemitones;
        UpdateTransposeReadout();

        CompEnabledCheck.IsChecked = _compressor.Enabled;
        CompThreshSlider.Value = _compressor.ThresholdDb;
        CompRatioSlider.Value = _compressor.Ratio;
        CompAttackSlider.Value = _compressor.AttackMs;
        CompReleaseSlider.Value = _compressor.ReleaseMs;
        CompKneeSlider.Value = _compressor.KneeDb;
        CompMakeupSlider.Value = _compressor.MakeupGainDb;
        CompAutoMakeupCheck.IsChecked = _compressor.AutoMakeup;
        UpdateDynamicsLabels();

        ClaritySlider.Value = _knobs.Clarity;
        VirtualizerSlider.Value = _knobs.Virtualizer;
        SurroundSlider.Value = _knobs.Surround;
        CeilingSlider.Value = _knobs.LimiterCeilingDb;
        DriveSlider.Value = _knobs.LimiterDriveDb;
        UpdateMasterLabels();

        Rot360EnabledCheck.IsChecked = _rotation360.Enabled;
        RotSpeedSlider.Value = _rotation360.SpeedHz;
        RotDepthSlider.Value = _rotation360.DepthPercent;
        RotWidthSlider.Value = _rotation360.SurroundWidthPercent;
        for (int i = 0; i < Rot360DirectionCombo.Items.Count; i++)
        {
            if (Rot360DirectionCombo.Items[i] is ComboBoxItem item &&
                item.Tag?.ToString() == _rotation360.Direction.ToString())
            {
                Rot360DirectionCombo.SelectedIndex = i;
                break;
            }
        }
        UpdateRot360Labels();

        _suppressUiEvents = false;

        SyncBandInspectorFromState();
        UpdateFaderVisuals();
        PushDspParameters();
        DrawEqGraph();
    }

    private sealed class AudioTargetItem
    {
        public bool IsAsio { get; init; }
        public AsioDriverInfo? AsioDriver { get; init; }
        public AudioDeviceOption? WasapiOutput { get; init; }
        public string DisplayText { get; init; } = "";
        public override string ToString() => DisplayText;
    }

    private void PopulateAudioTargets()
    {
        _suppressUiEvents = true;
        AudioTargetCombo.Items.Clear();

        var asioDrivers = WindowsAudioEngine.GetAsioDrivers();
        int preferredIndex = -1;

        for (int i = 0; i < asioDrivers.Count; i++)
        {
            var drv = asioDrivers[i];
            var item = new AudioTargetItem
            {
                IsAsio = true,
                AsioDriver = drv,
                DisplayText = $"[ASIO] {drv}"
            };
            AudioTargetCombo.Items.Add(item);
            if (preferredIndex < 0 && drv.IsAsioLinkPro)
                preferredIndex = AudioTargetCombo.Items.Count - 1;
        }

        var outputs = WindowsAudioEngine.GetOutputDevices();
        int firstNonVirtualOut = -1;
        for (int i = 0; i < outputs.Count; i++)
        {
            var outDev = outputs[i];
            var item = new AudioTargetItem
            {
                IsAsio = false,
                WasapiOutput = outDev,
                DisplayText = $"[WASAPI] {outDev.Name}"
            };
            AudioTargetCombo.Items.Add(item);
            if (firstNonVirtualOut < 0 &&
                !outDev.Name.Contains("CABLE", StringComparison.OrdinalIgnoreCase) &&
                !outDev.Name.Contains("Virtual", StringComparison.OrdinalIgnoreCase))
            {
                firstNonVirtualOut = AudioTargetCombo.Items.Count - 1;
            }
        }

        if (AudioTargetCombo.Items.Count > 0)
        {
            AudioTargetCombo.SelectedIndex = preferredIndex >= 0
                ? preferredIndex
                : (firstNonVirtualOut >= 0 ? firstNonVirtualOut : 0);
        }

        _suppressUiEvents = false;
    }

    private int GetSelectedPairStart(ComboBox combo)
    {
        if (combo.SelectedItem is ComboBoxItem item && int.TryParse(item.Tag?.ToString(), out int startIdx))
            return Math.Max(0, startIdx);
        return 0;
    }

    private void StartSelectedAudioTarget()
    {
        if (AudioTargetCombo.SelectedItem is not AudioTargetItem target)
        {
            _audioEngine.StartOutputEngine(null);
            StatusFooterText.Text = _audioEngine.RoutingStatusMessage;
            return;
        }

        if (target.IsAsio && target.AsioDriver != null)
        {
            int inStart = GetSelectedPairStart(AsioInPairCombo);
            int outStart = GetSelectedPairStart(AsioOutPairCombo);
            bool ok = _audioEngine.StartAsioLinkPro(target.AsioDriver, inStart, outStart);
            StatusFooterText.Text = _audioEngine.RoutingStatusMessage;
            if (!ok)
            {
                _audioEngine.StartOutputEngine(null);
                StatusFooterText.Text = $"{_audioEngine.RoutingStatusMessage} (Fallback WASAPI aktif)";
            }
        }
        else
        {
            _audioEngine.StartOutputEngine(target.WasapiOutput);
            StatusFooterText.Text = _audioEngine.RoutingStatusMessage;
        }
    }

    private void OnRefreshAudioTargetsClick(object sender, RoutedEventArgs e)
    {
        PopulateAudioTargets();
        StartSelectedAudioTarget();
    }

    private void OnOpenAsioPanelClick(object sender, RoutedEventArgs e)
    {
        if (_audioEngine.IsAsioActive)
        {
            _audioEngine.OpenAsioControlPanel();
            return;
        }

        if (AudioTargetCombo.SelectedItem is AudioTargetItem target && target.IsAsio && target.AsioDriver != null)
        {
            StartSelectedAudioTarget();
            _audioEngine.OpenAsioControlPanel();
        }
        else
        {
            MessageBox.Show(
                "Pilih driver ASIO Link Pro pada dropdown Driver terlebih dahulu, atau buka panel ASIO Link Pro dari aplikasi ASIO Link Pro.",
                "ASIO Link Pro Control Panel",
                MessageBoxButton.OK,
                MessageBoxImage.Information
            );
        }
    }

    private void OnAsioChannelPairChanged(object sender, SelectionChangedEventArgs e)
    {
        if (!IsLoaded || _suppressUiEvents) return;
        int inStart = GetSelectedPairStart(AsioInPairCombo);
        int outStart = GetSelectedPairStart(AsioOutPairCombo);
        _audioEngine.ConfigureAsioChannelPairs(inStart, outStart);
        if (_audioEngine.IsAsioActive)
        {
            StartSelectedAudioTarget();
        }
    }

    private void PushDspParameters()
    {
        _audioEngine.UpdateParameters(
            _isPoweredOn,
            _bands.Select(b => b.Clone()).ToList(),
            _compressor.Clone(),
            _knobs.Clone(),
            _rotation360.Clone(),
            _transposeSemitones
        );

        PresetStorage.SaveLastSession(new RrProEqPreset
        {
            Name = "Last Session",
            Bands = _bands,
            Compressor = _compressor,
            Knobs = _knobs,
            Rotation360 = _rotation360,
            TransposeSemitones = _transposeSemitones
        });
    }

    private void SelectBand(int index)
    {
        _selectedBandIndex = Math.Clamp(index, 0, 30);
        SyncBandInspectorFromState();
        UpdateFaderVisuals();
        DrawEqGraph();
    }

    private void SyncBandInspectorFromState()
    {
        _suppressUiEvents = true;
        var b = _bands[_selectedBandIndex];
        SelectedBandLabel.Text = $"Band {_selectedBandIndex + 1} • {Iso31Bands.FormatFrequency(b.FrequencyHz)} Hz";
        BandEnabledCheck.IsChecked = b.Enabled;
        SelectedBandGainSlider.Value = b.GainDb;
        SelectedBandGainText.Text = $"{(b.GainDb >= 0 ? "+" : "")}{b.GainDb:0.0} dB";
        SelectedBandQSlider.Value = b.QFactor;
        SelectedBandQText.Text = $"{b.QFactor:0.00}";

        for (int i = 0; i < FilterTypeCombo.Items.Count; i++)
        {
            if (FilterTypeCombo.Items[i] is ComboBoxItem item &&
                item.Tag?.ToString() == b.FilterType.ToString())
            {
                FilterTypeCombo.SelectedIndex = i;
                break;
            }
        }
        _suppressUiEvents = false;
    }

    private void UpdateFaderVisuals()
    {
        _suppressUiEvents = true;
        for (int i = 0; i < 31; i++)
        {
            var b = _bands[i];
            _faderSliders[i].Value = b.GainDb;
            _faderGainLabels[i].Text = Math.Abs(b.GainDb) < 0.05f ? "0" : $"{b.GainDb:+0.#;-0.#}";
            bool isSelected = i == _selectedBandIndex;
            _faderFreqButtons[i].Foreground = isSelected
                ? new SolidColorBrush(Color.FromRgb(0xFF, 0x8C, 0x24))
                : new SolidColorBrush(Color.FromRgb(0x8E, 0x99, 0xA8));
            _faderFreqButtons[i].FontWeight = isSelected ? FontWeights.Bold : FontWeights.Normal;
        }
        _suppressUiEvents = false;
    }

    private void OnUiTimerTick(object? sender, EventArgs e)
    {
        double maxMeterH = 190.0;
        MeterLeftBar.Height = Math.Clamp(_audioEngine.OutputLevelLeft * maxMeterH, 4.0, maxMeterH);
        MeterRightBar.Height = Math.Clamp(_audioEngine.OutputLevelRight * maxMeterH, 4.0, maxMeterH);

        float gr = _audioEngine.CurrentGainReductionDb;
        GrMeterBar.Value = Math.Clamp(gr, 0f, 24f);
        GrMeterText.Text = $"{gr:0.0} dB";

        if (_audioEngine.FileDuration > TimeSpan.Zero)
        {
            var pos = _audioEngine.FilePosition;
            var dur = _audioEngine.FileDuration;
            FileTimeText.Text = $"{pos:mm\\:ss} / {dur:mm\\:ss}";
            FileSeekSlider.Value = Math.Clamp(pos.TotalSeconds / dur.TotalSeconds, 0.0, 1.0);
        }

        DrawEqGraph();
        Draw360Radar();

        var trialState = TrialLicenseManager.Instance.EvaluateAndHeartbeat();
        UpdateLicenseBadge(trialState);
        if (!trialState.HasFullAccess && !_mandatoryLockShown)
        {
            _mandatoryLockShown = true;
            var modal = new ActivationWindow(trialState, isMandatoryLock: true) { Owner = this };
            modal.ShowDialog();
            _mandatoryLockShown = false;
            UpdateLicenseBadge(TrialLicenseManager.Instance.EvaluateAndHeartbeat());
        }
    }

    private void UpdateLicenseBadge(TrialLicenseUiState state)
    {
        LicenseBadgeButton.Content = state.FormatRemainingCompact();
        DeviceIdFooterText.Text = $"ID PC: {state.DeviceId}";
        if (state.IsProUnlocked)
        {
            LicenseBadgeButton.Foreground = new SolidColorBrush(Color.FromRgb(0x2E, 0xE5, 0x9D));
            LicenseBadgeButton.BorderBrush = new SolidColorBrush(Color.FromRgb(0x2E, 0xE5, 0x9D));
        }
        else if (state.IsTrialExpired || state.IsClockTampered)
        {
            LicenseBadgeButton.Foreground = new SolidColorBrush(Color.FromRgb(0xFF, 0x52, 0x52));
            LicenseBadgeButton.BorderBrush = new SolidColorBrush(Color.FromRgb(0xFF, 0x52, 0x52));
        }
        else
        {
            LicenseBadgeButton.Foreground = new SolidColorBrush(Color.FromRgb(0x00, 0xD2, 0xFF));
            LicenseBadgeButton.BorderBrush = new SolidColorBrush(Color.FromRgb(0x00, 0xD2, 0xFF));
        }
    }

    private void DrawEqGraph()
    {
        double w = EqGraphCanvas.ActualWidth;
        double h = EqGraphCanvas.ActualHeight;
        if (w < 40 || h < 40) return;

        EqGraphCanvas.Children.Clear();

        double padLeft = 36, padRight = 14, padTop = 14, padBottom = 22;
        double plotW = w - padLeft - padRight;
        double plotH = h - padTop - padBottom;
        double zeroY = padTop + plotH * 0.5;

        double[] dbLines = { 24, 12, 0, -12, -24 };
        foreach (double db in dbLines)
        {
            double y = zeroY - (db / 24.0) * (plotH * 0.5);
            var line = new Line
            {
                X1 = padLeft,
                X2 = padLeft + plotW,
                Y1 = y,
                Y2 = y,
                Stroke = db == 0
                    ? new SolidColorBrush(Color.FromArgb(140, 0x00, 0xD2, 0xFF))
                    : new SolidColorBrush(Color.FromArgb(45, 0x8E, 0x99, 0xA8)),
                StrokeThickness = db == 0 ? 1.2 : 0.8
            };
            EqGraphCanvas.Children.Add(line);

            var lbl = new TextBlock
            {
                Text = db > 0 ? $"+{db:0}" : $"{db:0}",
                FontSize = 9,
                Foreground = new SolidColorBrush(Color.FromRgb(0x8E, 0x99, 0xA8))
            };
            Canvas.SetLeft(lbl, 4);
            Canvas.SetTop(lbl, y - 6);
            EqGraphCanvas.Children.Add(lbl);
        }

        float[] gridFreqs = { 20, 50, 100, 200, 500, 1000, 2000, 5000, 10000, 20000 };
        foreach (float f in gridFreqs)
        {
            double x = FreqToX(f, padLeft, plotW);
            var vLine = new Line
            {
                X1 = x,
                X2 = x,
                Y1 = padTop,
                Y2 = padTop + plotH,
                Stroke = new SolidColorBrush(Color.FromArgb(40, 0x8E, 0x99, 0xA8)),
                StrokeThickness = 0.8
            };
            EqGraphCanvas.Children.Add(vLine);

            var fLbl = new TextBlock
            {
                Text = Iso31Bands.FormatFrequency(f),
                FontSize = 9,
                Foreground = new SolidColorBrush(Color.FromRgb(0x8E, 0x99, 0xA8))
            };
            Canvas.SetLeft(fLbl, x - 10);
            Canvas.SetTop(fLbl, padTop + plotH + 4);
            EqGraphCanvas.Children.Add(fLbl);
        }

        float[] spectrum = _audioEngine.GetSpectrumMagnitudes();
        double barW = Math.Max(4.0, (plotW / 31.0) * 0.62);
        for (int i = 0; i < 31; i++)
        {
            double cx = FreqToX(Iso31Bands.Frequencies[i], padLeft, plotW);
            double barH = spectrum[i] * plotH * 0.92;
            if (barH > 2)
            {
                var rect = new Rectangle
                {
                    Width = barW,
                    Height = barH,
                    RadiusX = 2,
                    RadiusY = 2,
                    Fill = new SolidColorBrush(Color.FromArgb(65, 0x00, 0xD2, 0xFF))
                };
                Canvas.SetLeft(rect, cx - barW * 0.5);
                Canvas.SetTop(rect, padTop + plotH - barH);
                EqGraphCanvas.Children.Add(rect);
            }
        }

        var curvePoints = new PointCollection();
        int steps = 160;
        for (int s = 0; s <= steps; s++)
        {
            double norm = (double)s / steps;
            double freq = 20.0 * Math.Pow(1000.0, norm);
            double x = padLeft + norm * plotW;
            double respDb = Math.Clamp(_audioEngine.ComputeCombinedEqResponseDb(freq), -24.0, 24.0);
            double y = zeroY - (respDb / 24.0) * (plotH * 0.5);
            curvePoints.Add(new Point(x, y));
        }

        var curveLine = new Polyline
        {
            Points = curvePoints,
            Stroke = _isPoweredOn
                ? new SolidColorBrush(Color.FromRgb(0x00, 0xD2, 0xFF))
                : new SolidColorBrush(Color.FromRgb(0x64, 0x74, 0x8B)),
            StrokeThickness = 2.4
        };
        EqGraphCanvas.Children.Add(curveLine);

        for (int i = 0; i < 31; i++)
        {
            var b = _bands[i];
            double cx = FreqToX(b.FrequencyHz, padLeft, plotW);
            double cy = zeroY - (Math.Clamp(b.GainDb, -24f, 24f) / 24.0) * (plotH * 0.5);
            bool isSelected = i == _selectedBandIndex;
            double radius = isSelected ? 6.5 : (Math.Abs(b.GainDb) > 0.1f ? 4.5 : 3.2);

            var dot = new Ellipse
            {
                Width = radius * 2,
                Height = radius * 2,
                Fill = isSelected
                    ? new SolidColorBrush(Color.FromRgb(0xFF, 0x8C, 0x24))
                    : (b.Enabled ? new SolidColorBrush(Color.FromRgb(0x00, 0xD2, 0xFF)) : Brushes.Gray),
                Stroke = Brushes.White,
                StrokeThickness = isSelected ? 1.5 : 0.6
            };
            Canvas.SetLeft(dot, cx - radius);
            Canvas.SetTop(dot, cy - radius);
            EqGraphCanvas.Children.Add(dot);
        }
    }

    private void Draw360Radar()
    {
        Radar360Canvas.Children.Clear();
        double size = 260.0;
        double cx = size * 0.5;
        double cy = size * 0.5;

        double[] radii = { 112, 82, 52, 24 };
        foreach (double r in radii)
        {
            var ring = new Ellipse
            {
                Width = r * 2,
                Height = r * 2,
                Stroke = new SolidColorBrush(Color.FromArgb(65, 0xA8, 0x55, 0xF7)),
                StrokeThickness = 1
            };
            Canvas.SetLeft(ring, cx - r);
            Canvas.SetTop(ring, cy - r);
            Radar360Canvas.Children.Add(ring);
        }

        Radar360Canvas.Children.Add(new Line { X1 = cx, X2 = cx, Y1 = 16, Y2 = size - 16, Stroke = new SolidColorBrush(Color.FromArgb(50, 0x8E, 0x99, 0xA8)) });
        Radar360Canvas.Children.Add(new Line { X1 = 16, X2 = size - 16, Y1 = cy, Y2 = cy, Stroke = new SolidColorBrush(Color.FromArgb(50, 0x8E, 0x99, 0xA8)) });

        AddRadarLabel("FRONT", cx - 18, 2);
        AddRadarLabel("REAR", cx - 14, size - 16);
        AddRadarLabel("L", 4, cy - 7);
        AddRadarLabel("R", size - 14, cy - 7);

        double angleRad = _audioEngine.CurrentRotationAngleDeg * Math.PI / 180.0;
        double orbitR = 92.0 * (_rotation360.DepthPercent / 100.0);
        double srcX = cx + Math.Sin(angleRad) * orbitR;
        double srcY = cy - Math.Cos(angleRad) * orbitR;

        var beam = new Line
        {
            X1 = cx,
            Y1 = cy,
            X2 = srcX,
            Y2 = srcY,
            Stroke = new SolidColorBrush(Color.FromArgb(140, 0x00, 0xD2, 0xFF)),
            StrokeThickness = 2
        };
        Radar360Canvas.Children.Add(beam);

        var sourceDot = new Ellipse
        {
            Width = 18,
            Height = 18,
            Fill = _rotation360.Enabled
                ? new SolidColorBrush(Color.FromRgb(0x00, 0xD2, 0xFF))
                : new SolidColorBrush(Color.FromRgb(0x64, 0x74, 0x8B)),
            Stroke = Brushes.White,
            StrokeThickness = 2
        };
        Canvas.SetLeft(sourceDot, srcX - 9);
        Canvas.SetTop(sourceDot, srcY - 9);
        Radar360Canvas.Children.Add(sourceDot);

        RotAngleReadout.Text = $"Sudut Posisi Suara: {_audioEngine.CurrentRotationAngleDeg:0}° | Pan: {_audioEngine.CurrentPanBalance:+0.00;-0.00;0.00}";
    }

    private void AddRadarLabel(string text, double x, double y)
    {
        var tb = new TextBlock { Text = text, FontSize = 9.5, FontWeight = FontWeights.Bold, Foreground = new SolidColorBrush(Color.FromRgb(0x8E, 0x99, 0xA8)) };
        Canvas.SetLeft(tb, x);
        Canvas.SetTop(tb, y);
        Radar360Canvas.Children.Add(tb);
    }

    private static double FreqToX(float freqHz, double padLeft, double plotW)
    {
        double norm = Math.Log(Math.Clamp(freqHz, 20f, 20000f) / 20.0) / Math.Log(1000.0);
        return padLeft + norm * plotW;
    }

    private void OnEqCanvasSizeChanged(object sender, SizeChangedEventArgs e) => DrawEqGraph();

    private void OnEqCanvasMouseDown(object sender, MouseButtonEventArgs e)
    {
        var pos = e.GetPosition(EqGraphCanvas);
        double w = EqGraphCanvas.ActualWidth;
        double padLeft = 36, padRight = 14;
        double plotW = w - padLeft - padRight;

        int closestIdx = 0;
        double closestDist = double.MaxValue;
        for (int i = 0; i < 31; i++)
        {
            double bx = FreqToX(Iso31Bands.Frequencies[i], padLeft, plotW);
            double dist = Math.Abs(pos.X - bx);
            if (dist < closestDist)
            {
                closestDist = dist;
                closestIdx = i;
            }
        }
        _selectedBandIndex = closestIdx;
        _isDraggingBandNode = true;
        EqGraphCanvas.CaptureMouse();
        ApplyCanvasDragGain(pos.Y);
    }

    private void OnEqCanvasMouseMove(object sender, MouseEventArgs e)
    {
        if (!_isDraggingBandNode) return;
        ApplyCanvasDragGain(e.GetPosition(EqGraphCanvas).Y);
    }

    private void OnEqCanvasMouseUp(object sender, MouseButtonEventArgs e)
    {
        if (!_isDraggingBandNode) return;
        _isDraggingBandNode = false;
        EqGraphCanvas.ReleaseMouseCapture();
    }

    private void ApplyCanvasDragGain(double mouseY)
    {
        double h = EqGraphCanvas.ActualHeight;
        double padTop = 14, padBottom = 22;
        double plotH = Math.Max(20.0, h - padTop - padBottom);
        double zeroY = padTop + plotH * 0.5;
        double gainDb = ((zeroY - mouseY) / (plotH * 0.5)) * 24.0;
        _bands[_selectedBandIndex].GainDb = (float)Math.Round(Math.Clamp(gainDb, -24.0, 24.0), 1);

        SyncBandInspectorFromState();
        UpdateFaderVisuals();
        PushDspParameters();
        DrawEqGraph();
    }

    private void OnTogglePowerClick(object sender, RoutedEventArgs e)
    {
        _isPoweredOn = !_isPoweredOn;
        PowerToggleButton.Content = _isPoweredOn ? "DSP: ON" : "DSP: BYPASS";
        PowerToggleButton.Background = _isPoweredOn
            ? new SolidColorBrush(Color.FromRgb(0x00, 0xD2, 0xFF))
            : new SolidColorBrush(Color.FromRgb(0xFF, 0x52, 0x52));
        PushDspParameters();
        DrawEqGraph();
    }

    private void OnOpenActivationClick(object sender, RoutedEventArgs e)
    {
        var state = TrialLicenseManager.Instance.EvaluateAndHeartbeat();
        var win = new ActivationWindow(state, isMandatoryLock: !state.HasFullAccess) { Owner = this };
        win.ShowDialog();
        UpdateLicenseBadge(TrialLicenseManager.Instance.EvaluateAndHeartbeat());
    }

    private void OnPresetSelectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (!IsLoaded || _suppressUiEvents) return;
        int idx = PresetComboBox.SelectedIndex;
        if (idx >= 0 && idx < _allPresets.Count)
        {
            ApplyPresetToState(_allPresets[idx]);
        }
    }

    private void OnSavePresetClick(object sender, RoutedEventArgs e)
    {
        string presetName = $"Custom Studio #{PresetStorage.LoadUserPresets().Count + 1} ({DateTime.Now:HH:mm})";
        var userList = PresetStorage.LoadUserPresets();
        userList.Add(new RrProEqPreset
        {
            Id = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds(),
            Name = presetName,
            Category = PresetCategory.USER,
            Bands = _bands.Select(b => b.Clone()).ToList(),
            Compressor = _compressor.Clone(),
            Knobs = _knobs.Clone(),
            Rotation360 = _rotation360.Clone(),
            TransposeSemitones = _transposeSemitones
        });
        PresetStorage.SaveUserPresets(userList);
        RefreshPresetDropdown();
        PresetComboBox.SelectedIndex = PresetComboBox.Items.Count - 1;
        StatusFooterText.Text = $"Preset tersimpan: {presetName}";
    }

    private void OnOpenAiPresetClick(object sender, RoutedEventArgs e)
    {
        var current = new RrProEqPreset
        {
            Name = "Rr Pro EQ Windows Export",
            Bands = _bands,
            Compressor = _compressor,
            Knobs = _knobs,
            Rotation360 = _rotation360,
            TransposeSemitones = _transposeSemitones
        };
        var aiWin = new AiPresetWindow(current) { Owner = this };
        if (aiWin.ShowDialog() == true && aiWin.ImportedPreset != null)
        {
            ApplyPresetToState(aiWin.ImportedPreset);
            if (aiWin.ShouldSaveToPresets)
            {
                var userList = PresetStorage.LoadUserPresets();
                userList.Add(aiWin.ImportedPreset);
                PresetStorage.SaveUserPresets(userList);
                RefreshPresetDropdown();
                PresetComboBox.SelectedIndex = PresetComboBox.Items.Count - 1;
                StatusFooterText.Text = $"Gemini AI Preset disimpan & diterapkan: {aiWin.ImportedPreset.Name}";
            }
            else
            {
                StatusFooterText.Text = $"Gemini AI Preset diterapkan: {aiWin.ImportedPreset.Name}";
            }
        }
    }

    private void OnResetFlatClick(object sender, RoutedEventArgs e)
    {
        ApplyPresetToState(FactoryPresets.GetAll()[0]);
        StatusFooterText.Text = "Semua band EQ & efek di-reset ke Flat Studio.";
    }

    private void OnAudioTargetChanged(object sender, SelectionChangedEventArgs e)
    {
        if (!IsLoaded || _suppressUiEvents) return;
        StartSelectedAudioTarget();
    }

    private void OnOpenAudioFileClick(object sender, RoutedEventArgs e)
    {
        var dlg = new OpenFileDialog
        {
            Title = "Pilih File Lagu / Karaoke",
            Filter = "Audio Files (*.mp3;*.wav;*.flac;*.m4a;*.aac;*.wma)|*.mp3;*.wav;*.flac;*.m4a;*.aac;*.wma|All Files (*.*)|*.*"
        };
        if (dlg.ShowDialog() == true)
        {
            try
            {
                _audioEngine.LoadAudioFile(dlg.FileName);
                LoadedFileNameText.Text = _audioEngine.LoadedFileName;
                StatusFooterText.Text = $"Memutar: {_audioEngine.LoadedFileName}";
            }
            catch (Exception ex)
            {
                MessageBox.Show($"Gagal membuka file audio: {ex.Message}", "Error", MessageBoxButton.OK, MessageBoxImage.Error);
            }
        }
    }

    private void OnPlayPauseFileClick(object sender, RoutedEventArgs e) => _audioEngine.ToggleFilePlayPause();
    private void OnStopFileClick(object sender, RoutedEventArgs e) => _audioEngine.StopFilePlayback();
    private void OnFileSeekMouseUp(object sender, MouseButtonEventArgs e) => _audioEngine.SeekFile(FileSeekSlider.Value);

    private void OnTransposeDownClick(object sender, RoutedEventArgs e) => TransposeSlider.Value = Math.Max(-12, TransposeSlider.Value - 1);
    private void OnTransposeUpClick(object sender, RoutedEventArgs e) => TransposeSlider.Value = Math.Min(12, TransposeSlider.Value + 1);
    private void OnTransposeResetClick(object sender, RoutedEventArgs e) => TransposeSlider.Value = 0;

    private void OnTransposeSliderChanged(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        if (!IsLoaded || _suppressUiEvents || TransposeValueText == null) return;
        _transposeSemitones = (float)Math.Round(e.NewValue, 1);
        UpdateTransposeReadout();
        PushDspParameters();
    }

    private void UpdateTransposeReadout()
    {
        int st = (int)Math.Round(_transposeSemitones);
        TransposeValueText.Text = st == 0
            ? "0 ST (Nada Asli)"
            : (st > 0 ? $"+{st} ST (Naik {st} Semitone)" : $"{st} ST (Turun {Math.Abs(st)} Semitone)");
    }

    private void OnBandParamChanged(object sender, RoutedEventArgs e)
    {
        if (!IsLoaded || _suppressUiEvents || BandEnabledCheck == null) return;
        _bands[_selectedBandIndex].Enabled = BandEnabledCheck.IsChecked == true;
        PushDspParameters();
        DrawEqGraph();
    }

    private void OnFilterTypeChanged(object sender, SelectionChangedEventArgs e)
    {
        if (!IsLoaded || _suppressUiEvents || FilterTypeCombo == null) return;
        if (FilterTypeCombo.SelectedItem is ComboBoxItem item &&
            Enum.TryParse<FilterType>(item.Tag?.ToString(), out var ft))
        {
            _bands[_selectedBandIndex].FilterType = ft;
            PushDspParameters();
            DrawEqGraph();
        }
    }

    private void OnSelectedGainSliderChanged(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        if (!IsLoaded || _suppressUiEvents || SelectedBandGainText == null) return;
        _bands[_selectedBandIndex].GainDb = (float)Math.Round(e.NewValue, 1);
        SelectedBandGainText.Text = $"{(_bands[_selectedBandIndex].GainDb >= 0 ? "+" : "")}{_bands[_selectedBandIndex].GainDb:0.0} dB";
        UpdateFaderVisuals();
        PushDspParameters();
        DrawEqGraph();
    }

    private void OnSelectedQSliderChanged(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        if (!IsLoaded || _suppressUiEvents || SelectedBandQText == null) return;
        _bands[_selectedBandIndex].QFactor = (float)Math.Round(e.NewValue, 2);
        SelectedBandQText.Text = $"{_bands[_selectedBandIndex].QFactor:0.00}";
        PushDspParameters();
        DrawEqGraph();
    }

    private void OnDynamicsChanged(object sender, RoutedEventArgs e)
    {
        if (!IsLoaded || _suppressUiEvents || CompEnabledCheck == null || CompAutoMakeupCheck == null) return;
        _compressor.Enabled = CompEnabledCheck.IsChecked == true;
        _compressor.AutoMakeup = CompAutoMakeupCheck.IsChecked == true;
        PushDspParameters();
    }

    private void OnDynamicsSliderChanged(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        if (!IsLoaded || _suppressUiEvents || CompThreshText == null || CompReleaseText == null) return;
        _compressor.ThresholdDb = (float)Math.Round(CompThreshSlider.Value, 1);
        _compressor.Ratio = (float)Math.Round(CompRatioSlider.Value, 1);
        _compressor.AttackMs = (float)Math.Round(CompAttackSlider.Value, 1);
        _compressor.ReleaseMs = (float)Math.Round(CompReleaseSlider.Value, 0);
        _compressor.KneeDb = (float)Math.Round(CompKneeSlider.Value, 1);
        _compressor.MakeupGainDb = (float)Math.Round(CompMakeupSlider.Value, 1);
        UpdateDynamicsLabels();
        PushDspParameters();
    }

    private void UpdateDynamicsLabels()
    {
        CompThreshText.Text = $"{_compressor.ThresholdDb:0.0} dB";
        CompRatioText.Text = $"{_compressor.Ratio:0.0} : 1";
        CompAttackText.Text = $"{_compressor.AttackMs:0.0} ms";
        CompReleaseText.Text = $"{_compressor.ReleaseMs:0} ms";
        CompKneeText.Text = $"{_compressor.KneeDb:0.0} dB";
        CompMakeupText.Text = $"+{_compressor.MakeupGainDb:0.0} dB";
    }

    private void OnMasterSliderChanged(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        if (!IsLoaded || _suppressUiEvents || ClarityText == null || DriveText == null) return;
        _knobs.Clarity = (float)Math.Round(ClaritySlider.Value, 0);
        _knobs.Virtualizer = (float)Math.Round(VirtualizerSlider.Value, 0);
        _knobs.Surround = (float)Math.Round(SurroundSlider.Value, 0);
        _knobs.LimiterCeilingDb = (float)Math.Round(CeilingSlider.Value, 1);
        _knobs.LimiterDriveDb = (float)Math.Round(DriveSlider.Value, 1);
        UpdateMasterLabels();
        PushDspParameters();
    }

    private void UpdateMasterLabels()
    {
        ClarityText.Text = $"{_knobs.Clarity:0} %";
        VirtualizerText.Text = $"{_knobs.Virtualizer:0} %";
        SurroundText.Text = $"{_knobs.Surround:0} %";
        CeilingText.Text = $"{_knobs.LimiterCeilingDb:0.0} dB";
        DriveText.Text = $"+{_knobs.LimiterDriveDb:0.0} dB";
    }

    private void OnRot360Changed(object sender, RoutedEventArgs e)
    {
        if (!IsLoaded || _suppressUiEvents || Rot360EnabledCheck == null) return;
        _rotation360.Enabled = Rot360EnabledCheck.IsChecked == true;
        PushDspParameters();
    }

    private void OnRot360DirectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (!IsLoaded || _suppressUiEvents || Rot360DirectionCombo == null) return;
        if (Rot360DirectionCombo.SelectedItem is ComboBoxItem item &&
            Enum.TryParse<RotationDirection>(item.Tag?.ToString(), out var dir))
        {
            _rotation360.Direction = dir;
            PushDspParameters();
        }
    }

    private void OnRot360SliderChanged(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        if (!IsLoaded || _suppressUiEvents || RotSpeedText == null || RotWidthText == null) return;
        _rotation360.SpeedHz = (float)Math.Round(RotSpeedSlider.Value, 2);
        _rotation360.DepthPercent = (float)Math.Round(RotDepthSlider.Value, 0);
        _rotation360.SurroundWidthPercent = (float)Math.Round(RotWidthSlider.Value, 0);
        UpdateRot360Labels();
        PushDspParameters();
    }

    private void UpdateRot360Labels()
    {
        RotSpeedText.Text = $"{_rotation360.SpeedHz:0.00} Hz";
        RotDepthText.Text = $"{_rotation360.DepthPercent:0} %";
        RotWidthText.Text = $"{_rotation360.SurroundWidthPercent:0} %";
    }

    protected override void OnClosed(EventArgs e)
    {
        _uiTimer.Stop();
        _audioEngine.Dispose();
        base.OnClosed(e);
    }
}
