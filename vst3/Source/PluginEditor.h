#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include <juce_dsp/juce_dsp.h>
#include "PluginProcessor.h"
#include "StudioLookAndFeel.h"
#include <functional>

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
    void openJsonBridgeDialog();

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
    juce::TextButton jsonBridgeButton { "GEMINI AI JSON" };
    VuMeterComponent vuMeter;

    // Navigation Tabs
    juce::TextButton tabEqBtn { "PRO EQ" };
    juce::TextButton tabCompBtn { "COMP & KNOBS" };
    juce::TextButton tab360Btn { "360° AUDIO" };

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

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR(RrProEqAudioProcessorEditor)
};
