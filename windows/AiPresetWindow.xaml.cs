using System.Windows;
using RrProEQ.Windows.Data;
using RrProEQ.Windows.Models;

namespace RrProEQ.Windows;

public partial class AiPresetWindow : Window
{
    public RrProEqPreset? ImportedPreset { get; private set; }

    public AiPresetWindow(RrProEqPreset currentPreset)
    {
        InitializeComponent();
        JsonTextBox.Text = PresetStorage.ExportPresetJson(currentPreset);
    }

    private void OnCopyPromptClick(object sender, RoutedEventArgs e)
    {
        string prompt =
            "Buatkan preset Rr Pro EQ 31-Band ISO Parametric Equalizer dalam format JSON murni tanpa penjelasan tambahan. " +
            "Gunakan struktur JSON berikut dengan tepat 31 band frekuensi ISO (20 Hz sampai 20000 Hz) dan gainDb antara -12.0 sampai +12.0:\n" +
            "{\n" +
            "  \"name\": \"Nama Preset Karakter Suara\",\n" +
            "  \"bands\": [ {\"index\":0,\"frequencyHz\":20,\"gainDb\":0.0,\"qFactor\":1.41,\"filterType\":\"LOW_SHELF\",\"enabled\":true}, ... sampai index 30 ],\n" +
            "  \"compressor\": {\"enabled\":true,\"thresholdDb\":-18.0,\"ratio\":3.0,\"attackMs\":15.0,\"releaseMs\":120.0,\"kneeDb\":6.0,\"makeupGainDb\":2.0,\"autoMakeup\":false},\n" +
            "  \"knobs\": {\"clarity\":35.0,\"virtualizer\":25.0,\"limiterCeilingDb\":-0.3,\"limiterDriveDb\":1.5,\"surround\":20.0},\n" +
            "  \"rotation360\": {\"enabled\":false,\"speedHz\":0.25,\"direction\":\"CLOCKWISE\",\"depthPercent\":75.0,\"surroundWidthPercent\":65.0}\n" +
            "}\n" +
            "Saya ingin karakter suara: [TULIS GENRE / NAMA HEADPHONE / KARAKTER VOKAL ANDA DI SINI].";
        Clipboard.SetText(prompt);
        StatusLabel.Foreground = System.Windows.Media.Brushes.LightGreen;
        StatusLabel.Text = "Prompt Gemini AI disalin! Tempel di Gemini lalu salin balasan JSON-nya ke sini.";
    }

    private void OnCopyCurrentJsonClick(object sender, RoutedEventArgs e)
    {
        Clipboard.SetText(JsonTextBox.Text);
        StatusLabel.Foreground = System.Windows.Media.Brushes.LightGreen;
        StatusLabel.Text = "JSON Preset saat ini berhasil disalin ke clipboard.";
    }

    private void OnPasteClick(object sender, RoutedEventArgs e)
    {
        if (Clipboard.ContainsText())
        {
            JsonTextBox.Text = Clipboard.GetText();
        }
    }

    private void OnApplyJsonClick(object sender, RoutedEventArgs e)
    {
        var parsed = PresetStorage.ImportPresetJson(JsonTextBox.Text);
        if (parsed == null)
        {
            StatusLabel.Foreground = System.Windows.Media.Brushes.OrangeRed;
            StatusLabel.Text = "Format JSON tidak valid. Pastikan memuat objek preset Rr Pro EQ.";
            return;
        }
        ImportedPreset = parsed;
        DialogResult = true;
        Close();
    }
}
