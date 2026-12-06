#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "DspEngine.h"
#include "PresetsAndJson.h"

class RrProEqAudioProcessor : public juce::AudioProcessor,
                              public juce::AudioProcessorValueTreeState::Listener {
public:
    RrProEqAudioProcessor();
    ~RrProEqAudioProcessor() override;

    void prepareToPlay(double sampleRate, int samplesPerBlock) override;
    void releaseResources() override;
    bool isBusesLayoutSupported(const BusesLayout& layouts) const override;
    void processBlock(juce::AudioBuffer<float>&, juce::MidiBuffer&) override;

    juce::AudioProcessorEditor* createEditor() override;
    bool hasEditor() const override { return true; }

    const juce::String getName() const override { return JucePlugin_Name; }
    bool acceptsMidi() const override { return false; }
    bool producesMidi() const override { return false; }
    bool isMidiEffect() const override { return false; }
    double getTailLengthSeconds() const override { return 0.0; }

    int getNumPrograms() override;
    int getCurrentProgram() override;
    void setCurrentProgram(int index) override;
    const juce::String getProgramName(int index) override;
    void changeProgramName(int index, const juce::String& newName) override;

    void getStateInformation(juce::MemoryBlock& destData) override;
    void setStateInformation(const void* data, int sizeInBytes) override;

    void parameterChanged(const juce::String& parameterID, float newValue) override;

    void applyStudioPreset(const rr::StudioPreset& preset);
    rr::StudioPreset captureCurrentPreset(const juce::String& presetName) const;
    void resetAllBandsFlat();

    juce::AudioProcessorValueTreeState apvts;
    rr::RrProDspEngine dspEngine;
    const std::vector<rr::StudioPreset>& getFactoryPresetList() const { return factoryPresets; }

    // Lock-free FFT ring buffer for real-time spectrum analyzer
    static constexpr int kFftOrder = 10;
    static constexpr int kFftSize = 1 << kFftOrder;
    std::array<float, kFftSize> fifo {};
    std::array<float, kFftSize * 2> fftData {};
    std::atomic<bool> nextFftBlockReady { false };
    int fifoIndex = 0;

private:
    static juce::AudioProcessorValueTreeState::ParameterLayout createParameterLayout();
    void syncBandFromApvts(int bandIndex);
    void pushNextSampleIntoFifo(float sample) noexcept;

    std::vector<rr::StudioPreset> factoryPresets;
    int currentProgramIndex = 1; // Default: "Rr Setting global"

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR(RrProEqAudioProcessor)
};
