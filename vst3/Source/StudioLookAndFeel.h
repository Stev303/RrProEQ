#pragma once

#include <juce_gui_basics/juce_gui_basics.h>

namespace rr {

class RrStudioLookAndFeel : public juce::LookAndFeel_V4 {
public:
    RrStudioLookAndFeel() {
        setColour(juce::ResizableWindow::backgroundColourId, juce::Colour(0xFF0E1014));
        setColour(juce::ComboBox::backgroundColourId, juce::Colour(0xFF1A1E26));
        setColour(juce::ComboBox::textColourId, juce::Colour(0xFFF1F5F9));
        setColour(juce::ComboBox::outlineColourId, juce::Colour(0xFF3E4652));
        setColour(juce::PopupMenu::backgroundColourId, juce::Colour(0xFF14181F));
        setColour(juce::PopupMenu::textColourId, juce::Colour(0xFFF1F5F9));
        setColour(juce::PopupMenu::highlightedBackgroundColourId, juce::Colour(0xFF00E5FF).withAlpha(0.22f));
        setColour(juce::TextButton::buttonColourId, juce::Colour(0xFF1F242D));
        setColour(juce::TextButton::buttonOnColourId, juce::Colour(0xFF00E5FF).withAlpha(0.25f));
        setColour(juce::TextButton::textColourOffId, juce::Colour(0xFFCBD5E1));
        setColour(juce::TextButton::textColourOnId, juce::Colour(0xFF00E5FF));
    }

    void drawRotarySlider(juce::Graphics& g, int x, int y, int width, int height,
                          float sliderPos, const float rotaryStartAngle,
                          const float rotaryEndAngle, juce::Slider& slider) override {
        const auto bounds = juce::Rectangle<float>(static_cast<float>(x), static_cast<float>(y),
                                                   static_cast<float>(width), static_cast<float>(height)).reduced(4.0f);
        const float radius = juce::jmin(bounds.getWidth(), bounds.getHeight()) * 0.5f;
        const auto centre = bounds.getCentre();
        const float toAngle = rotaryStartAngle + sliderPos * (rotaryEndAngle - rotaryStartAngle);

        // Outer track
        juce::Path trackArc;
        trackArc.addCentredArc(centre.x, centre.y, radius - 2.0f, radius - 2.0f, 0.0f, rotaryStartAngle, rotaryEndAngle, true);
        g.setColour(juce::Colour(0xFF282E38));
        g.strokePath(trackArc, juce::PathStrokeType(3.0f, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));

        // Active glowing arc
        const auto accent = slider.findColour(juce::Slider::rotarySliderFillColourId);
        juce::Path valueArc;
        valueArc.addCentredArc(centre.x, centre.y, radius - 2.0f, radius - 2.0f, 0.0f, rotaryStartAngle, toAngle, true);
        g.setColour(accent);
        g.strokePath(valueArc, juce::PathStrokeType(3.2f, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));

        // Brushed metallic knob cap
        const float capR = radius * 0.72f;
        juce::ColourGradient metalGrad(
            juce::Colour(0xFF525B69), centre.x - capR * 0.3f, centre.y - capR * 0.3f,
            juce::Colour(0xFF14181F), centre.x + capR * 0.6f, centre.y + capR * 0.6f, true
        );
        g.setGradientFill(metalGrad);
        g.fillEllipse(centre.x - capR, centre.y - capR, capR * 2.0f, capR * 2.0f);

        g.setColour(juce::Colour(0xFF7B8594).withAlpha(0.55f));
        g.drawEllipse(centre.x - capR, centre.y - capR, capR * 2.0f, capR * 2.0f, 1.2f);

        // Indicator needle
        juce::Path pointer;
        pointer.addRoundedRectangle(-1.6f, -capR + 3.0f, 3.2f, capR * 0.52f, 1.5f);
        pointer.applyTransform(juce::AffineTransform::rotation(toAngle).translated(centre.x, centre.y));
        g.setColour(juce::Colours::white);
        g.fillPath(pointer);
    }

    void drawLinearSlider(juce::Graphics& g, int x, int y, int width, int height,
                          float sliderPos, float /*minSliderPos*/, float /*maxSliderPos*/,
                          const juce::Slider::SliderStyle style, juce::Slider& slider) override {
        const auto accent = slider.findColour(juce::Slider::thumbColourId);
        if (style == juce::Slider::LinearVertical) {
            const float trackX = x + width * 0.5f;
            g.setColour(juce::Colour(0xFF181C24));
            g.fillRoundedRectangle(trackX - 2.5f, static_cast<float>(y + 6), 5.0f, static_cast<float>(height - 12), 2.5f);

            const float zeroY = y + height * 0.5f;
            const float topFill = juce::jmin(zeroY, sliderPos);
            const float botFill = juce::jmax(zeroY, sliderPos);
            g.setColour(accent.withAlpha(0.75f));
            g.fillRoundedRectangle(trackX - 2.0f, topFill, 4.0f, juce::jmax(2.0f, botFill - topFill), 2.0f);

            // Metallic fader cap
            const float capW = juce::jmin(24.0f, static_cast<float>(width - 4));
            const float capH = 14.0f;
            juce::Rectangle<float> capRect(trackX - capW * 0.5f, sliderPos - capH * 0.5f, capW, capH);
            juce::ColourGradient capGrad(juce::Colour(0xFF646E7D), capRect.getX(), capRect.getY(),
                                         juce::Colour(0xFF232832), capRect.getX(), capRect.getBottom(), false);
            g.setGradientFill(capGrad);
            g.fillRoundedRectangle(capRect, 3.0f);
            g.setColour(juce::Colours::white.withAlpha(0.75f));
            g.drawLine(capRect.getX() + 3.0f, sliderPos, capRect.getRight() - 3.0f, sliderPos, 1.4f);
        } else {
            const float trackY = y + height * 0.5f;
            g.setColour(juce::Colour(0xFF181C24));
            g.fillRoundedRectangle(static_cast<float>(x + 4), trackY - 3.0f, static_cast<float>(width - 8), 6.0f, 3.0f);

            g.setColour(accent);
            g.fillRoundedRectangle(static_cast<float>(x + 4), trackY - 3.0f, juce::jmax(0.0f, sliderPos - (x + 4)), 6.0f, 3.0f);

            g.setColour(juce::Colour(0xFFE2E8F0));
            g.fillRoundedRectangle(sliderPos - 5.0f, trackY - 8.0f, 10.0f, 16.0f, 3.0f);
        }
    }
};

} // namespace rr
