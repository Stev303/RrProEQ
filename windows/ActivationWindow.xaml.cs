using System.Diagnostics;
using System.Windows;
using System.Windows.Media;
using RrProEQ.Windows.Security;

namespace RrProEQ.Windows;

public partial class ActivationWindow : Window
{
    private readonly bool _isMandatoryLock;
    public TrialLicenseUiState LatestState { get; private set; }

    public ActivationWindow(TrialLicenseUiState initialState, bool isMandatoryLock)
    {
        InitializeComponent();
        _isMandatoryLock = isMandatoryLock;
        LatestState = initialState;
        RefreshUi(initialState);
    }

    private void RefreshUi(TrialLicenseUiState state)
    {
        LatestState = state;
        DeviceIdText.Text = state.DeviceId;
        UnlockedDeviceIdText.Text = state.DeviceId;
        UnlockedKeyText.Text = state.ActivatedLicenseKey;
        HeaderStatusText.Text = state.FormatRemainingDetailed();

        if (state.IsProUnlocked)
        {
            HeaderTitleText.Text = "RR PRO EQ — PRO LIFETIME";
            HeaderStatusText.Foreground = new SolidColorBrush(Color.FromRgb(0x2E, 0xE5, 0x9D));
            UnlockedPanel.Visibility = Visibility.Visible;
            Step1Panel.Visibility = Visibility.Collapsed;
            Step2Panel.Visibility = Visibility.Collapsed;
            Step3BottomDock.Visibility = Visibility.Collapsed;
            CloseHeaderBtn.Visibility = Visibility.Visible;
        }
        else
        {
            HeaderTitleText.Text = "AKTIVASI FULL ACCESS (QRIS)";
            HeaderStatusText.Foreground = (state.IsTrialExpired || state.IsClockTampered)
                ? new SolidColorBrush(Color.FromRgb(0xFF, 0x52, 0x52))
                : new SolidColorBrush(Color.FromRgb(0x00, 0xD2, 0xFF));
            UnlockedPanel.Visibility = Visibility.Collapsed;
            Step1Panel.Visibility = Visibility.Visible;
            Step2Panel.Visibility = Visibility.Visible;
            Step3BottomDock.Visibility = Visibility.Visible;
            CloseHeaderBtn.Visibility = _isMandatoryLock ? Visibility.Collapsed : Visibility.Visible;
        }
    }

    private void OnCopyDeviceIdClick(object sender, RoutedEventArgs e)
    {
        Clipboard.SetText(LatestState.DeviceId);
        ShowFeedback($"ID Perangkat ({LatestState.DeviceId}) berhasil disalin!", isError: false);
    }

    private void OnSendWhatsAppClick(object sender, RoutedEventArgs e)
    {
        string msg = $"Halo Admin Rr Pro EQ, saya sudah bayar via QRIS ({TrialLicenseManager.LicensePriceLabel}).\n" +
                     $"ID Perangkat Windows saya: {LatestState.DeviceId}\n" +
                     "Mohon kirimkan Kode Aktivasi PRO Lifetime saya.";
        string url = $"https://wa.me/{TrialLicenseManager.DeveloperWhatsAppNumber}?text={Uri.EscapeDataString(msg)}";
        try
        {
            Process.Start(new ProcessStartInfo(url) { UseShellExecute = true });
        }
        catch { }
    }

    private void OnPasteCodeClick(object sender, RoutedEventArgs e)
    {
        if (Clipboard.ContainsText())
        {
            ActivationCodeInput.Text = Clipboard.GetText().Trim().ToUpperInvariant();
        }
    }

    private void OnActivateClick(object sender, RoutedEventArgs e)
    {
        var (success, message, newState) = TrialLicenseManager.Instance.ActivateWithKey(ActivationCodeInput.Text);
        ShowFeedback(message, isError: !success);
        RefreshUi(newState);
    }

    private void ShowFeedback(string text, bool isError)
    {
        FeedbackText.Text = text;
        FeedbackText.Foreground = isError
            ? new SolidColorBrush(Color.FromRgb(0xFF, 0x52, 0x52))
            : new SolidColorBrush(Color.FromRgb(0x2E, 0xE5, 0x9D));
        FeedbackText.Visibility = Visibility.Visible;
    }

    private void OnCloseClick(object sender, RoutedEventArgs e)
    {
        DialogResult = LatestState.HasFullAccess;
        Close();
    }

    protected override void OnClosing(System.ComponentModel.CancelEventArgs e)
    {
        if (_isMandatoryLock && !LatestState.HasFullAccess)
        {
            e.Cancel = true;
            return;
        }
        base.OnClosing(e);
    }
}
