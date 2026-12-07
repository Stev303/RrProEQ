#pragma once

#include "DspEngine.h"
#include <juce_core/juce_core.h>
#include <cmath>
#include <vector>

namespace rr {

struct StudioPreset {
    juce::String name;
    bool isFactory = true;
    bool eqEnabled = true;
    bool compKnobsEnabled = true;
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
        p.isFactory = true;
        p.bands = makeDefaultBands();
        p.compEnabled = false;
        list.push_back(p);
    }

    // 2. Rr Setting global
    {
        StudioPreset p;
        p.name = "Rr Setting global";
        p.isFactory = true;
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
        p.isFactory = true;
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
        p.isFactory = true;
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
        p.isFactory = true;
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
        p.isFactory = true;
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
        p.isFactory = true;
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

inline juce::String buildGeminiPromptTemplate(const juce::String& userGoal) {
    const juce::String goalText = userGoal.trim().isNotEmpty()
        ? userGoal.trim()
        : juce::String("musik pop/akustik dengan vokal jernih, bass dalam namun bulat, dan panggung 360 derajat luas");

    return "Buatkan preset audio profesional untuk \"Rr Pro EQ\" (31-Band Pro EQ + Studio Compressor + 4 Master Knobs + Auto 360° 3D Audio Rotation) dengan karakter suara: \"" + goalText + "\".\n\n"
           "WAJIB keluarkan HANYA JSON valid tanpa penjelasan tambahan dengan struktur persis seperti berikut:\n"
           "{\n"
           "  \"preset_name\": \"Nama Preset Singkat\",\n"
           "  \"eq_bands\": [\n"
           "    {\"band\": 1, \"freq\": 20, \"gain\": 0.0, \"q\": 1.41, \"type\": \"LOW_SHELF\", \"enabled\": true}\n"
           "  ],\n"
           "  \"compressor\": {\n"
           "    \"enabled\": true,\n"
           "    \"threshold\": -18.0,\n"
           "    \"ratio\": 3.0,\n"
           "    \"attack\": 15.0,\n"
           "    \"release\": 120.0,\n"
           "    \"knee\": 6.0,\n"
           "    \"makeup\": 2.0,\n"
           "    \"auto_makeup\": false\n"
           "  },\n"
           "  \"knobs\": {\n"
           "    \"clarity\": 40,\n"
           "    \"virtualizer\": 30,\n"
           "    \"limiter_ceiling\": -0.3,\n"
           "    \"limiter_drive\": 1.0,\n"
           "    \"surround\": 20\n"
           "  },\n"
           "  \"rotation_360\": {\n"
           "    \"enabled\": false,\n"
           "    \"speed_hz\": 0.25,\n"
           "    \"direction\": \"CLOCKWISE\",\n"
           "    \"depth\": 75,\n"
           "    \"surround_width\": 65\n"
           "  }\n"
           "}\n\n"
           "Aturan parameter:\n"
           "- \"eq_bands\" berisi hingga 31 objek (band 1..31 untuk frekuensi ISO: 20, 25, 31.5, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400, 500, 630, 800, 1000, 1250, 1600, 2000, 2500, 3150, 4000, 5000, 6300, 8000, 10000, 12500, 16000, 20000).\n"
           "- \"gain\": -24.0 sampai 24.0 (angka murni tanpa teks dB)\n"
           "- \"q\": 0.1 sampai 10.0\n"
           "- \"type\": salah satu dari \"BELL\", \"LOW_SHELF\", \"HIGH_SHELF\", \"LOW_CUT\", \"HIGH_CUT\"";
}

inline juce::var presetToDynamicVar(const StudioPreset& p) {
    auto* root = new juce::DynamicObject();
    root->setProperty("preset_name", p.name);
    root->setProperty("eq_enabled", p.eqEnabled);
    root->setProperty("comp_knobs_enabled", p.compKnobsEnabled);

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

    return juce::var(root);
}

inline juce::String exportPresetToJson(const StudioPreset& p) {
    return juce::JSON::toString(presetToDynamicVar(p), false);
}

namespace detail {

inline float parseFloatTolerant(const juce::var& v, float fallback) {
    if (v.isVoid() || v.isUndefined())
        return fallback;
    if (v.isDouble() || v.isInt() || v.isInt64())
        return static_cast<float>(v);
    if (v.isString()) {
        juce::String s = v.toString().trim();
        juce::String numChars;
        bool seenDigit = false;
        bool seenDot = false;
        for (int i = 0; i < s.length(); ++i) {
            const juce::juce_wchar c = s[i];
            if ((c == '+' || c == '-') && !seenDigit && numChars.isEmpty()) {
                numChars += c;
            } else if (c >= '0' && c <= '9') {
                numChars += c;
                seenDigit = true;
            } else if (c == '.' && !seenDot) {
                numChars += c;
                seenDot = true;
            } else if (seenDigit) {
                break;
            }
        }
        if (seenDigit)
            return numChars.getFloatValue();
    }
    return fallback;
}

inline int parseIntTolerant(const juce::var& v, int fallback) {
    if (v.isVoid() || v.isUndefined())
        return fallback;
    if (v.isInt() || v.isInt64() || v.isDouble())
        return static_cast<int>(std::round(static_cast<double>(v)));
    if (v.isString()) {
        const float f = parseFloatTolerant(v, static_cast<float>(fallback));
        return static_cast<int>(std::round(f));
    }
    return fallback;
}

inline bool parseBoolTolerant(const juce::var& v, bool fallback) {
    if (v.isVoid() || v.isUndefined())
        return fallback;
    if (v.isBool())
        return static_cast<bool>(v);
    if (v.isInt() || v.isInt64() || v.isDouble())
        return static_cast<double>(v) != 0.0;
    if (v.isString()) {
        const auto s = v.toString().trim().toLowerCase();
        if (s == "true" || s == "1" || s == "yes" || s == "on") return true;
        if (s == "false" || s == "0" || s == "no" || s == "off") return false;
    }
    return fallback;
}

inline juce::var getPropAny(const juce::var& obj, const char* key1, const char* key2 = nullptr, const char* key3 = nullptr) {
    if (!obj.isObject()) return {};
    if (obj.hasProperty(key1)) return obj.getProperty(key1, juce::var());
    if (key2 != nullptr && obj.hasProperty(key2)) return obj.getProperty(key2, juce::var());
    if (key3 != nullptr && obj.hasProperty(key3)) return obj.getProperty(key3, juce::var());
    return {};
}

inline int findNearestBandIndex(float freq) {
    int bestIdx = 0;
    float bestDiff = 1e9f;
    for (int i = 0; i < kNumBands; ++i) {
        const float diff = std::abs(kIsoFrequencies[static_cast<size_t>(i)] - freq);
        if (diff < bestDiff) {
            bestDiff = diff;
            bestIdx = i;
        }
    }
    return bestIdx;
}

inline juce::String stripTrailingCommas(const juce::String& src) {
    juce::String out;
    out.preallocateBytes(static_cast<size_t>(src.getNumBytesAsUTF8()) + 8);
    bool inQuotes = false;
    bool escaped = false;
    const int len = src.length();
    for (int i = 0; i < len; ++i) {
        const juce::juce_wchar c = src[i];
        if (escaped) {
            out += c;
            escaped = false;
            continue;
        }
        if (c == '\\' && inQuotes) {
            out += c;
            escaped = true;
            continue;
        }
        if (c == '"') {
            inQuotes = !inQuotes;
            out += c;
            continue;
        }
        if (!inQuotes && c == ',') {
            int j = i + 1;
            while (j < len && (src[j] == ' ' || src[j] == '\t' || src[j] == '\r' || src[j] == '\n'))
                ++j;
            if (j < len && (src[j] == '}' || src[j] == ']'))
                continue; // skip trailing comma
        }
        out += c;
    }
    return out;
}

} // namespace detail

inline bool parsePresetFromVar(const juce::var& parsed, StudioPreset& outPreset, juce::String& errorOut) {
    if (!parsed.isObject()) {
        errorOut = "Root JSON harus berupa objek { ... }.";
        return false;
    }

    outPreset = StudioPreset {};
    outPreset.isFactory = false;
    outPreset.bands = makeDefaultBands();

    const auto nameVar = detail::getPropAny(parsed, "preset_name", "name");
    const juce::String rawName = (!nameVar.isVoid() && !nameVar.isUndefined()) ? nameVar.toString().trim() : juce::String();
    outPreset.name = rawName.isNotEmpty() ? rawName : juce::String("Gemini AI Studio Preset");
    outPreset.eqEnabled = detail::parseBoolTolerant(detail::getPropAny(parsed, "eq_enabled", "eqEnabled"), true);
    outPreset.compKnobsEnabled = detail::parseBoolTolerant(detail::getPropAny(parsed, "comp_knobs_enabled", "compKnobsEnabled"), true);

    const auto bandsProp = detail::getPropAny(parsed, "eq_bands", "bands");
    if (auto* bandsVar = bandsProp.getArray()) {
        for (const auto& item : *bandsVar) {
            if (!item.isObject()) continue;
            const int bandNum = detail::parseIntTolerant(detail::getPropAny(item, "band"), 0);
            const int rawIdx = detail::parseIntTolerant(detail::getPropAny(item, "index"), -1);
            const float rawFreq = detail::parseFloatTolerant(detail::getPropAny(item, "freq", "frequency"), -1.0f);

            int idx = -1;
            if (bandNum >= 1 && bandNum <= kNumBands)
                idx = bandNum - 1;
            else if (rawIdx >= 0 && rawIdx < kNumBands)
                idx = rawIdx;
            else if (rawFreq >= 10.0f)
                idx = detail::findNearestBandIndex(rawFreq);

            if (idx < 0 || idx >= kNumBands) continue;

            auto& b = outPreset.bands[static_cast<size_t>(idx)];
            if (rawFreq >= 10.0f)
                b.frequency = juce::jlimit(20.0f, 20000.0f, rawFreq);
            b.gainDb = juce::jlimit(-24.0f, 24.0f, detail::parseFloatTolerant(detail::getPropAny(item, "gain", "gainDb"), b.gainDb));
            b.qFactor = juce::jlimit(0.1f, 10.0f, detail::parseFloatTolerant(detail::getPropAny(item, "q", "qFactor"), b.qFactor));
            b.enabled = detail::parseBoolTolerant(detail::getPropAny(item, "enabled"), true);

            const auto typeVar = detail::getPropAny(item, "type", "filterType");
            if (!typeVar.isVoid() && !typeVar.isUndefined()) {
                const juce::String tStr = typeVar.toString().trim().toUpperCase().replace("-", "_").replace(" ", "_");
                if (tStr.contains("LOW_SHELF") || tStr == "L_SHF") b.type = FilterType::LowShelf;
                else if (tStr.contains("HIGH_SHELF") || tStr == "H_SHF") b.type = FilterType::HighShelf;
                else if (tStr.contains("LOW_CUT") || tStr == "L_CUT" || tStr == "HPF") b.type = FilterType::LowCut;
                else if (tStr.contains("HIGH_CUT") || tStr == "H_CUT" || tStr == "LPF") b.type = FilterType::HighCut;
                else b.type = FilterType::Bell;
            }
        }
    }

    const auto compVar = detail::getPropAny(parsed, "compressor");
    if (compVar.isObject()) {
        outPreset.compEnabled = detail::parseBoolTolerant(detail::getPropAny(compVar, "enabled"), true);
        outPreset.compThreshold = juce::jlimit(-60.0f, 0.0f, detail::parseFloatTolerant(detail::getPropAny(compVar, "threshold", "thresholdDb"), -18.0f));
        outPreset.compRatio = juce::jlimit(1.0f, 20.0f, detail::parseFloatTolerant(detail::getPropAny(compVar, "ratio"), 3.0f));
        outPreset.compAttack = juce::jlimit(0.1f, 200.0f, detail::parseFloatTolerant(detail::getPropAny(compVar, "attack", "attackMs"), 15.0f));
        outPreset.compRelease = juce::jlimit(10.0f, 1000.0f, detail::parseFloatTolerant(detail::getPropAny(compVar, "release", "releaseMs"), 120.0f));
        outPreset.compKnee = juce::jlimit(0.0f, 24.0f, detail::parseFloatTolerant(detail::getPropAny(compVar, "knee", "kneeDb"), 6.0f));
        outPreset.compMakeup = juce::jlimit(0.0f, 24.0f, detail::parseFloatTolerant(detail::getPropAny(compVar, "makeup", "makeupGainDb"), 0.0f));
        outPreset.compAutoMakeup = detail::parseBoolTolerant(detail::getPropAny(compVar, "auto_makeup", "autoMakeup"), false);
    }

    const auto knobVar = detail::getPropAny(parsed, "knobs");
    if (knobVar.isObject()) {
        outPreset.clarity = juce::jlimit(0.0f, 100.0f, detail::parseFloatTolerant(detail::getPropAny(knobVar, "clarity"), 0.0f));
        outPreset.virtualizer = juce::jlimit(0.0f, 100.0f, detail::parseFloatTolerant(detail::getPropAny(knobVar, "virtualizer"), 0.0f));
        outPreset.limiterCeiling = juce::jlimit(-12.0f, 0.0f, detail::parseFloatTolerant(detail::getPropAny(knobVar, "limiter_ceiling", "limiterCeilingDb", "limiter"), -0.3f));
        outPreset.limiterDrive = juce::jlimit(0.0f, 12.0f, detail::parseFloatTolerant(detail::getPropAny(knobVar, "limiter_drive", "limiterDriveDb"), 0.0f));
        outPreset.surround = juce::jlimit(0.0f, 100.0f, detail::parseFloatTolerant(detail::getPropAny(knobVar, "surround"), 0.0f));
    }

    const auto rotVar = detail::getPropAny(parsed, "rotation_360", "rotation360");
    if (rotVar.isObject()) {
        outPreset.rotEnabled = detail::parseBoolTolerant(detail::getPropAny(rotVar, "enabled"), false);
        outPreset.rotSpeedHz = juce::jlimit(0.05f, 2.0f, detail::parseFloatTolerant(detail::getPropAny(rotVar, "speed_hz", "speedHz"), 0.25f));
        const auto dirVar = detail::getPropAny(rotVar, "direction");
        const juce::String dStr = (!dirVar.isVoid() && !dirVar.isUndefined()) ? dirVar.toString().trim().toUpperCase() : juce::String("CLOCKWISE");
        if (dStr.contains("COUNTER")) outPreset.rotDirection = RotationDirection::CounterClockwise;
        else if (dStr.contains("PING")) outPreset.rotDirection = RotationDirection::PingPong;
        else outPreset.rotDirection = RotationDirection::Clockwise;
        outPreset.rotDepth = juce::jlimit(0.0f, 100.0f, detail::parseFloatTolerant(detail::getPropAny(rotVar, "depth", "depthPercent"), 75.0f));
        outPreset.rotSurroundWidth = juce::jlimit(0.0f, 100.0f, detail::parseFloatTolerant(detail::getPropAny(rotVar, "surround_width", "surroundWidthPercent"), 65.0f));
    }

    return true;
}

inline bool importPresetFromJson(const juce::String& rawText, StudioPreset& outPreset, juce::String& errorOut) {
    const int firstBrace = rawText.indexOfChar('{');
    const int lastBrace = rawText.lastIndexOfChar('}');
    if (firstBrace < 0 || lastBrace <= firstBrace) {
        errorOut = "Format JSON tidak ditemukan. Pastikan teks diawali '{' dan diakhiri '}'.";
        return false;
    }

    const juce::String rawSlice = rawText.substring(firstBrace, lastBrace + 1);
    const juce::String cleanedSlice = detail::stripTrailingCommas(rawSlice);

    juce::var parsed;
    const auto res = juce::JSON::parse(cleanedSlice, parsed);
    if (res.failed()) {
        errorOut = "JSON tidak valid: " + res.getErrorMessage();
        return false;
    }

    return parsePresetFromVar(parsed, outPreset, errorOut);
}

inline bool saveUserPresetsToFile(const juce::File& file, const std::vector<StudioPreset>& userPresets) {
    auto parentDir = file.getParentDirectory();
    if (!parentDir.exists())
        parentDir.createDirectory();

    juce::Array<juce::var> arr;
    for (const auto& p : userPresets)
        arr.add(presetToDynamicVar(p));

    auto* root = new juce::DynamicObject();
    root->setProperty("version", 1);
    root->setProperty("presets", arr);

    const juce::String jsonText = juce::JSON::toString(juce::var(root), false);
    return file.replaceWithText(jsonText);
}

inline std::vector<StudioPreset> loadUserPresetsFromFile(const juce::File& file) {
    std::vector<StudioPreset> loaded;
    if (!file.existsAsFile())
        return loaded;

    juce::var parsed;
    if (juce::JSON::parse(file.loadFileAsString(), parsed).failed() || !parsed.isObject())
        return loaded;

    if (auto* arr = parsed.getProperty("presets", juce::var()).getArray()) {
        for (const auto& item : *arr) {
            StudioPreset p;
            juce::String err;
            if (parsePresetFromVar(item, p, err)) {
                p.isFactory = false;
                loaded.push_back(std::move(p));
            }
        }
    }
    return loaded;
}

} // namespace rr
