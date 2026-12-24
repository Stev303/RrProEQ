#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include <juce_dsp/juce_dsp.h>
#include "PluginProcessor.h"
#include "StudioLookAndFeel.h"

class EqCurveComponent : public juce::Component {
public:
    explicit EqCurveComponent(RrProEqAudioProcessor& p);
    void paint(juce::Graphics& g) override;
    void mouseDown(const juce::MouseEvent& e) override;
    void mouseDrag(const juce::MouseEvent& e) override;
    void mouseDoubleClick(const juce::MouseEvent& e) override;

    void updateSpectrum();
    int getSelectedBand() const noexcept { return selectedBand; }
    void setSelectedBand(int idx);
    std::function<void(int)> onBandSelected;

private:
    float freqToX(float freq, float width) const noexcept;
    float xToFreq(float x, float width) const noexcept;
    float gainToY(float gainDb, float height) const noexcept;
    float yToGain(float y, float height) const noexcept;

    RrProEqAudioProcessor& processor;
    int selectedBand = 15;
    int draggingBand = -1;

    juce::dsp::FFT forwardFFT { RrProEqAudioProcessor::kFftOrder };
    juce::dsp::WindowingFunction<float> window { RrProEqAudioProcessor::kFftSize, juce::dsp::WindowingFunction<float>::hann };
    std::array<float, RrProEqAudioProcessor::kFftSize / 2> scopeData {};
};

class VuMeterComponent : public juce::Component {
public:
    void setLevels(float peakLinear, float grDb) {
        level = juce::jlimit(0.0f, 1.0f, peakLinear);
        reductionDb = juce::jlimit(0.0f, 24.0f, grDb);
        repaint();
    }
    void paint(juce::Graphics& g) override;

private:
    float level = 0.0f;
    float reductionDb = 0.0f;
};

// In-Editor Modal Overlay for Saving / Overwriting Presets (safe inside DAW hosts)
class SavePresetOverlay : public juce::Component {
public:
    SavePresetOverlay();
    void open(const juce::String& defaultName, bool canOverwrite);
    void paint(juce::Graphics& g) override;
    void resized() override;

    std::function<void(const juce::String& name, bool overwrite)> onSaveConfirmed;

private:
    juce::Label titleLabel;
    juce::Label hintLabel;
    juce::TextEditor nameEditor;
    juce::TextButton saveNewBtn { "SIMPAN BARU" };
    juce::TextButton overwriteBtn { "TIMPA PRESET" };
    juce::TextButton cancelBtn { "BATAL" };
    bool allowOverwrite = false;
};

// In-Editor Modal Overlay for Gemini AI JSON Bridge (Multi-line + Paste/Copy + Error Feedback)
class JsonBridgeOverlay : public juce::Component {
public:
    JsonBridgeOverlay();
    void open(const juce::String& currentPresetJson);
    void paint(juce::Graphics& g) override;
    void resized() override;

    std::function<juce::String()> onRequestCurrentJson;
    std::function<bool(const juce::String& rawJson, bool saveToDisk, juce::String& statusMsg)> onApplyJson;

private:
    juce::Label titleLabel;
    juce::Label step1Label;
    juce::TextEditor goalEditor;
    juce::TextButton copyPromptBtn { "SALIN PROMPT GEMINI" };

    juce::Label step2Label;
    juce::TextButton pasteClipboardBtn { "PASTE CLIPBOARD" };
    juce::TextButton copyActiveJsonBtn { "EXPORT JSON AKTIF" };
    juce::TextButton clearJsonBtn { "BERSIHKAN" };
    juce::TextEditor jsonEditor;
    juce::Label statusLabel;

    juce::TextButton applyOnlyBtn { "PAKAI SAJA" };
    juce::TextButton applyAndSaveBtn { "LOAD & SIMPAN" };
    juce::TextButton closeBtn { "TUTUP" };
};

class RrProEqAudioProcessorEditor : public juce::AudioProcessorEditor,
                                    private juce::Timer {
public:
    explicit RrProEqAudioProcessorEditor(RrProEqAudioProcessor&);
    ~RrProEqAudioProcessorEditor() override;

    void paint(juce::Graphics&) override;
    void resized() override;

private:
    void timerCallback() override;
    void selectTab(int tabIdx);
    void refreshSelectedBandControls();
    void rebuildPresetComboBox();
    void openSavePresetOverlay();
    void openJsonBridgeOverlay();

    RrProEqAudioProcessor& audioProcessor;
    rr::RrStudioLookAndFeel studioLookAndFeel;
    juce::Image logoImage;
    juce::Image rackMetalTexture;

    int activeTab = 0; // 0 = PRO EQ, 1 = COMP & KNOBS, 2 = 360 AUDIO
    int selectedBand = 15;

    // Top rack controls
    juce::ToggleButton powerButton { "ON" };
    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> powerAttachment;
    juce::ComboBox presetBox;
    juce::TextButton savePresetButton { "SIMPAN" };
    juce::TextButton deletePresetButton { "HAPUS" };
    juce::TextButton jsonBridgeButton { "GEMINI AI JSON" };
    VuMeterComponent vuMeter;

    // Navigation Tabs with Embedded Individual ON/OFF Power Switches
    class ModulePowerPill : public juce::ToggleButton {
    public:
        explicit ModulePowerPill(juce::Colour activeCol) : accent(activeCol) {}
        void paintButton(juce::Graphics& g, bool shouldDrawButtonAsHighlighted, bool shouldDrawButtonAsDown) override;
    private:
        juce::Colour accent;
    };

    class ModuleTabBox : public juce::Component {
    public:
        ModuleTabBox(const juce::String& titleText, juce::Colour accentCol);
        void setSelectedTab(bool selected);
        void paint(juce::Graphics& g) override;
        void resized() override;
        void mouseUp(const juce::MouseEvent& e) override;

        ModulePowerPill powerSwitch;
        std::function<void()> onTabClicked;
    private:
        juce::String title;
        juce::Colour accent;
        bool isSelected = false;
    };

    ModuleTabBox tabEqBox { "PRO EQ", juce::Colour(0xFF00E5FF) };
    ModuleTabBox tabCompBox { "COMP & KNOBS", juce::Colour(0xFFF59E0B) };
    ModuleTabBox tab360Box { "360° AUDIO", juce::Colour(0xFFA855F7) };
    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> eqModAtt;
    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> compKnobsModAtt;
    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> rotTabModAtt;

    // Tab 0: PRO EQ
    EqCurveComponent curveCanvas;
    juce::Label bandHeaderLabel;
    juce::TextButton bandEnableBtn { "ACTIVE" };
    juce::TextButton typeButtons[5];
    juce::Slider bandFreqSlider, bandGainSlider, bandQSlider;
    juce::Label freqTitleLbl, gainTitleLbl, qTitleLbl;
    juce::TextButton resetFlatBtn { "RESET FLAT" };
    juce::Viewport faderViewport;
    juce::Component faderStripContainer;
    std::array<std::unique_ptr<juce::Slider>, rr::kNumBands> bandSliders;
    std::array<std::unique_ptr<juce::AudioProcessorValueTreeState::SliderAttachment>, rr::kNumBands> bandSliderAttachments;
    std::array<std::unique_ptr<juce::Label>, rr::kNumBands> bandFreqLabels;

    // Tab 1: COMP & KNOBS
    juce::ToggleButton compEnableBtn { "COMPRESSOR ON" };
    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> compEnableAtt;
    juce::ToggleButton autoMakeupBtn { "AUTO MAKEUP" };
    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> autoMakeupAtt;

    juce::Slider threshSlider, ratioSlider, attackSlider, releaseSlider, kneeSlider, makeupSlider;
    std::unique_ptr<juce::AudioProcessorValueTreeState::SliderAttachment> threshAtt, ratioAtt, attackAtt, releaseAtt, kneeAtt, makeupAtt;
    juce::Label threshLbl, ratioLbl, attackLbl, releaseLbl, kneeLbl, makeupLbl;

    juce::Slider claritySlider, virtualizerSlider, surroundSlider, driveSlider, ceilingSlider;
    std::unique_ptr<juce::AudioProcessorValueTreeState::SliderAttachment> clarityAtt, virtualizerAtt, surroundAtt, driveAtt, ceilingAtt;
    juce::Label clarityLbl, virtualizerLbl, surroundLbl, driveLbl, ceilingLbl;

    // Tab 2: 360° AUDIO
    juce::ToggleButton rotEnableBtn { "AUTO 360° ROTATION" };
    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> rotEnableAtt;
    juce::ComboBox rotDirBox;
    std::unique_ptr<juce::AudioProcessorValueTreeState::ComboBoxAttachment> rotDirAtt;
    juce::Slider rotSpeedSlider, rotDepthSlider, rotWidthSlider;
    std::unique_ptr<juce::AudioProcessorValueTreeState::SliderAttachment> rotSpeedAtt, rotDepthAtt, rotWidthAtt;
    juce::Label rotSpeedLbl, rotDepthLbl, rotWidthLbl;

    // In-Editor Overlays
    SavePresetOverlay savePresetOverlay;
    JsonBridgeOverlay jsonBridgeOverlay;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR(RrProEqAudioProcessorEditor)
};
