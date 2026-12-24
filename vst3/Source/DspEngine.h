#pragma once

#include <juce_dsp/juce_dsp.h>
#include <array>
#include <atomic>
#include <cmath>
#include <vector>

namespace rr {

enum class FilterType : int {
    Bell = 0,
    LowShelf = 1,
    HighShelf = 2,
    LowCut = 3,
    HighCut = 4
};

enum class RotationDirection : int {
    Clockwise = 0,
    CounterClockwise = 1,
    PingPong = 2
};

static constexpr int kNumBands = 31;

inline constexpr std::array<float, kNumBands> kIsoFrequencies = {
    20.0f, 25.0f, 31.5f, 40.0f, 50.0f, 63.0f, 80.0f, 100.0f, 125.0f, 160.0f,
    200.0f, 250.0f, 315.0f, 400.0f, 500.0f, 630.0f, 800.0f, 1000.0f, 1250.0f, 1600.0f,
    2000.0f, 2500.0f, 3150.0f, 4000.0f, 5000.0f, 6300.0f, 8000.0f, 10000.0f, 12500.0f, 16000.0f, 20000.0f
};

inline juce::String formatFrequencyLabel(float freq) {
    if (freq >= 1000.0f) {
        float k = freq / 1000.0f;
        if (std::abs(k - std::round(k)) < 0.05f)
            return juce::String(static_cast<int>(std::round(k))) + "k";
        return juce::String(k, 1) + "k";
    }
    if (std::abs(freq - std::round(freq)) < 0.05f)
        return juce::String(static_cast<int>(std::round(freq)));
    return juce::String(freq, 1);
}

struct BandParams {
    float frequency = 1000.0f;
    float gainDb = 0.0f;
    float qFactor = 1.41f;
    FilterType type = FilterType::Bell;
    bool enabled = true;
};

struct StereoBiquad {
    float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f;
    float a1 = 0.0f, a2 = 0.0f;
    float z1L = 0.0f, z2L = 0.0f;
    float z1R = 0.0f, z2R = 0.0f;

    void reset() noexcept {
        z1L = z2L = z1R = z2R = 0.0f;
    }

    void setBypass() noexcept {
        b0 = 1.0f; b1 = 0.0f; b2 = 0.0f;
        a1 = 0.0f; a2 = 0.0f;
    }

    void updateCoefficients(double sampleRate, const BandParams& p) noexcept {
        if (!p.enabled || sampleRate <= 0.0) {
            setBypass();
            return;
        }
        if ((p.type == FilterType::Bell || p.type == FilterType::LowShelf || p.type == FilterType::HighShelf)
            && std::abs(p.gainDb) < 0.01f) {
            setBypass();
            return;
        }

        const double nyquist = sampleRate * 0.49;
        const double f0 = juce::jlimit(10.0, nyquist, static_cast<double>(p.frequency));
        const double Q = juce::jlimit(0.1, 10.0, static_cast<double>(p.qFactor));
        const double dBgain = juce::jlimit(-24.0, 24.0, static_cast<double>(p.gainDb));

        const double A = std::pow(10.0, dBgain / 40.0);
        const double w0 = 2.0 * juce::MathConstants<double>::pi * f0 / sampleRate;
        const double cosW0 = std::cos(w0);
        const double sinW0 = std::sin(w0);
        const double alpha = sinW0 / (2.0 * Q);

        double cb0 = 1.0, cb1 = 0.0, cb2 = 0.0;
        double ca0 = 1.0, ca1 = 0.0, ca2 = 0.0;

        switch (p.type) {
            case FilterType::Bell: {
                cb0 = 1.0 + alpha * A;
                cb1 = -2.0 * cosW0;
                cb2 = 1.0 - alpha * A;
                ca0 = 1.0 + alpha / A;
                ca1 = -2.0 * cosW0;
                ca2 = 1.0 - alpha / A;
                break;
            }
            case FilterType::LowShelf: {
                const double sqrtA = std::sqrt(A);
                const double shelfAlpha = sinW0 / 2.0 * std::sqrt((A + 1.0 / A) * (1.0 / juce::jlimit(0.25, 4.0, Q) - 1.0) + 2.0);
                const double twoSqrtAAlpha = 2.0 * sqrtA * (std::isnan(shelfAlpha) ? alpha : shelfAlpha);
                cb0 = A * ((A + 1.0) - (A - 1.0) * cosW0 + twoSqrtAAlpha);
                cb1 = 2.0 * A * ((A - 1.0) - (A + 1.0) * cosW0);
                cb2 = A * ((A + 1.0) - (A - 1.0) * cosW0 - twoSqrtAAlpha);
                ca0 = (A + 1.0) + (A - 1.0) * cosW0 + twoSqrtAAlpha;
                ca1 = -2.0 * ((A - 1.0) + (A + 1.0) * cosW0);
                ca2 = (A + 1.0) + (A - 1.0) * cosW0 - twoSqrtAAlpha;
                break;
            }
            case FilterType::HighShelf: {
                const double sqrtA = std::sqrt(A);
                const double shelfAlpha = sinW0 / 2.0 * std::sqrt((A + 1.0 / A) * (1.0 / juce::jlimit(0.25, 4.0, Q) - 1.0) + 2.0);
                const double twoSqrtAAlpha = 2.0 * sqrtA * (std::isnan(shelfAlpha) ? alpha : shelfAlpha);
                cb0 = A * ((A + 1.0) + (A - 1.0) * cosW0 + twoSqrtAAlpha);
                cb1 = -2.0 * A * ((A - 1.0) + (A + 1.0) * cosW0);
                cb2 = A * ((A + 1.0) + (A - 1.0) * cosW0 - twoSqrtAAlpha);
                ca0 = (A + 1.0) - (A - 1.0) * cosW0 + twoSqrtAAlpha;
                ca1 = 2.0 * ((A - 1.0) - (A + 1.0) * cosW0);
                ca2 = (A + 1.0) - (A - 1.0) * cosW0 - twoSqrtAAlpha;
                break;
            }
            case FilterType::LowCut: {
                cb0 = (1.0 + cosW0) * 0.5;
                cb1 = -(1.0 + cosW0);
                cb2 = (1.0 + cosW0) * 0.5;
                ca0 = 1.0 + alpha;
                ca1 = -2.0 * cosW0;
                ca2 = 1.0 - alpha;
                break;
            }
            case FilterType::HighCut: {
                cb0 = (1.0 - cosW0) * 0.5;
                cb1 = 1.0 - cosW0;
                cb2 = (1.0 - cosW0) * 0.5;
                ca0 = 1.0 + alpha;
                ca1 = -2.0 * cosW0;
                ca2 = 1.0 - alpha;
                break;
            }
        }

        const double invA0 = 1.0 / ca0;
        b0 = static_cast<float>(cb0 * invA0);
        b1 = static_cast<float>(cb1 * invA0);
        b2 = static_cast<float>(cb2 * invA0);
        a1 = static_cast<float>(ca1 * invA0);
        a2 = static_cast<float>(ca2 * invA0);
    }

    inline void processStereo(float& inL, float& inR) noexcept {
        const float outL = b0 * inL + z1L;
        z1L = b1 * inL - a1 * outL + z2L;
        z2L = b2 * inL - a2 * outL;
        inL = outL;

        const float outR = b0 * inR + z1R;
        z1R = b1 * inR - a1 * outR + z2R;
        z2R = b2 * inR - a2 * outR;
        inR = outR;
    }

    float magnitudeDbAt(double sampleRate, float fTarget) const noexcept {
        if (sampleRate <= 0.0) return 0.0f;
        const double w = 2.0 * juce::MathConstants<double>::pi * static_cast<double>(fTarget) / sampleRate;
        const double cosW = std::cos(w);
        const double cos2W = std::cos(2.0 * w);
        const double sinW = std::sin(w);
        const double sin2W = std::sin(2.0 * w);

        const double numRe = b0 + b1 * cosW + b2 * cos2W;
        const double numIm = -b1 * sinW - b2 * sin2W;
        const double denRe = 1.0 + a1 * cosW + a2 * cos2W;
        const double denIm = -a1 * sinW - a2 * sin2W;

        const double numMagSq = numRe * numRe + numIm * numIm;
        const double denMagSq = juce::jmax(1e-18, denRe * denRe + denIm * denIm);
        const double mag = std::sqrt(numMagSq / denMagSq);
        return static_cast<float>(20.0 * std::log10(juce::jmax(1e-6, mag)));
    }
};

class RrProDspEngine {
public:
    void prepare(double newSampleRate, int /*maxBlockSize*/) {
        sampleRate = newSampleRate > 0.0 ? newSampleRate : 44100.0;
        for (auto& b : filters)
            b.reset();
        clarityHpf.reset();
        BandParams clarityInit;
        clarityInit.frequency = 3200.0f;
        clarityInit.gainDb = 0.0f;
        clarityInit.qFactor = 0.707f;
        clarityInit.type = FilterType::LowCut;
        clarityInit.enabled = true;
        clarityHpf.updateCoefficients(sampleRate, clarityInit);

        compEnvDb = -96.0f;
        limiterEnv = 1.0f;
        rotationPhase = 0.0;
        pingPongDir = 1.0;
        delayBuffer.assign(static_cast<size_t>(sampleRate * 0.05) + 16, 0.0f);
        delayWritePos = 0;
    }

    void updateBand(int idx, const BandParams& params) {
        if (idx >= 0 && idx < kNumBands) {
            bandParams[static_cast<size_t>(idx)] = params;
            filters[static_cast<size_t>(idx)].updateCoefficients(sampleRate, params);
        }
    }

    float getCompositeCurveDb(float freq) const noexcept {
        float total = 0.0f;
        for (int i = 0; i < kNumBands; ++i) {
            if (bandParams[static_cast<size_t>(i)].enabled)
                total += filters[static_cast<size_t>(i)].magnitudeDbAt(sampleRate, freq);
        }
        return juce::jlimit(-24.0f, 24.0f, total);
    }

    struct MasterControls {
        bool masterPower = true;
        bool eqEnabled = true;
        bool compKnobsEnabled = true;

        bool compEnabled = true;
        float compThresholdDb = -18.0f;
        float compRatio = 3.0f;
        float compAttackMs = 15.0f;
        float compReleaseMs = 120.0f;
        float compKneeDb = 6.0f;
        float compMakeupDb = 0.0f;
        bool compAutoMakeup = false;

        float clarityPct = 0.0f;
        float virtualizerPct = 0.0f;
        float surroundPct = 0.0f;
        float limiterCeilingDb = -0.3f;
        float limiterDriveDb = 0.0f;

        bool rotEnabled = false;
        float rotSpeedHz = 0.25f;
        RotationDirection rotDirection = RotationDirection::Clockwise;
        float rotDepthPct = 75.0f;
        float rotSurroundWidthPct = 65.0f;
    };

    void processBlock(juce::AudioBuffer<float>& buffer, const MasterControls& ctrl) noexcept {
        const int numSamples = buffer.getNumSamples();
        const int numChannels = buffer.getNumChannels();
        if (numSamples <= 0 || numChannels <= 0) return;

        float* left = buffer.getWritePointer(0);
        float* right = numChannels > 1 ? buffer.getWritePointer(1) : nullptr;

        if (!ctrl.masterPower) {
            float peak = 0.0f;
            for (int i = 0; i < numSamples; ++i) {
                const float l = left[i];
                const float r = right ? right[i] : l;
                peak = juce::jmax(peak, std::abs(l), std::abs(r));
            }
            outputPeakLinear.store(peak, std::memory_order_relaxed);
            gainReductionDb.store(0.0f, std::memory_order_relaxed);
            return;
        }

        const float attackCoeff = std::exp(-1.0f / static_cast<float>(juce::jmax(0.0001, ctrl.compAttackMs * 0.001) * sampleRate));
        const float releaseCoeff = std::exp(-1.0f / static_cast<float>(juce::jmax(0.001, ctrl.compReleaseMs * 0.001) * sampleRate));
        const float autoMakeupDb = ctrl.compAutoMakeup
            ? juce::jlimit(0.0f, 12.0f, (-ctrl.compThresholdDb) * (1.0f - 1.0f / juce::jmax(1.0f, ctrl.compRatio)) * 0.35f)
            : 0.0f;
        const float totalMakeupLinear = juce::Decibels::decibelsToGain(ctrl.compMakeupDb + autoMakeupDb);

        const float clarityAmt = juce::jlimit(0.0f, 1.0f, ctrl.clarityPct * 0.01f);
        const float virtAmt = juce::jlimit(0.0f, 1.0f, ctrl.virtualizerPct * 0.01f);
        const float surrAmt = juce::jlimit(0.0f, 1.0f, ctrl.surroundPct * 0.01f);
        const float driveLinear = juce::Decibels::decibelsToGain(ctrl.limiterDriveDb);
        const float ceilingLinear = juce::Decibels::decibelsToGain(ctrl.limiterCeilingDb);
        const float limReleaseCoeff = std::exp(-1.0f / static_cast<float>(0.060 * sampleRate));

        const double phaseInc = (2.0 * juce::MathConstants<double>::pi * static_cast<double>(ctrl.rotSpeedHz)) / sampleRate;
        const float rotDepth = juce::jlimit(0.0f, 1.0f, ctrl.rotDepthPct * 0.01f);
        const float rotWidth = juce::jlimit(0.0f, 1.0f, ctrl.rotSurroundWidthPct * 0.01f);

        float maxGrBlock = 0.0f;
        float maxPeakBlock = 0.0f;

        for (int i = 0; i < numSamples; ++i) {
            float l = left[i];
            float r = right ? right[i] : l;

            // 1. 31-Band Parametric EQ Cascade (individually toggleable)
            if (ctrl.eqEnabled) {
                for (int b = 0; b < kNumBands; ++b) {
                    filters[static_cast<size_t>(b)].processStereo(l, r);
                }
            }

            // 2. COMP & KNOBS Module (individually toggleable)
            if (ctrl.compKnobsEnabled) {
                // 2a. Studio Dynamics Compressor (Soft Knee)
                if (ctrl.compEnabled) {
                    const float detector = juce::jmax(std::abs(l), std::abs(r), 1e-6f);
                    const float levelDb = juce::Decibels::gainToDecibels(detector);
                    if (levelDb > compEnvDb)
                        compEnvDb = attackCoeff * compEnvDb + (1.0f - attackCoeff) * levelDb;
                    else
                        compEnvDb = releaseCoeff * compEnvDb + (1.0f - releaseCoeff) * levelDb;

                    const float overDb = compEnvDb - ctrl.compThresholdDb;
                    const float halfKnee = ctrl.compKneeDb * 0.5f;
                    float grDb = 0.0f;

                    if (ctrl.compKneeDb > 0.01f && overDb > -halfKnee && overDb < halfKnee) {
                        const float x = overDb + halfKnee;
                        grDb = ((1.0f / juce::jmax(1.0f, ctrl.compRatio)) - 1.0f) * (x * x) / (2.0f * ctrl.compKneeDb);
                    } else if (overDb >= halfKnee) {
                        grDb = overDb * ((1.0f / juce::jmax(1.0f, ctrl.compRatio)) - 1.0f);
                    }

                    maxGrBlock = juce::jmax(maxGrBlock, -grDb);
                    const float compGain = juce::Decibels::decibelsToGain(grDb) * totalMakeupLinear;
                    l *= compGain;
                    r *= compGain;
                }

                // 2b. Clarity (High-frequency harmonic exciter)
                if (clarityAmt > 0.001f) {
                    float hiL = l;
                    float hiR = r;
                    clarityHpf.processStereo(hiL, hiR);
                    const float satL = std::tanh(hiL * 2.2f) * 0.55f;
                    const float satR = std::tanh(hiR * 2.2f) * 0.55f;
                    l += satL * clarityAmt * 0.45f;
                    r += satR * clarityAmt * 0.45f;
                }

                // 2c. Virtualizer & Surround (Mid/Side Width + Micro-Ambience)
                if (virtAmt > 0.001f || surrAmt > 0.001f) {
                    const float mid = 0.5f * (l + r);
                    const float side = 0.5f * (l - r);
                    const float widthBoost = 1.0f + virtAmt * 0.65f + surrAmt * 0.35f;

                    float ambL = 0.0f, ambR = 0.0f;
                    if (!delayBuffer.empty()) {
                        const size_t sz = delayBuffer.size();
                        delayBuffer[delayWritePos] = mid;
                        const size_t tapL = (delayWritePos + sz - static_cast<size_t>(sampleRate * 0.011)) % sz;
                        const size_t tapR = (delayWritePos + sz - static_cast<size_t>(sampleRate * 0.017)) % sz;
                        ambL = delayBuffer[tapL] * surrAmt * 0.22f;
                        ambR = -delayBuffer[tapR] * surrAmt * 0.22f;
                        delayWritePos = (delayWritePos + 1) % sz;
                    }

                    l = mid + side * widthBoost + ambL;
                    r = mid - side * widthBoost + ambR;
                }
            }

            // 3. Auto 360° 3D Audio Rotation (individually toggleable)
            if (ctrl.rotEnabled) {
                if (ctrl.rotDirection == RotationDirection::Clockwise) {
                    rotationPhase += phaseInc;
                    if (rotationPhase >= 2.0 * juce::MathConstants<double>::pi)
                        rotationPhase -= 2.0 * juce::MathConstants<double>::pi;
                } else if (ctrl.rotDirection == RotationDirection::CounterClockwise) {
                    rotationPhase -= phaseInc;
                    if (rotationPhase < 0.0)
                        rotationPhase += 2.0 * juce::MathConstants<double>::pi;
                } else {
                    rotationPhase += phaseInc * pingPongDir;
                    if (rotationPhase > juce::MathConstants<double>::pi * 0.5) {
                        rotationPhase = juce::MathConstants<double>::pi * 0.5;
                        pingPongDir = -1.0;
                    } else if (rotationPhase < -juce::MathConstants<double>::pi * 0.5) {
                        rotationPhase = -juce::MathConstants<double>::pi * 0.5;
                        pingPongDir = 1.0;
                    }
                }

                const float panSine = static_cast<float>(std::sin(rotationPhase)) * rotDepth;
                const float depthCos = static_cast<float>(std::cos(rotationPhase));
                const float gainL = juce::jlimit(0.15f, 1.35f, 1.0f - panSine * 0.48f);
                const float gainR = juce::jlimit(0.15f, 1.35f, 1.0f + panSine * 0.48f);

                const float mid = 0.5f * (l * gainL + r * gainR);
                const float side = 0.5f * (l * gainL - r * gainR) * (1.0f + rotWidth * 0.45f * (1.0f - 0.3f * depthCos));
                l = mid + side;
                r = mid - side;
                currentAzimuthRad.store(static_cast<float>(rotationPhase), std::memory_order_relaxed);
            }

            // 4. Brickwall Studio Limiter (part of COMP & KNOBS module)
            if (ctrl.compKnobsEnabled) {
                l *= driveLinear;
                r *= driveLinear;
                const float peakSample = juce::jmax(std::abs(l), std::abs(r));
                const float targetGain = peakSample > ceilingLinear ? (ceilingLinear / peakSample) : 1.0f;
                if (targetGain < limiterEnv)
                    limiterEnv = targetGain;
                else
                    limiterEnv = limReleaseCoeff * limiterEnv + (1.0f - limReleaseCoeff) * targetGain;

                l *= limiterEnv;
                r *= limiterEnv;
            }

            // Soft safety clip at 0 dBFS
            l = juce::jlimit(-1.0f, 1.0f, l);
            r = juce::jlimit(-1.0f, 1.0f, r);

            left[i] = l;
            if (right) right[i] = r;

            maxPeakBlock = juce::jmax(maxPeakBlock, std::abs(l), std::abs(r));
        }

        gainReductionDb.store(maxGrBlock, std::memory_order_relaxed);
        outputPeakLinear.store(maxPeakBlock, std::memory_order_relaxed);
    }

    std::atomic<float> gainReductionDb { 0.0f };
    std::atomic<float> outputPeakLinear { 0.0f };
    std::atomic<float> currentAzimuthRad { 0.0f };

private:
    double sampleRate = 44100.0;
    std::array<BandParams, kNumBands> bandParams {};
    std::array<StereoBiquad, kNumBands> filters {};
    StereoBiquad clarityHpf {};

    float compEnvDb = -96.0f;
    float limiterEnv = 1.0f;
    double rotationPhase = 0.0;
    double pingPongDir = 1.0;
    std::vector<float> delayBuffer;
    size_t delayWritePos = 0;
};

} // namespace rr
