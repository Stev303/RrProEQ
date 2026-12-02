using System.Windows;
using System.Windows.Media;
using RrProEQ.Windows.Data;
using RrProEQ.Windows.Models;

namespace RrProEQ.Windows;

public partial class AiPresetWindow : Window
{
    public RrProEqPreset? ImportedPreset { get; private set; }
    public bool ShouldSaveToPresets { get; private set; }

    public AiPresetWindow(RrProEqPreset currentPreset)
    {
        InitializeComponent();
        JsonTextBox.Text = GeminiPresetParser.ExportPresetToAndroidCompatibleJson(currentPreset);
    }

    private void OnCopyPromptClick(object sender, RoutedEventArgs e)
    {
        string prompt = GeminiPresetParser.BuildGeminiPromptTemplate(DesiredSoundTextBox.Text);
        Clipboard.SetText(prompt);
        StatusLabel.Foreground = new SolidColorBrush(Color.FromRgb(0x2E, 0xE5, 0x9D));
        StatusLabel.Text = "Prompt disalin! Tempel di Gemini AI, lalu salin jawaban JSON-nya ke kotak di bawah.";
    }

    private void OnCopyCurrentJsonClick(object sender, RoutedEventArgs e)
    {
        Clipboard.SetText(JsonTextBox.Text);
        StatusLabel.Foreground = new SolidColorBrush(Color.FromRgb(0x2E, 0xE5, 0x9D));
        StatusLabel.Text = "JSON preset aktif berhasil disalin ke clipboard (kompatibel Android & Windows).";
    }

    private void OnPasteClick(object sender, RoutedEventArgs e)
    {
        if (Clipboard.ContainsText())
        {
            string clip = Clipboard.GetText();
            if (!string.IsNullOrWhiteSpace(clip))
            {
                JsonTextBox.Text = clip;
                StatusLabel.Foreground = new SolidColorBrush(Color.FromRgb(0x2E, 0xE5, 0x9D));
                StatusLabel.Text = "Teks dari clipboard ditempel.";
                return;
            }
        }
        StatusLabel.Foreground = new SolidColorBrush(Color.FromRgb(0xFF, 0x52, 0x52));
        StatusLabel.Text = "Clipboard kosong.";
    }

    private void OnApplyOnlyClick(object sender, RoutedEventArgs e) => TryApply(saveToPresets: false);

    private void OnApplyAndSaveClick(object sender, RoutedEventArgs e) => TryApply(saveToPresets: true);

    private void TryApply(bool saveToPresets)
    {
        var result = GeminiPresetParser.ParseFromGeminiResponse(JsonTextBox.Text);
        if (!result.Success || result.Preset == null)
        {
            StatusLabel.Foreground = new SolidColorBrush(Color.FromRgb(0xFF, 0x52, 0x52));
            StatusLabel.Text = result.ErrorMessage ?? "Format JSON tidak valid.";
            return;
        }

        ImportedPreset = result.Preset;
        ShouldSaveToPresets = saveToPresets;
        DialogResult = true;
        Close();
    }

    private void OnCloseClick(object sender, RoutedEventArgs e)
    {
        DialogResult = false;
        Close();
    }
}
