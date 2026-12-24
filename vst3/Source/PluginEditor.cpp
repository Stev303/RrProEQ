#include "PluginEditor.h"
#include "BinaryData.h"

// ============================================================================
// EqCurveComponent
// ============================================================================
EqCurveComponent::EqCurveComponent(RrProEqAudioProcessor& p) : processor(p) {
    setRepaintsOnMouseActivity(true);
}

void EqCurveComponent::setSelectedBand(int idx) {
    selectedBand = juce::jlimit(0, rr::kNumBands - 1, idx);
    repaint();
}

float EqCurveComponent::freqToX(float freq, float width) const noexcept {
    const float minLog = std::log(20.0f);
    const float maxLog = std::log(20000.0f);
    const float ratio = (std::log(juce::jlimit(20.0f, 20000.0f, freq)) - minLog) / (maxLog - minLog);
    return ratio * width;
}

float EqCurveComponent::xToFreq(float x, float width) const noexcept {
    const float minLog = std::log(20.0f);
    const float maxLog = std::log(20000.0f);
    const float ratio = juce::jlimit(0.0f, 1.0f, x / juce::jmax(1.0f, width));
    return juce::jlimit(20.0f, 20000.0f, std::exp(minLog + ratio * (maxLog - minLog)));
}

float EqCurveComponent::gainToY(float gainDb, float height) const noexcept {
    const float norm = (juce::jlimit(-24.0f, 24.0f, gainDb) + 24.0f) / 48.0f;
    return height * (1.0f - norm);
}

float EqCurveComponent::yToGain(float y, float height) const noexcept {
    const float norm = 1.0f - juce::jlimit(0.0f, 1.0f, y / juce::jmax(1.0f, height));
    return juce::jlimit(-24.0f, 24.0f, -24.0f + norm * 48.0f);
}

void EqCurveComponent::updateSpectrum() {
    if (!processor.nextFftBlockReady.load(std::memory_order_relaxed))
        return;

    window.multiplyWithWindowingTable(processor.fftData.data(), RrProEqAudioProcessor::kFftSize);
    forwardFFT.performFrequencyOnlyForwardTransform(processor.fftData.data());

    const int numBins = RrProEqAudioProcessor::kFftSize / 2;
    for (int i = 0; i < numBins; ++i) {
        const float mag = processor.fftData[static_cast<size_t>(i)] / static_cast<float>(RrProEqAudioProcessor::kFftSize);
        const float db = juce::Decibels::gainToDecibels(juce::jmax(1e-5f, mag), -90.0f);
        const float norm = juce::jlimit(0.0f, 1.0f, (db + 90.0f) / 90.0f);
        scopeData[static_cast<size_t>(i)] = scopeData[static_cast<size_t>(i)] * 0.72f + norm * 0.28f;
    }

    processor.nextFftBlockReady.store(false, std::memory_order_relaxed);
    repaint();
}

void EqCurveComponent::paint(juce::Graphics& g) {
    const auto b = getLocalBounds().toFloat();
    const float w = b.getWidth();
    const float h = b.getHeight();

    // Recessed dark studio screen
    juce::ColourGradient bgGrad(juce::Colour(0xFF14181E), 0.0f, 0.0f,
                                juce::Colour(0xFF0A0C0F), 0.0f, h, false);
    g.setGradientFill(bgGrad);
    g.fillRoundedRectangle(b, 10.0f);

    g.setColour(juce::Colour(0xFF3E4652));
    g.drawRoundedRectangle(b.reduced(0.5f), 10.0f, 1.4f);

    // Frequency & dB grid
    g.setColour(juce::Colour(0xFF1E242E));
    const float gridFreqs[] = { 30.0f, 50.0f, 100.0f, 200.0f, 500.0f, 1000.0f, 2000.0f, 5000.0f, 10000.0f };
    for (float f : gridFreqs) {
        const float gx = freqToX(f, w);
        g.drawVerticalLine(static_cast<int>(gx), 4.0f, h - 4.0f);
    }

    const float gridDbs[] = { -18.0f, -12.0f, -6.0f, 0.0f, 6.0f, 12.0f, 18.0f };
    for (float db : gridDbs) {
        const float gy = gainToY(db, h);
        g.setColour(std::abs(db) < 0.1f ? juce::Colour(0xFF3A4454) : juce::Colour(0xFF1C212B));
        g.drawHorizontalLine(static_cast<int>(gy), 4.0f, w - 4.0f);
    }

    // Center amber vertical cursor at selected band
    const auto selPrefix = "band_" + juce::String(selectedBand) + "_";
    const float selFreq = processor.apvts.getRawParameterValue(selPrefix + "freq")->load();
    const float selX = freqToX(selFreq, w);
    g.setColour(juce::Colour(0xFFF59E0B).withAlpha(0.35f));
    g.drawVerticalLine(static_cast<int>(selX), 4.0f, h - 4.0f);

    // Real-time RTA Spectrum Fill
    juce::Path specPath;
    specPath.startNewSubPath(0.0f, h);
    const int numBins = RrProEqAudioProcessor::kFftSize / 2;
    const double sr = processor.getSampleRate() > 0.0 ? processor.getSampleRate() : 44100.0;
    for (int i = 1; i < numBins; ++i) {
        const float f = static_cast<float>(i * sr / RrProEqAudioProcessor::kFftSize);
        if (f < 20.0f || f > 20000.0f) continue;
        const float sx = freqToX(f, w);
        const float sy = h - scopeData[static_cast<size_t>(i)] * (h * 0.85f);
        specPath.lineTo(sx, sy);
    }
    specPath.lineTo(w, h);
    specPath.closeSubPath();
    g.setColour(juce::Colour(0xFF00E5FF).withAlpha(0.10f));
    g.fillPath(specPath);

    // Composite EQ Curve with Studio Glow
    const bool powered = processor.apvts.getRawParameterValue("master_power")->load() > 0.5f;
    const bool eqModOn = processor.apvts.getRawParameterValue("eq_module_enabled")->load() > 0.5f;
    const bool eqActive = powered && eqModOn;
    const juce::Colour curveCol = eqActive ? juce::Colour(0xFF00E5FF) : juce::Colour(0xFF64748B);

    juce::Path curvePath;
    const int steps = 180;
    for (int s = 0; s <= steps; ++s) {
        const float px = (static_cast<float>(s) / static_cast<float>(steps)) * w;
        const float f = xToFreq(px, w);
        const float db = processor.dspEngine.getCompositeCurveDb(f);
        const float py = gainToY(db, h);
        if (s == 0) curvePath.startNewSubPath(px, py);
        else curvePath.lineTo(px, py);
    }

    g.setColour(curveCol.withAlpha(0.24f));
    g.strokePath(curvePath, juce::PathStrokeType(8.0f, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));
    g.setColour(curveCol);
    g.strokePath(curvePath, juce::PathStrokeType(2.8f, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));

    // 31 Metallic-Ring Band Nodes
    for (int i = 0; i < rr::kNumBands; ++i) {
        const auto prefix = "band_" + juce::String(i) + "_";
        const float f = processor.apvts.getRawParameterValue(prefix + "freq")->load();
        const float gain = processor.apvts.getRawParameterValue(prefix + "gain")->load();
        const bool enabled = processor.apvts.getRawParameterValue(prefix + "enabled")->load() > 0.5f;

        const float nx = freqToX(f, w);
        const float ny = gainToY(gain, h);
        const bool isSel = (i == selectedBand);
        const float r = isSel ? 7.0f : 4.5f;

        if (isSel) {
            g.setColour(juce::Colour(0xFFF59E0B).withAlpha(0.35f));
            g.fillEllipse(nx - 11.0f, ny - 11.0f, 22.0f, 22.0f);
        }

        g.setColour(enabled ? (isSel ? juce::Colour(0xFFF59E0B) : juce::Colour(0xFFCBD5E1)) : juce::Colour(0xFF475569));
        g.fillEllipse(nx - r, ny - r, r * 2.0f, r * 2.0f);
        g.setColour(juce::Colour(0xFF0F172A));
        g.drawEllipse(nx - r, ny - r, r * 2.0f, r * 2.0f, 1.2f);
    }

    if (!eqModOn) {
        juce::Rectangle<float> badge(w - 146.0f, 10.0f, 134.0f, 22.0f);
        g.setColour(juce::Colour(0xFF1E293B).withAlpha(0.92f));
        g.fillRoundedRectangle(badge, 5.0f);
        g.setColour(juce::Colour(0xFFEF4444));
        g.drawRoundedRectangle(badge, 5.0f, 1.1f);
        g.setFont(juce::FontOptions(10.5f, juce::Font::bold));
        g.drawText("PRO EQ BYPASSED", badge, juce::Justification::centred);
    }
}

void EqCurveComponent::mouseDown(const juce::MouseEvent& e) {
    const float w = static_cast<float>(getWidth());
    const float h = static_cast<float>(getHeight());
    int nearest = selectedBand;
    float bestDist = 1e9f;

    for (int i = 0; i < rr::kNumBands; ++i) {
        const auto prefix = "band_" + juce::String(i) + "_";
        const float bx = freqToX(processor.apvts.getRawParameterValue(prefix + "freq")->load(), w);
        const float by = gainToY(processor.apvts.getRawParameterValue(prefix + "gain")->load(), h);
        const float dist = std::hypot(e.position.x - bx, e.position.y - by);
        if (dist < bestDist) {
            bestDist = dist;
            nearest = i;
        }
    }

    selectedBand = nearest;
    draggingBand = (bestDist < 36.0f) ? nearest : -1;
    if (onBandSelected) onBandSelected(selectedBand);
    repaint();
}

void EqCurveComponent::mouseDrag(const juce::MouseEvent& e) {
    if (draggingBand < 0) return;
    const float w = static_cast<float>(getWidth());
    const float h = static_cast<float>(getHeight());
    const float newFreq = xToFreq(e.position.x, w);
    const float newGain = yToGain(e.position.y, h);

    const auto prefix = "band_" + juce::String(draggingBand) + "_";
    if (auto* fParam = processor.apvts.getParameter(prefix + "freq"))
        fParam->setValueNotifyingHost(fParam->convertTo0to1(newFreq));
    if (auto* gParam = processor.apvts.getParameter(prefix + "gain"))
        gParam->setValueNotifyingHost(gParam->convertTo0to1(newGain));

    if (onBandSelected) onBandSelected(draggingBand);
    repaint();
}

void EqCurveComponent::mouseDoubleClick(const juce::MouseEvent&) {
    const auto prefix = "band_" + juce::String(selectedBand) + "_";
    const float isoFreq = rr::kIsoFrequencies[static_cast<size_t>(selectedBand)];
    if (auto* fParam = processor.apvts.getParameter(prefix + "freq"))
        fParam->setValueNotifyingHost(fParam->convertTo0to1(isoFreq));
    if (auto* gParam = processor.apvts.getParameter(prefix + "gain"))
        gParam->setValueNotifyingHost(gParam->convertTo0to1(0.0f));
    if (onBandSelected) onBandSelected(selectedBand);
    repaint();
}

// ============================================================================
// VuMeterComponent (Warm Amber Studio VU + GR Meter)
// ============================================================================
void VuMeterComponent::paint(juce::Graphics& g) {
    auto b = getLocalBounds().toFloat();
    juce::ColourGradient vuGrad(juce::Colour(0xFFE8B86B), b.getX(), b.getY(),
                                juce::Colour(0xFFB37B2E), b.getX(), b.getBottom(), false);
    g.setGradientFill(vuGrad);
    g.fillRoundedRectangle(b, 5.0f);

    g.setColour(juce::Colour(0xFF2B2216));
    g.drawRoundedRectangle(b.reduced(0.5f), 5.0f, 1.5f);

    g.setColour(juce::Colour(0xFF3E2B14));
    g.setFont(juce::FontOptions(10.0f, juce::Font::bold));
    g.drawText("VU / GR", b.removeFromTop(14.0f), juce::Justification::centred);

    // Output level bar
    auto meterArea = b.reduced(6.0f, 3.0f);
    auto outBar = meterArea.removeFromTop(meterArea.getHeight() * 0.48f);
    g.setColour(juce::Colour(0xFF2B2216).withAlpha(0.35f));
    g.fillRoundedRectangle(outBar, 2.0f);
    g.setColour(level > 0.88f ? juce::Colour(0xFFDC2626) : juce::Colour(0xFF1E293B));
    g.fillRoundedRectangle(outBar.withWidth(outBar.getWidth() * level), 2.0f);

    // Gain reduction bar
    meterArea.removeFromTop(2.0f);
    g.setColour(juce::Colour(0xFF2B2216).withAlpha(0.35f));
    g.fillRoundedRectangle(meterArea, 2.0f);
    const float grNorm = juce::jlimit(0.0f, 1.0f, reductionDb / 18.0f);
    g.setColour(juce::Colour(0xFF991B1B));
    g.fillRoundedRectangle(meterArea.withWidth(meterArea.getWidth() * grNorm), 2.0f);
}

// ============================================================================
// SavePresetOverlay (Embedded Modal Dialog)
// ============================================================================
SavePresetOverlay::SavePresetOverlay() {
    titleLabel.setText("Simpan Preset Studio", juce::dontSendNotification);
    titleLabel.setFont(juce::FontOptions(17.0f, juce::Font::bold));
    titleLabel.setColour(juce::Label::textColourId, juce::Colour(0xFF00E5FF));
    addAndMakeVisible(titleLabel);

    hintLabel.setText("Preset tersimpan permanen di PC dan muncul di daftar Preset:", juce::dontSendNotification);
    hintLabel.setFont(juce::FontOptions(12.0f));
    hintLabel.setColour(juce::Label::textColourId, juce::Colour(0xFFCBD5E1));
    addAndMakeVisible(hintLabel);

    nameEditor.setMultiLine(false);
    nameEditor.setReturnKeyStartsNewLine(false);
    nameEditor.setColour(juce::TextEditor::backgroundColourId, juce::Colour(0xFF0E1014));
    nameEditor.setColour(juce::TextEditor::textColourId, juce::Colours::white);
    nameEditor.setColour(juce::TextEditor::outlineColourId, juce::Colour(0xFF3E4652));
    nameEditor.setFont(juce::FontOptions(14.0f));
    addAndMakeVisible(nameEditor);

    saveNewBtn.setColour(juce::TextButton::buttonColourId, juce::Colour(0xFF0284C7));
    saveNewBtn.setColour(juce::TextButton::textColourOffId, juce::Colours::white);
    saveNewBtn.onClick = [this]() {
        if (onSaveConfirmed)
            onSaveConfirmed(nameEditor.getText(), false);
        setVisible(false);
    };
    addAndMakeVisible(saveNewBtn);

    overwriteBtn.setColour(juce::TextButton::buttonColourId, juce::Colour(0xFFD97706));
    overwriteBtn.setColour(juce::TextButton::textColourOffId, juce::Colours::white);
    overwriteBtn.onClick = [this]() {
        if (allowOverwrite && onSaveConfirmed)
            onSaveConfirmed(nameEditor.getText(), true);
        setVisible(false);
    };
    addAndMakeVisible(overwriteBtn);

    cancelBtn.onClick = [this]() { setVisible(false); };
    addAndMakeVisible(cancelBtn);
}

void SavePresetOverlay::open(const juce::String& defaultName, bool canOverwrite) {
    allowOverwrite = canOverwrite;
    nameEditor.setText(defaultName, false);
    overwriteBtn.setEnabled(canOverwrite);
    overwriteBtn.setAlpha(canOverwrite ? 1.0f : 0.4f);
    setVisible(true);
    toFront(true);
    nameEditor.grabKeyboardFocus();
    nameEditor.selectAll();
}

void SavePresetOverlay::paint(juce::Graphics& g) {
    g.fillAll(juce::Colours::black.withAlpha(0.72f));

    auto card = getLocalBounds().withSizeKeepingCentre(440, 210).toFloat();
    g.setColour(juce::Colour(0xFF161B24));
    g.fillRoundedRectangle(card, 12.0f);
    g.setColour(juce::Colour(0xFF00E5FF).withAlpha(0.65f));
    g.drawRoundedRectangle(card, 12.0f, 1.6f);
}

void SavePresetOverlay::resized() {
    auto card = getLocalBounds().withSizeKeepingCentre(440, 210).reduced(20);
    titleLabel.setBounds(card.removeFromTop(26));
    card.removeFromTop(6);
    hintLabel.setBounds(card.removeFromTop(22));
    card.removeFromTop(10);
    nameEditor.setBounds(card.removeFromTop(34));
    card.removeFromTop(20);

    auto btnRow = card.removeFromTop(34);
    cancelBtn.setBounds(btnRow.removeFromLeft(90));
    btnRow.removeFromLeft(12);
    overwriteBtn.setBounds(btnRow.removeFromLeft(135));
    btnRow.removeFromLeft(10);
    saveNewBtn.setBounds(btnRow);
}

// ============================================================================
// JsonBridgeOverlay (Embedded Multi-Line Gemini AI JSON Dialog)
// ============================================================================
JsonBridgeOverlay::JsonBridgeOverlay() {
    titleLabel.setText("Gemini AI JSON Preset Bridge", juce::dontSendNotification);
    titleLabel.setFont(juce::FontOptions(17.0f, juce::Font::bold));
    titleLabel.setColour(juce::Label::textColourId, juce::Colour(0xFF00E5FF));
    addAndMakeVisible(titleLabel);

    step1Label.setText("1. Minta Preset ke Gemini AI (opsional — ketik karakter suara lalu salin prompt):", juce::dontSendNotification);
    step1Label.setFont(juce::FontOptions(12.0f, juce::Font::bold));
    step1Label.setColour(juce::Label::textColourId, juce::Colour(0xFF38BDF8));
    addAndMakeVisible(step1Label);

    goalEditor.setTextToShowWhenEmpty("Contoh: Vokal live Bigo jernih, bass empuk, anti sibilance", juce::Colour(0xFF64748B));
    goalEditor.setColour(juce::TextEditor::backgroundColourId, juce::Colour(0xFF0E1014));
    goalEditor.setColour(juce::TextEditor::textColourId, juce::Colours::white);
    goalEditor.setColour(juce::TextEditor::outlineColourId, juce::Colour(0xFF3E4652));
    addAndMakeVisible(goalEditor);

    copyPromptBtn.onClick = [this]() {
        const auto prompt = rr::buildGeminiPromptTemplate(goalEditor.getText());
        juce::SystemClipboard::copyTextToClipboard(prompt);
        statusLabel.setColour(juce::Label::textColourId, juce::Colour(0xFF10B981));
        statusLabel.setText("Prompt disalin! Tempel di Gemini AI, lalu klik PASTE CLIPBOARD di bawah.", juce::dontSendNotification);
    };
    addAndMakeVisible(copyPromptBtn);

    step2Label.setText("2. Tempel Jawaban JSON dari Gemini AI / Android Rr Pro EQ:", juce::dontSendNotification);
    step2Label.setFont(juce::FontOptions(12.0f, juce::Font::bold));
    step2Label.setColour(juce::Label::textColourId, juce::Colour(0xFF10B981));
    addAndMakeVisible(step2Label);

    pasteClipboardBtn.setColour(juce::TextButton::buttonColourId, juce::Colour(0xFF0F766E));
    pasteClipboardBtn.setColour(juce::TextButton::textColourOffId, juce::Colours::white);
    pasteClipboardBtn.onClick = [this]() {
        const auto clip = juce::SystemClipboard::getTextFromClipboard();
        if (clip.trim().isNotEmpty()) {
            jsonEditor.setText(clip, false);
            statusLabel.setColour(juce::Label::textColourId, juce::Colour(0xFF38BDF8));
            statusLabel.setText("JSON dari Clipboard ditempel. Klik PAKAI SAJA atau LOAD & SIMPAN.", juce::dontSendNotification);
        } else {
            statusLabel.setColour(juce::Label::textColourId, juce::Colour(0xFFEF4444));
            statusLabel.setText("Clipboard kosong! Salin JSON dari Gemini AI terlebih dahulu.", juce::dontSendNotification);
        }
    };
    addAndMakeVisible(pasteClipboardBtn);

    copyActiveJsonBtn.onClick = [this]() {
        if (onRequestCurrentJson) {
            const auto exported = onRequestCurrentJson();
            jsonEditor.setText(exported, false);
            juce::SystemClipboard::copyTextToClipboard(exported);
            statusLabel.setColour(juce::Label::textColourId, juce::Colour(0xFF10B981));
            statusLabel.setText("JSON preset aktif diekspor & disalin ke Clipboard.", juce::dontSendNotification);
        }
    };
    addAndMakeVisible(copyActiveJsonBtn);

    clearJsonBtn.onClick = [this]() {
        jsonEditor.clear();
        statusLabel.setText("", juce::dontSendNotification);
    };
    addAndMakeVisible(clearJsonBtn);

    jsonEditor.setMultiLine(true, true);
    jsonEditor.setReturnKeyStartsNewLine(true);
    jsonEditor.setScrollbarsShown(true);
    jsonEditor.setTextToShowWhenEmpty("Klik PASTE CLIPBOARD atau tempel blok JSON preset di sini...", juce::Colour(0xFF64748B));
    jsonEditor.setColour(juce::TextEditor::backgroundColourId, juce::Colour(0xFF0A0D12));
    jsonEditor.setColour(juce::TextEditor::textColourId, juce::Colour(0xFFE2E8F0));
    jsonEditor.setColour(juce::TextEditor::outlineColourId, juce::Colour(0xFF3E4652));
    jsonEditor.setFont(juce::FontOptions(12.5f));
    addAndMakeVisible(jsonEditor);

    statusLabel.setFont(juce::FontOptions(12.0f, juce::Font::bold));
    statusLabel.setColour(juce::Label::textColourId, juce::Colour(0xFF10B981));
    addAndMakeVisible(statusLabel);

    applyOnlyBtn.onClick = [this]() {
        if (onApplyJson) {
            juce::String msg;
            if (onApplyJson(jsonEditor.getText(), false, msg)) {
                setVisible(false);
            } else {
                statusLabel.setColour(juce::Label::textColourId, juce::Colour(0xFFEF4444));
                statusLabel.setText(msg, juce::dontSendNotification);
            }
        }
    };
    addAndMakeVisible(applyOnlyBtn);

    applyAndSaveBtn.setColour(juce::TextButton::buttonColourId, juce::Colour(0xFF0284C7));
    applyAndSaveBtn.setColour(juce::TextButton::textColourOffId, juce::Colours::white);
    applyAndSaveBtn.onClick = [this]() {
        if (onApplyJson) {
            juce::String msg;
            if (onApplyJson(jsonEditor.getText(), true, msg)) {
                setVisible(false);
            } else {
                statusLabel.setColour(juce::Label::textColourId, juce::Colour(0xFFEF4444));
                statusLabel.setText(msg, juce::dontSendNotification);
            }
        }
    };
    addAndMakeVisible(applyAndSaveBtn);

    closeBtn.onClick = [this]() { setVisible(false); };
    addAndMakeVisible(closeBtn);
}

void JsonBridgeOverlay::open(const juce::String& /*currentPresetJson*/) {
    // Keep editor clean (or auto-fill only if clipboard already contains JSON)
    const auto clip = juce::SystemClipboard::getTextFromClipboard().trim();
    if (clip.contains("{") && (clip.contains("eq_bands") || clip.contains("bands") || clip.contains("preset_name"))) {
        jsonEditor.setText(clip, false);
        statusLabel.setColour(juce::Label::textColourId, juce::Colour(0xFF38BDF8));
        statusLabel.setText("JSON dari Clipboard otomatis terdeteksi! Siap diterapkan.", juce::dontSendNotification);
    } else {
        jsonEditor.clear();
        statusLabel.setText("", juce::dontSendNotification);
    }
    setVisible(true);
    toFront(true);
    jsonEditor.grabKeyboardFocus();
}

void JsonBridgeOverlay::paint(juce::Graphics& g) {
    g.fillAll(juce::Colours::black.withAlpha(0.75f));

    auto card = getLocalBounds().withSizeKeepingCentre(660, 460).toFloat();
    g.setColour(juce::Colour(0xFF141821));
    g.fillRoundedRectangle(card, 12.0f);
    g.setColour(juce::Colour(0xFF00E5FF).withAlpha(0.65f));
    g.drawRoundedRectangle(card, 12.0f, 1.6f);
}

void JsonBridgeOverlay::resized() {
    auto card = getLocalBounds().withSizeKeepingCentre(660, 460).reduced(20);
    titleLabel.setBounds(card.removeFromTop(26));
    card.removeFromTop(8);

    // Section 1
    step1Label.setBounds(card.removeFromTop(20));
    card.removeFromTop(4);
    auto row1 = card.removeFromTop(32);
    copyPromptBtn.setBounds(row1.removeFromRight(170));
    row1.removeFromRight(8);
    goalEditor.setBounds(row1);

    card.removeFromTop(14);

    // Section 2
    step2Label.setBounds(card.removeFromTop(20));
    card.removeFromTop(6);
    auto toolRow = card.removeFromTop(30);
    pasteClipboardBtn.setBounds(toolRow.removeFromLeft(145));
    toolRow.removeFromLeft(8);
    copyActiveJsonBtn.setBounds(toolRow.removeFromLeft(155));
    toolRow.removeFromLeft(8);
    clearJsonBtn.setBounds(toolRow.removeFromLeft(105));

    card.removeFromTop(8);
    auto bottomBtns = card.removeFromBottom(34);
    card.removeFromBottom(6);
    statusLabel.setBounds(card.removeFromBottom(22));
    card.removeFromBottom(6);
    jsonEditor.setBounds(card);

    closeBtn.setBounds(bottomBtns.removeFromLeft(95));
    applyAndSaveBtn.setBounds(bottomBtns.removeFromRight(145));
    bottomBtns.removeFromRight(10);
    applyOnlyBtn.setBounds(bottomBtns.removeFromRight(120));
}

// ============================================================================
// ModulePowerPill & ModuleTabBox (Tab Card with Embedded ON/OFF Switch)
// ============================================================================
void RrProEqAudioProcessorEditor::ModulePowerPill::paintButton(
    juce::Graphics& g, bool shouldDrawButtonAsHighlighted, bool /*shouldDrawButtonAsDown*/) {
    auto b = getLocalBounds().toFloat().reduced(1.0f);
    const bool isOn = getToggleState();

    juce::Colour bg = isOn ? accent.withAlpha(shouldDrawButtonAsHighlighted ? 0.95f : 0.85f)
                           : juce::Colour(shouldDrawButtonAsHighlighted ? 0xFF1E2530 : 0xFF10141C);
    g.setColour(bg);
    g.fillRoundedRectangle(b, b.getHeight() * 0.5f);

    g.setColour(isOn ? accent.brighter(0.25f) : juce::Colour(0xFF475569));
    g.drawRoundedRectangle(b, b.getHeight() * 0.5f, 1.2f);

    // Status LED dot
    const float ledR = 3.5f;
    const float ledX = b.getX() + 9.0f;
    const float ledY = b.getCentreY();
    g.setColour(isOn ? juce::Colour(0xFF091016) : juce::Colour(0xFF64748B));
    g.fillEllipse(ledX - ledR, ledY - ledR, ledR * 2.0f, ledR * 2.0f);

    g.setColour(isOn ? juce::Colour(0xFF091016) : juce::Colour(0xFF94A3B8));
    g.setFont(juce::FontOptions(10.5f, juce::Font::bold));
    auto textRect = b.withTrimmedLeft(14.0f).withTrimmedRight(4.0f);
    g.drawText(isOn ? "ON" : "OFF", textRect, juce::Justification::centred);
}

RrProEqAudioProcessorEditor::ModuleTabBox::ModuleTabBox(const juce::String& titleText, juce::Colour accentCol)
    : powerSwitch(accentCol), title(titleText), accent(accentCol) {
    setRepaintsOnMouseActivity(true);
    addAndMakeVisible(powerSwitch);
}

void RrProEqAudioProcessorEditor::ModuleTabBox::setSelectedTab(bool selected) {
    if (isSelected != selected) {
        isSelected = selected;
        repaint();
    }
}

void RrProEqAudioProcessorEditor::ModuleTabBox::paint(juce::Graphics& g) {
    auto b = getLocalBounds().toFloat().reduced(0.5f);
    const bool modOn = powerSwitch.getToggleState();

    juce::Colour bg = isSelected
        ? juce::Colour(0xFF1C2432)
        : (isMouseOver(true) ? juce::Colour(0xFF181E29) : juce::Colour(0xFF131720));
    g.setColour(bg);
    g.fillRoundedRectangle(b, 7.0f);

    juce::Colour borderCol = isSelected
        ? accent.withAlpha(0.85f)
        : (modOn ? juce::Colour(0xFF334155) : juce::Colour(0xFF232A36));
    g.setColour(borderCol);
    g.drawRoundedRectangle(b, 7.0f, isSelected ? 1.6f : 1.1f);

    if (isSelected) {
        g.setColour(accent);
        g.fillRoundedRectangle(b.getX() + 10.0f, b.getBottom() - 2.5f, b.getWidth() - 20.0f, 2.5f, 1.2f);
    }

    auto textArea = getLocalBounds().withTrimmedLeft(12).withTrimmedRight(66);
    g.setColour(isSelected ? juce::Colours::white : (modOn ? juce::Colour(0xFFCBD5E1) : juce::Colour(0xFF64748B)));
    g.setFont(juce::FontOptions(12.5f, juce::Font::bold));
    g.drawText(title, textArea, juce::Justification::centredLeft);
}

void RrProEqAudioProcessorEditor::ModuleTabBox::resized() {
    auto r = getLocalBounds().reduced(8, 5);
    powerSwitch.setBounds(r.removeFromRight(52));
}

void RrProEqAudioProcessorEditor::ModuleTabBox::mouseUp(const juce::MouseEvent& e) {
    if (e.mouseWasClicked() && !powerSwitch.getBounds().contains(e.getPosition())) {
        if (onTabClicked)
            onTabClicked();
    }
}

// ============================================================================
// RrProEqAudioProcessorEditor
// ============================================================================
RrProEqAudioProcessorEditor::RrProEqAudioProcessorEditor(RrProEqAudioProcessor& p)
    : AudioProcessorEditor(&p),
      audioProcessor(p),
      curveCanvas(p) {
    setLookAndFeel(&studioLookAndFeel);
    logoImage = juce::ImageCache::getFromMemory(BinaryData::rr_logo_full_png, BinaryData::rr_logo_full_pngSize);

    // Generate brushed metal texture
    rackMetalTexture = juce::Image(juce::Image::RGB, 512, 256, true);
    juce::Random rng(303);
    for (int y = 0; y < 256; ++y) {
        const int d = rng.nextInt(10) - 5;
        const juce::Colour rowCol(static_cast<juce::uint8>(juce::jlimit(16, 48, 28 + d)),
                                  static_cast<juce::uint8>(juce::jlimit(18, 52, 32 + d)),
                                  static_cast<juce::uint8>(juce::jlimit(22, 60, 38 + d)));
        for (int x = 0; x < 512; ++x)
            rackMetalTexture.setPixelAt(x, y, rowCol);
    }

    // Top bar setup
    powerButton.setColour(juce::ToggleButton::tickColourId, juce::Colour(0xFF00E5FF));
    addAndMakeVisible(powerButton);
    powerAttachment = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment>(
        audioProcessor.apvts, "master_power", powerButton);

    presetBox.onChange = [this]() {
        const int idx = presetBox.getSelectedId() - 1;
        if (idx >= 0) {
            audioProcessor.setCurrentProgram(idx);
            refreshSelectedBandControls();
            curveCanvas.repaint();
            const bool canDel = audioProcessor.isUserPresetSelected();
            deletePresetButton.setEnabled(canDel);
            deletePresetButton.setAlpha(canDel ? 1.0f : 0.42f);
        }
    };
    addAndMakeVisible(presetBox);
    rebuildPresetComboBox();

    savePresetButton.setColour(juce::TextButton::buttonColourId, juce::Colour(0xFF0284C7));
    savePresetButton.setColour(juce::TextButton::textColourOffId, juce::Colours::white);
    savePresetButton.onClick = [this]() { openSavePresetOverlay(); };
    addAndMakeVisible(savePresetButton);

    deletePresetButton.setColour(juce::TextButton::buttonColourId, juce::Colour(0xFF991B1B));
    deletePresetButton.setColour(juce::TextButton::textColourOffId, juce::Colours::white);
    deletePresetButton.onClick = [this]() {
        if (audioProcessor.deleteCurrentUserPreset()) {
            rebuildPresetComboBox();
            refreshSelectedBandControls();
            curveCanvas.repaint();
        }
    };
    addAndMakeVisible(deletePresetButton);

    jsonBridgeButton.onClick = [this]() { openJsonBridgeOverlay(); };
    addAndMakeVisible(jsonBridgeButton);
    addAndMakeVisible(vuMeter);

    // Tabs with individual ON/OFF module switches
    tabEqBox.onTabClicked = [this]() { selectTab(0); };
    tabCompBox.onTabClicked = [this]() { selectTab(1); };
    tab360Box.onTabClicked = [this]() { selectTab(2); };
    tabEqBox.powerSwitch.onStateChange = [this]() { tabEqBox.repaint(); curveCanvas.repaint(); };
    tabCompBox.powerSwitch.onStateChange = [this]() { tabCompBox.repaint(); };
    tab360Box.powerSwitch.onStateChange = [this]() { tab360Box.repaint(); repaint(); };

    eqModAtt = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment>(
        audioProcessor.apvts, "eq_module_enabled", tabEqBox.powerSwitch);
    compKnobsModAtt = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment>(
        audioProcessor.apvts, "comp_knobs_enabled", tabCompBox.powerSwitch);
    rotTabModAtt = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment>(
        audioProcessor.apvts, "rot_enabled", tab360Box.powerSwitch);

    addAndMakeVisible(tabEqBox);
    addAndMakeVisible(tabCompBox);
    addAndMakeVisible(tab360Box);

    // Tab 0: PRO EQ
    curveCanvas.onBandSelected = [this](int idx) {
        selectedBand = idx;
        refreshSelectedBandControls();
    };
    addAndMakeVisible(curveCanvas);

    bandHeaderLabel.setFont(juce::FontOptions(13.0f, juce::Font::bold));
    bandHeaderLabel.setColour(juce::Label::textColourId, juce::Colour(0xFFF59E0B));
    addAndMakeVisible(bandHeaderLabel);

    bandEnableBtn.onClick = [this]() {
        const auto id = "band_" + juce::String(selectedBand) + "_enabled";
        if (auto* param = audioProcessor.apvts.getParameter(id)) {
            const float nextVal = param->getValue() > 0.5f ? 0.0f : 1.0f;
            param->setValueNotifyingHost(nextVal);
            refreshSelectedBandControls();
            curveCanvas.repaint();
        }
    };
    addAndMakeVisible(bandEnableBtn);

    const char* typeNames[5] = { "BELL", "L-SHF", "H-SHF", "L-CUT", "H-CUT" };
    for (int t = 0; t < 5; ++t) {
        typeButtons[t].setButtonText(typeNames[t]);
        typeButtons[t].onClick = [this, t]() {
            const auto id = "band_" + juce::String(selectedBand) + "_type";
            if (auto* param = audioProcessor.apvts.getParameter(id)) {
                param->setValueNotifyingHost(param->convertTo0to1(static_cast<float>(t)));
                refreshSelectedBandControls();
                curveCanvas.repaint();
            }
        };
        addAndMakeVisible(typeButtons[t]);
    }

    auto setupKnob = [this](juce::Slider& s, juce::Label& l, const juce::String& title, juce::Colour accent) {
        s.setSliderStyle(juce::Slider::RotaryHorizontalVerticalDrag);
        s.setTextBoxStyle(juce::Slider::TextBoxBelow, false, 68, 18);
        s.setColour(juce::Slider::rotarySliderFillColourId, accent);
        addAndMakeVisible(s);

        l.setText(title, juce::dontSendNotification);
        l.setJustificationType(juce::Justification::centred);
        l.setFont(juce::FontOptions(11.0f, juce::Font::bold));
        l.setColour(juce::Label::textColourId, juce::Colour(0xFF94A3B8));
        addAndMakeVisible(l);
    };

    setupKnob(bandFreqSlider, freqTitleLbl, "FREQUENCY", juce::Colour(0xFF00E5FF));
    bandFreqSlider.setRange(20.0, 20000.0, 0.1);
    bandFreqSlider.setSkewFactorFromMidPoint(1000.0);
    bandFreqSlider.setTextValueSuffix(" Hz");
    bandFreqSlider.onValueChange = [this]() {
        const auto id = "band_" + juce::String(selectedBand) + "_freq";
        if (auto* param = audioProcessor.apvts.getParameter(id))
            param->setValueNotifyingHost(param->convertTo0to1(static_cast<float>(bandFreqSlider.getValue())));
        curveCanvas.repaint();
    };

    setupKnob(bandGainSlider, gainTitleLbl, "GAIN", juce::Colour(0xFFF59E0B));
    bandGainSlider.setRange(-24.0, 24.0, 0.1);
    bandGainSlider.setTextValueSuffix(" dB");
    bandGainSlider.onValueChange = [this]() {
        const auto id = "band_" + juce::String(selectedBand) + "_gain";
        if (auto* param = audioProcessor.apvts.getParameter(id))
            param->setValueNotifyingHost(param->convertTo0to1(static_cast<float>(bandGainSlider.getValue())));
        curveCanvas.repaint();
    };

    setupKnob(bandQSlider, qTitleLbl, "Q-FACTOR", juce::Colour(0xFFA855F7));
    bandQSlider.setRange(0.1, 10.0, 0.01);
    bandQSlider.setSkewFactorFromMidPoint(1.41);
    bandQSlider.onValueChange = [this]() {
        const auto id = "band_" + juce::String(selectedBand) + "_q";
        if (auto* param = audioProcessor.apvts.getParameter(id))
            param->setValueNotifyingHost(param->convertTo0to1(static_cast<float>(bandQSlider.getValue())));
        curveCanvas.repaint();
    };

    resetFlatBtn.onClick = [this]() {
        audioProcessor.resetAllBandsFlat();
        refreshSelectedBandControls();
        curveCanvas.repaint();
    };
    addAndMakeVisible(resetFlatBtn);

    // 31-Band Graphic Faders strip
    faderViewport.setViewedComponent(&faderStripContainer, false);
    faderViewport.setScrollBarsShown(false, true);
    addAndMakeVisible(faderViewport);

    for (int i = 0; i < rr::kNumBands; ++i) {
        auto slider = std::make_unique<juce::Slider>();
        slider->setSliderStyle(juce::Slider::LinearVertical);
        slider->setTextBoxStyle(juce::Slider::TextBoxAbove, false, 38, 15);
        slider->setColour(juce::Slider::thumbColourId, juce::Colour(0xFF00E5FF));
        slider->onDragStart = [this, i]() {
            selectedBand = i;
            curveCanvas.setSelectedBand(i);
            refreshSelectedBandControls();
        };
        slider->onValueChange = [this, i]() {
            if (selectedBand == i)
                refreshSelectedBandControls();
            curveCanvas.repaint();
        };
        faderStripContainer.addAndMakeVisible(*slider);

        bandSliderAttachments[static_cast<size_t>(i)] =
            std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(
                audioProcessor.apvts, "band_" + juce::String(i) + "_gain", *slider);
        bandSliders[static_cast<size_t>(i)] = std::move(slider);

        auto lbl = std::make_unique<juce::Label>();
        lbl->setText(rr::formatFrequencyLabel(rr::kIsoFrequencies[static_cast<size_t>(i)]), juce::dontSendNotification);
        lbl->setJustificationType(juce::Justification::centred);
        lbl->setFont(juce::FontOptions(10.0f, juce::Font::bold));
        lbl->setColour(juce::Label::textColourId, juce::Colour(0xFF94A3B8));
        faderStripContainer.addAndMakeVisible(*lbl);
        bandFreqLabels[static_cast<size_t>(i)] = std::move(lbl);
    }

    // Tab 1: COMP & KNOBS
    addAndMakeVisible(compEnableBtn);
    compEnableAtt = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment>(audioProcessor.apvts, "comp_enabled", compEnableBtn);
    addAndMakeVisible(autoMakeupBtn);
    autoMakeupAtt = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment>(audioProcessor.apvts, "comp_auto_makeup", autoMakeupBtn);

    setupKnob(threshSlider, threshLbl, "THRESHOLD", juce::Colour(0xFFF59E0B));
    threshAtt = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(audioProcessor.apvts, "comp_threshold", threshSlider);

    setupKnob(ratioSlider, ratioLbl, "RATIO", juce::Colour(0xFFF59E0B));
    ratioAtt = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(audioProcessor.apvts, "comp_ratio", ratioSlider);

    setupKnob(attackSlider, attackLbl, "ATTACK", juce::Colour(0xFFF59E0B));
    attackAtt = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(audioProcessor.apvts, "comp_attack", attackSlider);

    setupKnob(releaseSlider, releaseLbl, "RELEASE", juce::Colour(0xFFF59E0B));
    releaseAtt = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(audioProcessor.apvts, "comp_release", releaseSlider);

    setupKnob(kneeSlider, kneeLbl, "KNEE", juce::Colour(0xFFF59E0B));
    kneeAtt = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(audioProcessor.apvts, "comp_knee", kneeSlider);

    setupKnob(makeupSlider, makeupLbl, "MAKEUP", juce::Colour(0xFFF59E0B));
    makeupAtt = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(audioProcessor.apvts, "comp_makeup", makeupSlider);

    setupKnob(claritySlider, clarityLbl, "CLARITY", juce::Colour(0xFF00E5FF));
    clarityAtt = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(audioProcessor.apvts, "knob_clarity", claritySlider);

    setupKnob(virtualizerSlider, virtualizerLbl, "VIRTUALIZER", juce::Colour(0xFFA855F7));
    virtualizerAtt = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(audioProcessor.apvts, "knob_virtualizer", virtualizerSlider);

    setupKnob(surroundSlider, surroundLbl, "SURROUND", juce::Colour(0xFF10B981));
    surroundAtt = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(audioProcessor.apvts, "knob_surround", surroundSlider);

    setupKnob(driveSlider, driveLbl, "LIMIT DRIVE", juce::Colour(0xFFEF4444));
    driveAtt = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(audioProcessor.apvts, "limiter_drive", driveSlider);

    setupKnob(ceilingSlider, ceilingLbl, "CEILING", juce::Colour(0xFFEF4444));
    ceilingAtt = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(audioProcessor.apvts, "limiter_ceiling", ceilingSlider);

    // Tab 2: 360° AUDIO
    addAndMakeVisible(rotEnableBtn);
    rotEnableAtt = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment>(audioProcessor.apvts, "rot_enabled", rotEnableBtn);

    rotDirBox.addItem("CLOCKWISE (CW)", 1);
    rotDirBox.addItem("COUNTER-CLOCKWISE (CCW)", 2);
    rotDirBox.addItem("PING-PONG (L <-> R)", 3);
    addAndMakeVisible(rotDirBox);
    rotDirAtt = std::make_unique<juce::AudioProcessorValueTreeState::ComboBoxAttachment>(audioProcessor.apvts, "rot_direction", rotDirBox);

    setupKnob(rotSpeedSlider, rotSpeedLbl, "ORBIT SPEED (Hz)", juce::Colour(0xFFA855F7));
    rotSpeedAtt = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(audioProcessor.apvts, "rot_speed", rotSpeedSlider);

    setupKnob(rotDepthSlider, rotDepthLbl, "360° DEPTH (%)", juce::Colour(0xFF00E5FF));
    rotDepthAtt = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(audioProcessor.apvts, "rot_depth", rotDepthSlider);

    setupKnob(rotWidthSlider, rotWidthLbl, "SURROUND WIDTH (%)", juce::Colour(0xFF10B981));
    rotWidthAtt = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment>(audioProcessor.apvts, "rot_width", rotWidthSlider);

    // Embedded Overlays (added last so they sit on top of everything when visible)
    savePresetOverlay.onSaveConfirmed = [this](const juce::String& name, bool overwrite) {
        audioProcessor.saveUserPreset(name, overwrite);
        rebuildPresetComboBox();
    };
    addChildComponent(savePresetOverlay);

    jsonBridgeOverlay.onRequestCurrentJson = [this]() {
        return rr::exportPresetToJson(audioProcessor.captureCurrentPreset(audioProcessor.getActivePresetName()));
    };
    jsonBridgeOverlay.onApplyJson = [this](const juce::String& rawJson, bool saveToDisk, juce::String& statusMsg) -> bool {
        rr::StudioPreset imported;
        if (!rr::importPresetFromJson(rawJson, imported, statusMsg))
            return false;

        if (saveToDisk) {
            audioProcessor.addAndSelectImportedPreset(imported);
            rebuildPresetComboBox();
        } else {
            audioProcessor.applyStudioPreset(imported);
        }
        refreshSelectedBandControls();
        curveCanvas.repaint();
        return true;
    };
    addChildComponent(jsonBridgeOverlay);

    selectTab(0);
    refreshSelectedBandControls();

    setResizable(true, true);
    setResizeLimits(880, 580, 1440, 960);
    setSize(1020, 650);
    startTimerHz(30);
}

RrProEqAudioProcessorEditor::~RrProEqAudioProcessorEditor() {
    stopTimer();
    setLookAndFeel(nullptr);
}

void RrProEqAudioProcessorEditor::rebuildPresetComboBox() {
    presetBox.clear(juce::dontSendNotification);
    const int nFactory = audioProcessor.getFactoryPresetCount();
    const int total = audioProcessor.getTotalPresetCount();

    presetBox.addSectionHeading("BAWAAN STUDIO");
    for (int i = 0; i < nFactory; ++i)
        presetBox.addItem(audioProcessor.getPresetAt(i).name, i + 1);

    if (total > nFactory) {
        presetBox.addSeparator();
        presetBox.addSectionHeading("PRESET SAYA & GEMINI AI");
        for (int i = nFactory; i < total; ++i)
            presetBox.addItem(audioProcessor.getPresetAt(i).name, i + 1);
    }

    presetBox.setSelectedId(audioProcessor.getCurrentProgram() + 1, juce::dontSendNotification);
    const bool canDel = audioProcessor.isUserPresetSelected();
    deletePresetButton.setEnabled(canDel);
    deletePresetButton.setAlpha(canDel ? 1.0f : 0.42f);
}

void RrProEqAudioProcessorEditor::openSavePresetOverlay() {
    const bool canOverwrite = audioProcessor.isUserPresetSelected();
    const juce::String defaultName = canOverwrite
        ? audioProcessor.getActivePresetName()
        : juce::String("My Studio Preset");
    savePresetOverlay.setBounds(getLocalBounds());
    savePresetOverlay.open(defaultName, canOverwrite);
}

void RrProEqAudioProcessorEditor::openJsonBridgeOverlay() {
    const auto exportedJson = rr::exportPresetToJson(audioProcessor.captureCurrentPreset(audioProcessor.getActivePresetName()));
    jsonBridgeOverlay.setBounds(getLocalBounds());
    jsonBridgeOverlay.open(exportedJson);
}

void RrProEqAudioProcessorEditor::timerCallback() {
    vuMeter.setLevels(
        audioProcessor.dspEngine.outputPeakLinear.load(std::memory_order_relaxed),
        audioProcessor.dspEngine.gainReductionDb.load(std::memory_order_relaxed)
    );
    if (activeTab == 0)
        curveCanvas.updateSpectrum();
    else if (activeTab == 2)
        repaint();
}

void RrProEqAudioProcessorEditor::selectTab(int tabIdx) {
    activeTab = tabIdx;
    tabEqBox.setSelectedTab(tabIdx == 0);
    tabCompBox.setSelectedTab(tabIdx == 1);
    tab360Box.setSelectedTab(tabIdx == 2);

    const bool isEq = (tabIdx == 0);
    curveCanvas.setVisible(isEq);
    bandHeaderLabel.setVisible(isEq);
    bandEnableBtn.setVisible(isEq);
    for (int t = 0; t < 5; ++t) typeButtons[t].setVisible(isEq);
    bandFreqSlider.setVisible(isEq);
    bandGainSlider.setVisible(isEq);
    bandQSlider.setVisible(isEq);
    freqTitleLbl.setVisible(isEq);
    gainTitleLbl.setVisible(isEq);
    qTitleLbl.setVisible(isEq);
    resetFlatBtn.setVisible(isEq);
    faderViewport.setVisible(isEq);

    const bool isComp = (tabIdx == 1);
    compEnableBtn.setVisible(isComp);
    autoMakeupBtn.setVisible(isComp);
    threshSlider.setVisible(isComp); threshLbl.setVisible(isComp);
    ratioSlider.setVisible(isComp); ratioLbl.setVisible(isComp);
    attackSlider.setVisible(isComp); attackLbl.setVisible(isComp);
    releaseSlider.setVisible(isComp); releaseLbl.setVisible(isComp);
    kneeSlider.setVisible(isComp); kneeLbl.setVisible(isComp);
    makeupSlider.setVisible(isComp); makeupLbl.setVisible(isComp);
    claritySlider.setVisible(isComp); clarityLbl.setVisible(isComp);
    virtualizerSlider.setVisible(isComp); virtualizerLbl.setVisible(isComp);
    surroundSlider.setVisible(isComp); surroundLbl.setVisible(isComp);
    driveSlider.setVisible(isComp); driveLbl.setVisible(isComp);
    ceilingSlider.setVisible(isComp); ceilingLbl.setVisible(isComp);

    const bool is360 = (tabIdx == 2);
    rotEnableBtn.setVisible(is360);
    rotDirBox.setVisible(is360);
    rotSpeedSlider.setVisible(is360); rotSpeedLbl.setVisible(is360);
    rotDepthSlider.setVisible(is360); rotDepthLbl.setVisible(is360);
    rotWidthSlider.setVisible(is360); rotWidthLbl.setVisible(is360);

    resized();
    repaint();
}

void RrProEqAudioProcessorEditor::refreshSelectedBandControls() {
    const auto prefix = "band_" + juce::String(selectedBand) + "_";
    const float f = audioProcessor.apvts.getRawParameterValue(prefix + "freq")->load();
    const float g = audioProcessor.apvts.getRawParameterValue(prefix + "gain")->load();
    const float q = audioProcessor.apvts.getRawParameterValue(prefix + "q")->load();
    const int type = static_cast<int>(audioProcessor.apvts.getRawParameterValue(prefix + "type")->load());
    const bool en = audioProcessor.apvts.getRawParameterValue(prefix + "enabled")->load() > 0.5f;

    bandHeaderLabel.setText("BAND " + juce::String(selectedBand + 1) + "  (" + rr::formatFrequencyLabel(f) + " Hz)", juce::dontSendNotification);
    bandEnableBtn.setToggleState(en, juce::dontSendNotification);
    bandEnableBtn.setButtonText(en ? "BAND ON" : "BYPASS");

    for (int t = 0; t < 5; ++t)
        typeButtons[t].setToggleState(t == type, juce::dontSendNotification);

    bandFreqSlider.setValue(f, juce::dontSendNotification);
    bandGainSlider.setValue(g, juce::dontSendNotification);
    bandQSlider.setValue(q, juce::dontSendNotification);
}

void RrProEqAudioProcessorEditor::paint(juce::Graphics& g) {
    g.fillAll(juce::Colour(0xFF0E1014));

    // Top Studio Rack Header
    auto topRect = getLocalBounds().removeFromTop(74).toFloat();
    if (rackMetalTexture.isValid())
        g.drawImage(rackMetalTexture, topRect, juce::RectanglePlacement::fillDestination);

    g.setColour(juce::Colour(0xFF2B323D));
    g.drawHorizontalLine(74, 0.0f, static_cast<float>(getWidth()));

    // Rack Corner Screws
    auto drawScrew = [&g](float cx, float cy) {
        g.setColour(juce::Colour(0xFF475569));
        g.fillEllipse(cx - 5.0f, cy - 5.0f, 10.0f, 10.0f);
        g.setColour(juce::Colour(0xFF0F172A));
        g.drawLine(cx - 3.0f, cy, cx + 3.0f, cy, 1.3f);
        g.drawLine(cx, cy - 3.0f, cx, cy + 3.0f, 1.3f);
    };
    drawScrew(12.0f, 12.0f);
    drawScrew(12.0f, 62.0f);
    drawScrew(static_cast<float>(getWidth()) - 12.0f, 12.0f);
    drawScrew(static_cast<float>(getWidth()) - 12.0f, 62.0f);

    // Logo + Title
    if (logoImage.isValid()) {
        g.drawImageWithin(logoImage, 74, 15, 42, 42, juce::RectanglePlacement::centred);
    }

    g.setColour(juce::Colours::white);
    g.setFont(juce::FontOptions(17.0f, juce::Font::bold));
    g.drawText("Rr Pro EQ", 122, 14, 150, 24, juce::Justification::centredLeft);

    g.setColour(juce::Colour(0xFF00E5FF));
    g.setFont(juce::FontOptions(10.5f, juce::Font::bold));
    g.drawText("VST3 STUDIO • 31-BAND ISO", 122, 38, 175, 18, juce::Justification::centredLeft);

    // Tab 2: 360° Radar Visualizer
    if (activeTab == 2) {
        auto body = getLocalBounds().withTrimmedTop(118).reduced(16);
        auto radarBox = body.removeFromLeft(body.getWidth() / 2).reduced(10).toFloat();
        g.setColour(juce::Colour(0xFF14181F));
        g.fillRoundedRectangle(radarBox, 12.0f);
        g.setColour(juce::Colour(0xFF3E4652));
        g.drawRoundedRectangle(radarBox, 12.0f, 1.4f);

        const auto c = radarBox.getCentre();
        const float maxR = juce::jmin(radarBox.getWidth(), radarBox.getHeight()) * 0.40f;
        g.setColour(juce::Colour(0xFFA855F7).withAlpha(0.25f));
        g.drawEllipse(c.x - maxR, c.y - maxR, maxR * 2.0f, maxR * 2.0f, 1.2f);
        g.drawEllipse(c.x - maxR * 0.6f, c.y - maxR * 0.6f, maxR * 1.2f, maxR * 1.2f, 1.0f);

        const float angle = audioProcessor.dspEngine.currentAzimuthRad.load(std::memory_order_relaxed);
        const float px = c.x + std::sin(angle) * maxR * 0.85f;
        const float py = c.y - std::cos(angle) * maxR * 0.85f;

        g.setColour(juce::Colour(0xFF00E5FF).withAlpha(0.35f));
        g.drawLine(c.x, c.y, px, py, 2.0f);
        g.setColour(juce::Colour(0xFF00E5FF));
        g.fillEllipse(px - 8.0f, py - 8.0f, 16.0f, 16.0f);
    }
}

void RrProEqAudioProcessorEditor::resized() {
    auto area = getLocalBounds();

    // Top bar (74px)
    auto top = area.removeFromTop(74);
    const int w = top.getWidth();
    powerButton.setBounds(24, 21, 46, 32);
    vuMeter.setBounds(w - 162, 13, 138, 48);
    jsonBridgeButton.setBounds(w - 282, 20, 112, 34);
    deletePresetButton.setBounds(w - 348, 20, 60, 34);
    savePresetButton.setBounds(w - 418, 20, 64, 34);
    presetBox.setBounds(302, 20, juce::jmax(150, w - 728), 34);

    // Navigation Tabs with Individual ON/OFF Switches (40px)
    auto tabRow = area.removeFromTop(40).reduced(12, 3);
    const int tabW = (tabRow.getWidth() - 16) / 3;
    tabEqBox.setBounds(tabRow.removeFromLeft(tabW));
    tabRow.removeFromLeft(8);
    tabCompBox.setBounds(tabRow.removeFromLeft(tabW));
    tabRow.removeFromLeft(8);
    tab360Box.setBounds(tabRow);

    auto content = area.reduced(12, 6);

    if (activeTab == 0) {
        curveCanvas.setBounds(content.removeFromTop(215));
        content.removeFromTop(8);

        // Band Parameter Strip (122px)
        auto strip = content.removeFromTop(122);
        auto leftInfo = strip.removeFromLeft(310);
        auto headerRow = leftInfo.removeFromTop(30);
        bandHeaderLabel.setBounds(headerRow.removeFromLeft(210));
        bandEnableBtn.setBounds(headerRow.reduced(2));

        leftInfo.removeFromTop(8);
        auto typeRow = leftInfo.removeFromTop(34);
        const int btnW = (typeRow.getWidth() - 16) / 5;
        for (int t = 0; t < 5; ++t) {
            typeButtons[t].setBounds(typeRow.removeFromLeft(btnW));
            typeRow.removeFromLeft(4);
        }

        leftInfo.removeFromTop(8);
        resetFlatBtn.setBounds(leftInfo.removeFromTop(30).withWidth(130));

        // 3 Selected Band Knobs on Right
        auto knobRow = strip.reduced(8, 0);
        const int kw = knobRow.getWidth() / 3;
        auto k1 = knobRow.removeFromLeft(kw);
        freqTitleLbl.setBounds(k1.removeFromTop(16));
        bandFreqSlider.setBounds(k1);

        auto k2 = knobRow.removeFromLeft(kw);
        gainTitleLbl.setBounds(k2.removeFromTop(16));
        bandGainSlider.setBounds(k2);

        auto k3 = knobRow;
        qTitleLbl.setBounds(k3.removeFromTop(16));
        bandQSlider.setBounds(k3);

        content.removeFromTop(8);

        // 31-Band Graphic Faders Viewport
        faderViewport.setBounds(content);
        const int colW = 36;
        const int totalW = juce::jmax(content.getWidth(), rr::kNumBands * colW);
        const int faderH = juce::jmax(120, content.getHeight() - 14);
        faderStripContainer.setBounds(0, 0, totalW, faderH);

        for (int i = 0; i < rr::kNumBands; ++i) {
            juce::Rectangle<int> col(i * colW, 0, colW, faderH);
            bandFreqLabels[static_cast<size_t>(i)]->setBounds(col.removeFromBottom(18));
            bandSliders[static_cast<size_t>(i)]->setBounds(col);
        }
    } else if (activeTab == 1) {
        auto compTop = content.removeFromTop(36);
        compEnableBtn.setBounds(compTop.removeFromLeft(180));
        autoMakeupBtn.setBounds(compTop.removeFromLeft(160));

        content.removeFromTop(8);
        auto row1 = content.removeFromTop(155);
        const int w6 = row1.getWidth() / 6;
        auto placeKnob = [](juce::Rectangle<int> cell, juce::Label& l, juce::Slider& s) {
            l.setBounds(cell.removeFromTop(18));
            s.setBounds(cell.reduced(4));
        };
        placeKnob(row1.removeFromLeft(w6), threshLbl, threshSlider);
        placeKnob(row1.removeFromLeft(w6), ratioLbl, ratioSlider);
        placeKnob(row1.removeFromLeft(w6), attackLbl, attackSlider);
        placeKnob(row1.removeFromLeft(w6), releaseLbl, releaseSlider);
        placeKnob(row1.removeFromLeft(w6), kneeLbl, kneeSlider);
        placeKnob(row1, makeupLbl, makeupSlider);

        content.removeFromTop(18);
        auto row2 = content.removeFromTop(165);
        const int w5 = row2.getWidth() / 5;
        placeKnob(row2.removeFromLeft(w5), clarityLbl, claritySlider);
        placeKnob(row2.removeFromLeft(w5), virtualizerLbl, virtualizerSlider);
        placeKnob(row2.removeFromLeft(w5), surroundLbl, surroundSlider);
        placeKnob(row2.removeFromLeft(w5), driveLbl, driveSlider);
        placeKnob(row2, ceilingLbl, ceilingSlider);
    } else if (activeTab == 2) {
        auto rightPanel = content.withTrimmedLeft(content.getWidth() / 2 + 12).reduced(8);
        auto topCtrl = rightPanel.removeFromTop(38);
        rotEnableBtn.setBounds(topCtrl.removeFromLeft(200));
        rotDirBox.setBounds(topCtrl.reduced(4, 2));

        rightPanel.removeFromTop(20);
        auto knobArea = rightPanel.removeFromTop(175);
        const int w3 = knobArea.getWidth() / 3;
        auto placeKnob = [](juce::Rectangle<int> cell, juce::Label& l, juce::Slider& s) {
            l.setBounds(cell.removeFromTop(18));
            s.setBounds(cell.reduced(4));
        };
        placeKnob(knobArea.removeFromLeft(w3), rotSpeedLbl, rotSpeedSlider);
        placeKnob(knobArea.removeFromLeft(w3), rotDepthLbl, rotDepthSlider);
        placeKnob(knobArea, rotWidthLbl, rotWidthSlider);
    }

    savePresetOverlay.setBounds(getLocalBounds());
    jsonBridgeOverlay.setBounds(getLocalBounds());
}
