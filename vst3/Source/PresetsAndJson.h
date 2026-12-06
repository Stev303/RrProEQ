#pragma once

#include "DspEngine.h"
#include <juce_core/juce_core.h>
#include <vector>

namespace rr {

struct StudioPreset {
    juce::String name;
    std::array<BandParams, kNumBands> bands;
    bool compEnabled = true;
    float compThreshold = -18.0f;
    float compRatio = 3.0f;
    float compAttack = 15.0f;
    float compRelease = 120.0f;
    float compKnee = 6.0f;
    float compMakeup = 0.0f;
    bool compAutoMakeup = false;

    float clarity = 0.0f;
    float virtualizer = 0.0f;
    float limiterCeiling = -0.3f;
    float limiterDrive = 0.0f;
    float surround = 0.0f;

    bool rotEnabled = false;
    float rotSpeedHz = 0.25f;
    RotationDirection rotDirection = RotationDirection::Clockwise;
    float rotDepth = 75.0f;
    float rotSurroundWidth = 65.0f;
};

inline std::array<BandParams, kNumBands> makeDefaultBands() {
    std::array<BandParams, kNumBands> arr {};
    for (int i = 0; i < kNumBands; ++i) {
        arr[static_cast<size_t>(i)].frequency = kIsoFrequencies[static_cast<size_t>(i)];
        arr[static_cast<size_t>(i)].gainDb = 0.0f;
        arr[static_cast<size_t>(i)].qFactor = 1.41f;
        arr[static_cast<size_t>(i)].type = (i == 0) ? FilterType::LowShelf : ((i == 30) ? FilterType::HighShelf : FilterType::Bell);
        arr[static_cast<size_t>(i)].enabled = true;
    }
    return arr;
}

inline std::vector<StudioPreset> getFactoryPresets() {
    std::vector<StudioPreset> list;

    // 1. Flat Studio (Reference)
    {
        StudioPreset p;
        p.name = "Flat Studio (Reference)";
        p.bands = makeDefaultBands();
        p.compEnabled = false;
        list.push_back(p);
    }

    // 2. Rr Setting global
    {
        StudioPreset p;
        p.name = "Rr Setting global";
        p.bands = makeDefaultBands();
        const float gains[kNumBands] = {
            -2.5f, -1.0f, 1.5f, 2.5f, 3.0f, 2.2f, 1.0f, -0.8f, -1.5f, -1.8f,
            -1.2f, -1.6f, -1.0f, -1.4f, -0.8f, 0.5f, 1.2f, 1.5f, 1.8f, 2.2f,
            2.6f, 2.4f, 1.6f, 0.8f, 1.4f, 1.8f, 2.5f, 3.2f, 3.8f, 4.2f, 3.5f
        };
        const float qs[kNumBands] = {
            0.8f, 1.2f, 1.41f, 1.41f, 1.3f, 1.41f, 1.6f, 1.8f, 1.8f, 1.7f,
            1.6f, 1.9f, 1.8f, 1.8f, 1.6f, 1.5f, 1.5f, 1.41f, 1.41f, 1.41f,
            1.3f, 1.41f, 1.6f, 1.8f, 1.6f, 1.5f, 1.41f, 1.2f, 1.1f, 1.0f, 0.9f
        };
        for (int i = 0; i < kNumBands; ++i) {
            p.bands[static_cast<size_t>(i)].gainDb = gains[i];
            p.bands[static_cast<size_t>(i)].qFactor = qs[i];
        }
        p.bands[0].type = FilterType::LowCut;
        p.bands[1].type = FilterType::LowShelf;
        p.bands[28].type = FilterType::HighShelf;
        p.bands[29].type = FilterType::HighShelf;
        p.bands[30].type = FilterType::HighShelf;

        p.compEnabled = true;
        p.compThreshold = -16.5f;
        p.compRatio = 3.2f;
        p.compAttack = 12.0f;
        p.compRelease = 110.0f;
        p.compKnee = 6.0f;
        p.compMakeup = 2.5f;
        p.clarity = 52.0f;
        p.virtualizer = 35.0f;
        p.limiterCeiling = -0.3f;
        p.limiterDrive = 1.5f;
        p.surround = 28.0f;
        list.push_back(p);
    }

    // 3. Vocal Presence & Air
    {
        StudioPreset p;
        p.name = "Vocal Presence & Air";
        p.bands = makeDefaultBands();
        p.bands[0].gainDb = -4.0f; p.bands[1].gainDb = -3.0f; p.bands[2].gainDb = -2.0f; p.bands[2].type = FilterType::LowCut;
        p.bands[3].gainDb = -1.0f; p.bands[11].gainDb = -2.5f; p.bands[12].gainDb = -2.0f;
        p.bands[21].gainDb = 2.5f; p.bands[22].gainDb = 3.5f; p.bands[23].gainDb = 3.0f;
        p.bands[27].gainDb = 2.5f; p.bands[28].gainDb = 3.5f; p.bands[29].gainDb = 4.0f;
        p.compEnabled = true; p.compThreshold = -20.0f; p.compRatio = 3.2f; p.compAttack = 12.0f; p.compRelease = 110.0f; p.compKnee = 8.0f; p.compMakeup = 2.0f;
        p.clarity = 48.0f; p.virtualizer = 20.0f; p.limiterCeiling = -0.5f; p.limiterDrive = 1.5f; p.surround = 15.0f;
        list.push_back(p);
    }

    // 4. Deep Punchy Bass
    {
        StudioPreset p;
        p.name = "Deep Punchy Bass";
        p.bands = makeDefaultBands();
        p.bands[1].gainDb = 4.5f; p.bands[2].gainDb = 6.0f; p.bands[3].gainDb = 5.5f; p.bands[4].gainDb = 4.0f; p.bands[5].gainDb = 2.5f;
        p.bands[11].gainDb = -2.0f; p.bands[12].gainDb = -2.5f; p.bands[13].gainDb = -1.5f;
        p.bands[22].gainDb = 1.5f; p.bands[25].gainDb = 2.5f; p.bands[28].gainDb = 3.0f;
        p.compEnabled = true; p.compThreshold = -16.0f; p.compRatio = 4.0f; p.compAttack = 22.0f; p.compRelease = 140.0f; p.compKnee = 6.0f; p.compMakeup = 2.5f;
        p.clarity = 30.0f; p.virtualizer = 25.0f; p.limiterCeiling = -0.3f; p.limiterDrive = 2.0f; p.surround = 10.0f;
        list.push_back(p);
    }

    // 5. Acoustic & Pop Warmth
    {
        StudioPreset p;
        p.name = "Acoustic & Pop Warmth";
        p.bands = makeDefaultBands();
        p.bands[3].gainDb = 2.0f; p.bands[4].gainDb = 2.5f; p.bands[6].gainDb = 1.5f;
        p.bands[14].gainDb = -1.5f; p.bands[15].gainDb = -1.5f;
        p.bands[20].gainDb = 1.5f; p.bands[23].gainDb = 2.0f; p.bands[26].gainDb = 2.5f; p.bands[28].gainDb = 3.0f;
        p.compEnabled = true; p.compThreshold = -21.0f; p.compRatio = 2.5f; p.compAttack = 18.0f; p.compRelease = 160.0f; p.compKnee = 10.0f; p.compMakeup = 1.5f;
        p.clarity = 35.0f; p.virtualizer = 35.0f; p.limiterCeiling = -0.5f; p.limiterDrive = 1.0f; p.surround = 25.0f;
        p.rotDirection = RotationDirection::PingPong; p.rotSpeedHz = 0.18f; p.rotDepth = 65.0f; p.rotSurroundWidth = 70.0f;
        list.push_back(p);
    }

    // 6. 360° Live Concert Orbit
    {
        StudioPreset p;
        p.name = "360° Live Concert Orbit";
        p.bands = makeDefaultBands();
        p.bands[2].gainDb = 3.5f; p.bands[3].gainDb = 4.0f; p.bands[4].gainDb = 2.5f;
        p.bands[12].gainDb = -2.0f; p.bands[16].gainDb = -1.5f;
        p.bands[22].gainDb = 2.5f; p.bands[24].gainDb = 3.5f; p.bands[27].gainDb = 4.0f; p.bands[29].gainDb = 3.5f;
        p.compEnabled = true; p.compThreshold = -17.0f; p.compRatio = 3.5f; p.compAttack = 10.0f; p.compRelease = 130.0f; p.compKnee = 6.0f; p.compMakeup = 2.5f;
        p.clarity = 45.0f; p.virtualizer = 65.0f; p.limiterCeiling = -0.4f; p.limiterDrive = 2.5f; p.surround = 55.0f;
        p.rotEnabled = true; p.rotSpeedHz = 0.22f; p.rotDirection = RotationDirection::Clockwise; p.rotDepth = 82.0f; p.rotSurroundWidth = 85.0f;
        list.push_back(p);
    }

    // 7. Gaming Footsteps & Detail
    {
        StudioPreset p;
        p.name = "Gaming Footsteps & Detail";
        p.bands = makeDefaultBands();
        p.bands[0].gainDb = -6.0f; p.bands[1].gainDb = -5.0f; p.bands[2].gainDb = -4.0f; p.bands[2].type = FilterType::LowCut;
        p.bands[3].gainDb = -2.5f; p.bands[19].gainDb = 3.0f; p.bands[20].gainDb = 4.5f; p.bands[21].gainDb = 5.5f;
        p.bands[22].gainDb = 5.0f; p.bands[23].gainDb = 4.0f; p.bands[25].gainDb = 3.0f;
        p.compEnabled = true; p.compThreshold = -26.0f; p.compRatio = 5.0f; p.compAttack = 4.0f; p.compRelease = 80.0f; p.compKnee = 4.0f; p.compMakeup = 4.5f;
        p.clarity = 75.0f; p.virtualizer = 70.0f; p.limiterCeiling = -0.2f; p.limiterDrive = 3.0f; p.surround = 45.0f;
        list.push_back(p);
    }

    return list;
}

inline juce::String exportPresetToJson(const StudioPreset& p) {
    auto* root = new juce::DynamicObject();
    root->setProperty("preset_name", p.name);

    juce::Array<juce::var> bandsArr;
    for (int i = 0; i < kNumBands; ++i) {
        const auto& b = p.bands[static_cast<size_t>(i)];
        auto* bObj = new juce::DynamicObject();
        bObj->setProperty("band", i + 1);
        bObj->setProperty("freq", b.frequency);
        bObj->setProperty("gain", b.gainDb);
        bObj->setProperty("q", b.qFactor);
        juce::String tStr = "BELL";
        if (b.type == FilterType::LowShelf) tStr = "LOW_SHELF";
        else if (b.type == FilterType::HighShelf) tStr = "HIGH_SHELF";
        else if (b.type == FilterType::LowCut) tStr = "LOW_CUT";
        else if (b.type == FilterType::HighCut) tStr = "HIGH_CUT";
        bObj->setProperty("type", tStr);
        bObj->setProperty("enabled", b.enabled);
        bandsArr.add(juce::var(bObj));
    }
    root->setProperty("eq_bands", bandsArr);

    auto* compObj = new juce::DynamicObject();
    compObj->setProperty("enabled", p.compEnabled);
    compObj->setProperty("threshold", p.compThreshold);
    compObj->setProperty("ratio", p.compRatio);
    compObj->setProperty("attack", p.compAttack);
    compObj->setProperty("release", p.compRelease);
    compObj->setProperty("knee", p.compKnee);
    compObj->setProperty("makeup", p.compMakeup);
    compObj->setProperty("auto_makeup", p.compAutoMakeup);
    root->setProperty("compressor", juce::var(compObj));

    auto* knobObj = new juce::DynamicObject();
    knobObj->setProperty("clarity", p.clarity);
    knobObj->setProperty("virtualizer", p.virtualizer);
    knobObj->setProperty("limiter_ceiling", p.limiterCeiling);
    knobObj->setProperty("limiter_drive", p.limiterDrive);
    knobObj->setProperty("surround", p.surround);
    root->setProperty("knobs", juce::var(knobObj));

    auto* rotObj = new juce::DynamicObject();
    rotObj->setProperty("enabled", p.rotEnabled);
    rotObj->setProperty("speed_hz", p.rotSpeedHz);
    juce::String dirStr = "CLOCKWISE";
    if (p.rotDirection == RotationDirection::CounterClockwise) dirStr = "COUNTER_CLOCKWISE";
    else if (p.rotDirection == RotationDirection::PingPong) dirStr = "PING_PONG";
    rotObj->setProperty("direction", dirStr);
    rotObj->setProperty("depth", p.rotDepth);
    rotObj->setProperty("surround_width", p.rotSurroundWidth);
    root->setProperty("rotation_360", juce::var(rotObj));

    return juce::JSON::toString(juce::var(root), false);
}

inline bool importPresetFromJson(const juce::String& rawText, StudioPreset& outPreset) {
    const int firstBrace = rawText.indexOfChar('{');
    const int lastBrace = rawText.lastIndexOfChar('}');
    if (firstBrace < 0 || lastBrace <= firstBrace)
        return false;

    const juce::String jsonSlice = rawText.substring(firstBrace, lastBrace + 1);
    juce::var parsed;
    if (juce::JSON::parse(jsonSlice, parsed).failed() || !parsed.isObject())
        return false;

    outPreset = StudioPreset {};
    outPreset.bands = makeDefaultBands();
    outPreset.name = parsed.getProperty("preset_name", "Gemini AI Preset").toString();

    if (auto* bandsVar = parsed.getProperty("eq_bands", juce::var()).getArray()) {
        for (const auto& item : *bandsVar) {
            if (!item.isObject()) continue;
            int bandNum = static_cast<int>(item.getProperty("band", 0));
            int idx = (bandNum >= 1 && bandNum <= kNumBands) ? (bandNum - 1) : static_cast<int>(item.getProperty("index", -1));
            if (idx < 0 || idx >= kNumBands) continue;

            auto& b = outPreset.bands[static_cast<size_t>(idx)];
            b.frequency = juce::jlimit(20.0f, 20000.0f, static_cast<float>(item.getProperty("freq", b.frequency)));
            b.gainDb = juce::jlimit(-24.0f, 24.0f, static_cast<float>(item.getProperty("gain", b.gainDb)));
            b.qFactor = juce::jlimit(0.1f, 10.0f, static_cast<float>(item.getProperty("q", b.qFactor)));
            b.enabled = static_cast<bool>(item.getProperty("enabled", true));

            const juce::String tStr = item.getProperty("type", "BELL").toString().toUpperCase();
            if (tStr.contains("LOW_SHELF") || tStr == "L-SHF") b.type = FilterType::LowShelf;
            else if (tStr.contains("HIGH_SHELF") || tStr == "H-SHF") b.type = FilterType::HighShelf;
            else if (tStr.contains("LOW_CUT") || tStr == "L-CUT") b.type = FilterType::LowCut;
            else if (tStr.contains("HIGH_CUT") || tStr == "H-CUT") b.type = FilterType::HighCut;
            else b.type = FilterType::Bell;
        }
    }

    const auto compVar = parsed.getProperty("compressor", juce::var());
    if (compVar.isObject()) {
        outPreset.compEnabled = static_cast<bool>(compVar.getProperty("enabled", true));
        outPreset.compThreshold = juce::jlimit(-60.0f, 0.0f, static_cast<float>(compVar.getProperty("threshold", -18.0f)));
        outPreset.compRatio = juce::jlimit(1.0f, 20.0f, static_cast<float>(compVar.getProperty("ratio", 3.0f)));
        outPreset.compAttack = juce::jlimit(0.1f, 200.0f, static_cast<float>(compVar.getProperty("attack", 15.0f)));
        outPreset.compRelease = juce::jlimit(10.0f, 1000.0f, static_cast<float>(compVar.getProperty("release", 120.0f)));
        outPreset.compKnee = juce::jlimit(0.0f, 24.0f, static_cast<float>(compVar.getProperty("knee", 6.0f)));
        outPreset.compMakeup = juce::jlimit(0.0f, 24.0f, static_cast<float>(compVar.getProperty("makeup", 0.0f)));
        outPreset.compAutoMakeup = static_cast<bool>(compVar.getProperty("auto_makeup", false));
    }

    const auto knobVar = parsed.getProperty("knobs", juce::var());
    if (knobVar.isObject()) {
        outPreset.clarity = juce::jlimit(0.0f, 100.0f, static_cast<float>(knobVar.getProperty("clarity", 0.0f)));
        outPreset.virtualizer = juce::jlimit(0.0f, 100.0f, static_cast<float>(knobVar.getProperty("virtualizer", 0.0f)));
        outPreset.limiterCeiling = juce::jlimit(-12.0f, 0.0f, static_cast<float>(knobVar.getProperty("limiter_ceiling", -0.3f)));
        outPreset.limiterDrive = juce::jlimit(0.0f, 12.0f, static_cast<float>(knobVar.getProperty("limiter_drive", 0.0f)));
        outPreset.surround = juce::jlimit(0.0f, 100.0f, static_cast<float>(knobVar.getProperty("surround", 0.0f)));
    }

    const auto rotVar = parsed.getProperty("rotation_360", juce::var());
    if (rotVar.isObject()) {
        outPreset.rotEnabled = static_cast<bool>(rotVar.getProperty("enabled", false));
        outPreset.rotSpeedHz = juce::jlimit(0.05f, 2.0f, static_cast<float>(rotVar.getProperty("speed_hz", 0.25f)));
        const juce::String dStr = rotVar.getProperty("direction", "CLOCKWISE").toString().toUpperCase();
        if (dStr.contains("COUNTER")) outPreset.rotDirection = RotationDirection::CounterClockwise;
        else if (dStr.contains("PING")) outPreset.rotDirection = RotationDirection::PingPong;
        else outPreset.rotDirection = RotationDirection::Clockwise;
        outPreset.rotDepth = juce::jlimit(0.0f, 100.0f, static_cast<float>(rotVar.getProperty("depth", 75.0f)));
        outPreset.rotSurroundWidth = juce::jlimit(0.0f, 100.0f, static_cast<float>(rotVar.getProperty("surround_width", 65.0f)));
    }

    return true;
}

} // namespace rr
