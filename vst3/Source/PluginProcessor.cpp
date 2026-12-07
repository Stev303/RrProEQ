#include "PluginProcessor.h"
#include "PluginEditor.h"

RrProEqAudioProcessor::RrProEqAudioProcessor()
    : AudioProcessor(BusesProperties()
                         .withInput("Input", juce::AudioChannelSet::stereo(), true)
                         .withOutput("Output", juce::AudioChannelSet::stereo(), true)),
      apvts(*this, nullptr, "RrProEqState", createParameterLayout()),
      factoryPresets(rr::getFactoryPresets()),
      userPresets(rr::loadUserPresetsFromFile(getUserPresetsStorageFile())) {

    apvts.addParameterListener("master_power", this);
    for (int i = 0; i < rr::kNumBands; ++i) {
        const auto prefix = "band_" + juce::String(i) + "_";
        apvts.addParameterListener(prefix + "freq", this);
        apvts.addParameterListener(prefix + "gain", this);
        apvts.addParameterListener(prefix + "q", this);
        apvts.addParameterListener(prefix + "type", this);
        apvts.addParameterListener(prefix + "enabled", this);
    }

    // Load "Rr Setting global" or Flat Studio cleanly
    if (factoryPresets.size() > 1)
        applyStudioPreset(factoryPresets[1]);
}

RrProEqAudioProcessor::~RrProEqAudioProcessor() {
    apvts.removeParameterListener("master_power", this);
    for (int i = 0; i < rr::kNumBands; ++i) {
        const auto prefix = "band_" + juce::String(i) + "_";
        apvts.removeParameterListener(prefix + "freq", this);
        apvts.removeParameterListener(prefix + "gain", this);
        apvts.removeParameterListener(prefix + "q", this);
        apvts.removeParameterListener(prefix + "type", this);
        apvts.removeParameterListener(prefix + "enabled", this);
    }
}

juce::File RrProEqAudioProcessor::getUserPresetsStorageFile() {
    return juce::File::getSpecialLocation(juce::File::userApplicationDataDirectory)
        .getChildFile("RrAudioStudio")
        .getChildFile("RrProEQ")
        .getChildFile("user_presets.json");
}

juce::AudioProcessorValueTreeState::ParameterLayout RrProEqAudioProcessor::createParameterLayout() {
    std::vector<std::unique_ptr<juce::RangedAudioParameter>> params;

    params.push_back(std::make_unique<juce::AudioParameterBool>("master_power", "Master Power", true));
    params.push_back(std::make_unique<juce::AudioParameterBool>("eq_module_enabled", "PRO EQ Active", true));
    params.push_back(std::make_unique<juce::AudioParameterBool>("comp_knobs_enabled", "COMP & KNOBS Active", true));

    const juce::StringArray filterTypes { "BELL", "L-SHF", "H-SHF", "L-CUT", "H-CUT" };
    for (int i = 0; i < rr::kNumBands; ++i) {
        const auto prefix = "band_" + juce::String(i) + "_";
        const auto label = "Band " + juce::String(i + 1) + " ";
        const float defFreq = rr::kIsoFrequencies[static_cast<size_t>(i)];
        const int defType = (i == 0) ? 1 : ((i == 30) ? 2 : 0);

        params.push_back(std::make_unique<juce::AudioParameterFloat>(
            prefix + "freq", label + "Freq",
            juce::NormalisableRange<float>(20.0f, 20000.0f, 0.1f, 0.25f), defFreq));
        params.push_back(std::make_unique<juce::AudioParameterFloat>(
            prefix + "gain", label + "Gain",
            juce::NormalisableRange<float>(-24.0f, 24.0f, 0.1f), 0.0f));
        params.push_back(std::make_unique<juce::AudioParameterFloat>(
            prefix + "q", label + "Q",
            juce::NormalisableRange<float>(0.1f, 10.0f, 0.01f, 0.45f), 1.41f));
        params.push_back(std::make_unique<juce::AudioParameterChoice>(
            prefix + "type", label + "Type", filterTypes, defType));
        params.push_back(std::make_unique<juce::AudioParameterBool>(
            prefix + "enabled", label + "Active", true));
    }

    // Dynamics & Master Knobs
    params.push_back(std::make_unique<juce::AudioParameterBool>("comp_enabled", "Compressor Active", true));
    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        "comp_threshold", "Comp Threshold", juce::NormalisableRange<float>(-60.0f, 0.0f, 0.1f), -18.0f));
    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        "comp_ratio", "Comp Ratio", juce::NormalisableRange<float>(1.0f, 20.0f, 0.1f, 0.5f), 3.0f));
    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        "comp_attack", "Comp Attack", juce::NormalisableRange<float>(0.1f, 200.0f, 0.1f, 0.4f), 15.0f));
    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        "comp_release", "Comp Release", juce::NormalisableRange<float>(10.0f, 1000.0f, 1.0f, 0.4f), 120.0f));
    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        "comp_knee", "Comp Knee", juce::NormalisableRange<float>(0.0f, 24.0f, 0.1f), 6.0f));
    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        "comp_makeup", "Comp Makeup", juce::NormalisableRange<float>(0.0f, 24.0f, 0.1f), 0.0f));
    params.push_back(std::make_unique<juce::AudioParameterBool>("comp_auto_makeup", "Comp Auto Makeup", false));

    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        "knob_clarity", "Clarity", juce::NormalisableRange<float>(0.0f, 100.0f, 0.5f), 0.0f));
    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        "knob_virtualizer", "Virtualizer", juce::NormalisableRange<float>(0.0f, 100.0f, 0.5f), 0.0f));
    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        "knob_surround", "Surround", juce::NormalisableRange<float>(0.0f, 100.0f, 0.5f), 0.0f));
    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        "limiter_ceiling", "Limiter Ceiling", juce::NormalisableRange<float>(-12.0f, 0.0f, 0.1f), -0.3f));
    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        "limiter_drive", "Limiter Drive", juce::NormalisableRange<float>(0.0f, 12.0f, 0.1f), 0.0f));

    // 360° Audio Rotation
    const juce::StringArray rotDirs { "CLOCKWISE", "COUNTER-CW", "PING-PONG" };
    params.push_back(std::make_unique<juce::AudioParameterBool>("rot_enabled", "360 Rotation Active", false));
    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        "rot_speed", "360 Speed Hz", juce::NormalisableRange<float>(0.05f, 2.0f, 0.01f, 0.5f), 0.25f));
    params.push_back(std::make_unique<juce::AudioParameterChoice>("rot_direction", "360 Direction", rotDirs, 0));
    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        "rot_depth", "360 Depth", juce::NormalisableRange<float>(0.0f, 100.0f, 1.0f), 75.0f));
    params.push_back(std::make_unique<juce::AudioParameterFloat>(
        "rot_width", "360 Surround Width", juce::NormalisableRange<float>(0.0f, 100.0f, 1.0f), 65.0f));

    return { params.begin(), params.end() };
}

void RrProEqAudioProcessor::syncBandFromApvts(int i) {
    const auto prefix = "band_" + juce::String(i) + "_";
    rr::BandParams bp;
    bp.frequency = apvts.getRawParameterValue(prefix + "freq")->load();
    bp.gainDb = apvts.getRawParameterValue(prefix + "gain")->load();
    bp.qFactor = apvts.getRawParameterValue(prefix + "q")->load();
    bp.type = static_cast<rr::FilterType>(static_cast<int>(apvts.getRawParameterValue(prefix + "type")->load()));
    bp.enabled = apvts.getRawParameterValue(prefix + "enabled")->load() > 0.5f;
    dspEngine.updateBand(i, bp);
}

void RrProEqAudioProcessor::parameterChanged(const juce::String& parameterID, float) {
    if (parameterID.startsWith("band_")) {
        const int secondUnderscore = parameterID.indexOfChar(5, '_');
        if (secondUnderscore > 5) {
            const int bandIdx = parameterID.substring(5, secondUnderscore).getIntValue();
            syncBandFromApvts(bandIdx);
        }
    }
}

void RrProEqAudioProcessor::prepareToPlay(double sampleRate, int samplesPerBlock) {
    dspEngine.prepare(sampleRate, samplesPerBlock);
    for (int i = 0; i < rr::kNumBands; ++i)
        syncBandFromApvts(i);
}

void RrProEqAudioProcessor::releaseResources() {}

bool RrProEqAudioProcessor::isBusesLayoutSupported(const BusesLayout& layouts) const {
    if (layouts.getMainOutputChannelSet() != juce::AudioChannelSet::mono()
        && layouts.getMainOutputChannelSet() != juce::AudioChannelSet::stereo())
        return false;
    return layouts.getMainOutputChannelSet() == layouts.getMainInputChannelSet();
}

void RrProEqAudioProcessor::pushNextSampleIntoFifo(float sample) noexcept {
    if (fifoIndex == kFftSize) {
        if (!nextFftBlockReady.load(std::memory_order_relaxed)) {
            std::fill(fftData.begin(), fftData.end(), 0.0f);
            std::copy(fifo.begin(), fifo.end(), fftData.begin());
            nextFftBlockReady.store(true, std::memory_order_relaxed);
        }
        fifoIndex = 0;
    }
    fifo[static_cast<size_t>(fifoIndex++)] = sample;
}

void RrProEqAudioProcessor::processBlock(juce::AudioBuffer<float>& buffer, juce::MidiBuffer&) {
    juce::ScopedNoDenormals noDenormals;

    rr::RrProDspEngine::MasterControls ctrl;
    ctrl.masterPower = apvts.getRawParameterValue("master_power")->load() > 0.5f;
    ctrl.eqEnabled = apvts.getRawParameterValue("eq_module_enabled")->load() > 0.5f;
    ctrl.compKnobsEnabled = apvts.getRawParameterValue("comp_knobs_enabled")->load() > 0.5f;

    ctrl.compEnabled = apvts.getRawParameterValue("comp_enabled")->load() > 0.5f;
    ctrl.compThresholdDb = apvts.getRawParameterValue("comp_threshold")->load();
    ctrl.compRatio = apvts.getRawParameterValue("comp_ratio")->load();
    ctrl.compAttackMs = apvts.getRawParameterValue("comp_attack")->load();
    ctrl.compReleaseMs = apvts.getRawParameterValue("comp_release")->load();
    ctrl.compKneeDb = apvts.getRawParameterValue("comp_knee")->load();
    ctrl.compMakeupDb = apvts.getRawParameterValue("comp_makeup")->load();
    ctrl.compAutoMakeup = apvts.getRawParameterValue("comp_auto_makeup")->load() > 0.5f;

    ctrl.clarityPct = apvts.getRawParameterValue("knob_clarity")->load();
    ctrl.virtualizerPct = apvts.getRawParameterValue("knob_virtualizer")->load();
    ctrl.surroundPct = apvts.getRawParameterValue("knob_surround")->load();
    ctrl.limiterCeilingDb = apvts.getRawParameterValue("limiter_ceiling")->load();
    ctrl.limiterDriveDb = apvts.getRawParameterValue("limiter_drive")->load();

    ctrl.rotEnabled = apvts.getRawParameterValue("rot_enabled")->load() > 0.5f;
    ctrl.rotSpeedHz = apvts.getRawParameterValue("rot_speed")->load();
    ctrl.rotDirection = static_cast<rr::RotationDirection>(static_cast<int>(apvts.getRawParameterValue("rot_direction")->load()));
    ctrl.rotDepthPct = apvts.getRawParameterValue("rot_depth")->load();
    ctrl.rotSurroundWidthPct = apvts.getRawParameterValue("rot_width")->load();

    dspEngine.processBlock(buffer, ctrl);

    const int nSamples = buffer.getNumSamples();
    const float* ch0 = buffer.getReadPointer(0);
    for (int i = 0; i < nSamples; ++i)
        pushNextSampleIntoFifo(ch0[i]);
}

void RrProEqAudioProcessor::applyStudioPreset(const rr::StudioPreset& p) {
    auto setParamNorm = [this](const juce::String& id, float realVal) {
        if (auto* param = apvts.getParameter(id))
            param->setValueNotifyingHost(param->convertTo0to1(realVal));
    };

    for (int i = 0; i < rr::kNumBands; ++i) {
        const auto prefix = "band_" + juce::String(i) + "_";
        const auto& b = p.bands[static_cast<size_t>(i)];
        setParamNorm(prefix + "freq", b.frequency);
        setParamNorm(prefix + "gain", b.gainDb);
        setParamNorm(prefix + "q", b.qFactor);
        setParamNorm(prefix + "type", static_cast<float>(static_cast<int>(b.type)));
        setParamNorm(prefix + "enabled", b.enabled ? 1.0f : 0.0f);
        dspEngine.updateBand(i, b);
    }

    setParamNorm("eq_module_enabled", p.eqEnabled ? 1.0f : 0.0f);
    setParamNorm("comp_knobs_enabled", p.compKnobsEnabled ? 1.0f : 0.0f);
    setParamNorm("comp_enabled", p.compEnabled ? 1.0f : 0.0f);
    setParamNorm("comp_threshold", p.compThreshold);
    setParamNorm("comp_ratio", p.compRatio);
    setParamNorm("comp_attack", p.compAttack);
    setParamNorm("comp_release", p.compRelease);
    setParamNorm("comp_knee", p.compKnee);
    setParamNorm("comp_makeup", p.compMakeup);
    setParamNorm("comp_auto_makeup", p.compAutoMakeup ? 1.0f : 0.0f);

    setParamNorm("knob_clarity", p.clarity);
    setParamNorm("knob_virtualizer", p.virtualizer);
    setParamNorm("knob_surround", p.surround);
    setParamNorm("limiter_ceiling", p.limiterCeiling);
    setParamNorm("limiter_drive", p.limiterDrive);

    setParamNorm("rot_enabled", p.rotEnabled ? 1.0f : 0.0f);
    setParamNorm("rot_speed", p.rotSpeedHz);
    setParamNorm("rot_direction", static_cast<float>(static_cast<int>(p.rotDirection)));
    setParamNorm("rot_depth", p.rotDepth);
    setParamNorm("rot_width", p.rotSurroundWidth);
}

rr::StudioPreset RrProEqAudioProcessor::captureCurrentPreset(const juce::String& presetName) const {
    rr::StudioPreset p;
    p.name = presetName;
    p.isFactory = false;
    for (int i = 0; i < rr::kNumBands; ++i) {
        const auto prefix = "band_" + juce::String(i) + "_";
        auto& b = p.bands[static_cast<size_t>(i)];
        b.frequency = apvts.getRawParameterValue(prefix + "freq")->load();
        b.gainDb = apvts.getRawParameterValue(prefix + "gain")->load();
        b.qFactor = apvts.getRawParameterValue(prefix + "q")->load();
        b.type = static_cast<rr::FilterType>(static_cast<int>(apvts.getRawParameterValue(prefix + "type")->load()));
        b.enabled = apvts.getRawParameterValue(prefix + "enabled")->load() > 0.5f;
    }
    p.eqEnabled = apvts.getRawParameterValue("eq_module_enabled")->load() > 0.5f;
    p.compKnobsEnabled = apvts.getRawParameterValue("comp_knobs_enabled")->load() > 0.5f;
    p.compEnabled = apvts.getRawParameterValue("comp_enabled")->load() > 0.5f;
    p.compThreshold = apvts.getRawParameterValue("comp_threshold")->load();
    p.compRatio = apvts.getRawParameterValue("comp_ratio")->load();
    p.compAttack = apvts.getRawParameterValue("comp_attack")->load();
    p.compRelease = apvts.getRawParameterValue("comp_release")->load();
    p.compKnee = apvts.getRawParameterValue("comp_knee")->load();
    p.compMakeup = apvts.getRawParameterValue("comp_makeup")->load();
    p.compAutoMakeup = apvts.getRawParameterValue("comp_auto_makeup")->load() > 0.5f;

    p.clarity = apvts.getRawParameterValue("knob_clarity")->load();
    p.virtualizer = apvts.getRawParameterValue("knob_virtualizer")->load();
    p.surround = apvts.getRawParameterValue("knob_surround")->load();
    p.limiterCeiling = apvts.getRawParameterValue("limiter_ceiling")->load();
    p.limiterDrive = apvts.getRawParameterValue("limiter_drive")->load();

    p.rotEnabled = apvts.getRawParameterValue("rot_enabled")->load() > 0.5f;
    p.rotSpeedHz = apvts.getRawParameterValue("rot_speed")->load();
    p.rotDirection = static_cast<rr::RotationDirection>(static_cast<int>(apvts.getRawParameterValue("rot_direction")->load()));
    p.rotDepth = apvts.getRawParameterValue("rot_depth")->load();
    p.rotSurroundWidth = apvts.getRawParameterValue("rot_width")->load();
    return p;
}

void RrProEqAudioProcessor::resetAllBandsFlat() {
    for (int i = 0; i < rr::kNumBands; ++i) {
        const auto prefix = "band_" + juce::String(i) + "_";
        if (auto* fParam = apvts.getParameter(prefix + "freq"))
            fParam->setValueNotifyingHost(fParam->convertTo0to1(rr::kIsoFrequencies[static_cast<size_t>(i)]));
        if (auto* gParam = apvts.getParameter(prefix + "gain"))
            gParam->setValueNotifyingHost(gParam->convertTo0to1(0.0f));
        if (auto* qParam = apvts.getParameter(prefix + "q"))
            qParam->setValueNotifyingHost(qParam->convertTo0to1(1.41f));
        if (auto* eParam = apvts.getParameter(prefix + "enabled"))
            eParam->setValueNotifyingHost(1.0f);
        syncBandFromApvts(i);
    }
}

rr::StudioPreset RrProEqAudioProcessor::getPresetAt(int combinedIndex) const {
    const int nFactory = static_cast<int>(factoryPresets.size());
    if (combinedIndex >= 0 && combinedIndex < nFactory)
        return factoryPresets[static_cast<size_t>(combinedIndex)];
    const int userIdx = combinedIndex - nFactory;
    if (userIdx >= 0 && userIdx < static_cast<int>(userPresets.size()))
        return userPresets[static_cast<size_t>(userIdx)];
    return factoryPresets[0];
}

bool RrProEqAudioProcessor::isUserPresetSelected() const noexcept {
    const int nFactory = static_cast<int>(factoryPresets.size());
    return currentProgramIndex >= nFactory && currentProgramIndex < getTotalPresetCount();
}

juce::String RrProEqAudioProcessor::getActivePresetName() const {
    if (currentProgramIndex >= 0 && currentProgramIndex < getTotalPresetCount())
        return getPresetAt(currentProgramIndex).name;
    return "Rr Pro EQ Preset";
}

int RrProEqAudioProcessor::saveUserPreset(const juce::String& presetName, bool overwriteIfUserSelected) {
    const juce::String cleanName = presetName.trim().isNotEmpty()
        ? presetName.trim()
        : juce::String("User Preset " + juce::String(static_cast<int>(userPresets.size()) + 1));

    rr::StudioPreset snapshot = captureCurrentPreset(cleanName);
    snapshot.isFactory = false;

    const int nFactory = static_cast<int>(factoryPresets.size());
    if (overwriteIfUserSelected && isUserPresetSelected()) {
        const size_t uIdx = static_cast<size_t>(currentProgramIndex - nFactory);
        userPresets[uIdx] = snapshot;
        rr::saveUserPresetsToFile(getUserPresetsStorageFile(), userPresets);
        return currentProgramIndex;
    }

    userPresets.push_back(snapshot);
    rr::saveUserPresetsToFile(getUserPresetsStorageFile(), userPresets);
    currentProgramIndex = nFactory + static_cast<int>(userPresets.size()) - 1;
    return currentProgramIndex;
}

int RrProEqAudioProcessor::addAndSelectImportedPreset(const rr::StudioPreset& imported) {
    rr::StudioPreset copy = imported;
    copy.isFactory = false;
    if (copy.name.trim().isEmpty())
        copy.name = "Gemini AI Studio Preset";

    applyStudioPreset(copy);
    userPresets.push_back(copy);
    rr::saveUserPresetsToFile(getUserPresetsStorageFile(), userPresets);

    const int nFactory = static_cast<int>(factoryPresets.size());
    currentProgramIndex = nFactory + static_cast<int>(userPresets.size()) - 1;
    return currentProgramIndex;
}

bool RrProEqAudioProcessor::deleteCurrentUserPreset() {
    if (!isUserPresetSelected())
        return false;

    const int nFactory = static_cast<int>(factoryPresets.size());
    const int uIdx = currentProgramIndex - nFactory;
    userPresets.erase(userPresets.begin() + uIdx);
    rr::saveUserPresetsToFile(getUserPresetsStorageFile(), userPresets);

    const int nextCombined = juce::jmin(currentProgramIndex, getTotalPresetCount() - 1);
    setCurrentProgram(juce::jmax(0, nextCombined));
    return true;
}

int RrProEqAudioProcessor::getNumPrograms() {
    return getTotalPresetCount();
}

int RrProEqAudioProcessor::getCurrentProgram() {
    return currentProgramIndex;
}

void RrProEqAudioProcessor::setCurrentProgram(int index) {
    if (index >= 0 && index < getTotalPresetCount()) {
        currentProgramIndex = index;
        applyStudioPreset(getPresetAt(index));
    }
}

const juce::String RrProEqAudioProcessor::getProgramName(int index) {
    if (index >= 0 && index < getTotalPresetCount())
        return getPresetAt(index).name;
    return {};
}

void RrProEqAudioProcessor::changeProgramName(int index, const juce::String& newName) {
    const int nFactory = static_cast<int>(factoryPresets.size());
    const int uIdx = index - nFactory;
    if (uIdx >= 0 && uIdx < static_cast<int>(userPresets.size()) && newName.trim().isNotEmpty()) {
        userPresets[static_cast<size_t>(uIdx)].name = newName.trim();
        rr::saveUserPresetsToFile(getUserPresetsStorageFile(), userPresets);
    }
}

void RrProEqAudioProcessor::getStateInformation(juce::MemoryBlock& destData) {
    auto state = apvts.copyState();
    std::unique_ptr<juce::XmlElement> xml(state.createXml());
    copyXmlToBinary(*xml, destData);
}

void RrProEqAudioProcessor::setStateInformation(const void* data, int sizeInBytes) {
    std::unique_ptr<juce::XmlElement> xmlState(getXmlFromBinary(data, sizeInBytes));
    if (xmlState != nullptr && xmlState->hasTagName(apvts.state.getType())) {
        apvts.replaceState(juce::ValueTree::fromXml(*xmlState));
        for (int i = 0; i < rr::kNumBands; ++i)
            syncBandFromApvts(i);
    }
}

juce::AudioProcessorEditor* RrProEqAudioProcessor::createEditor() {
    return new RrProEqAudioProcessorEditor(*this);
}

juce::AudioProcessor* JUCE_CALLTYPE createPluginFilter() {
    return new RrProEqAudioProcessor();
}
