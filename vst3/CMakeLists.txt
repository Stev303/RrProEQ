cmake_minimum_required(VERSION 3.22)

project(RrProEQ VERSION 2.4.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_MSVC_RUNTIME_LIBRARY "MultiThreaded$<$<CONFIG:Debug>:Debug>")

include(FetchContent)
FetchContent_Declare(
    JUCE
    GIT_REPOSITORY https://github.com/juce-framework/JUCE.git
    GIT_TAG 8.0.4
    GIT_SHALLOW TRUE
)
FetchContent_MakeAvailable(JUCE)

juce_add_binary_data(RrProEQAssets
    SOURCES
        Assets/rr_logo_full.png
)

juce_add_plugin(RrProEQ
    COMPANY_NAME "Rr Audio Studio"
    COMPANY_WEBSITE "https://github.com/Stev303/RrProEQ"
    IS_SYNTH FALSE
    NEEDS_MIDI_INPUT FALSE
    NEEDS_MIDI_OUTPUT FALSE
    IS_MIDI_EFFECT FALSE
    EDITOR_WANTS_KEYBOARD_FOCUS FALSE
    COPY_PLUGIN_AFTER_BUILD FALSE
    PLUGIN_MANUFACTURER_CODE RrAu
    PLUGIN_CODE RrEq
    FORMATS VST3 Standalone
    PRODUCT_NAME "Rr Pro EQ"
    BUNDLE_ID "com.rr.proeq.vst3"
    VST3_CATEGORIES "Fx|EQ|Dynamics|Spatial"
)

target_sources(RrProEQ
    PRIVATE
        Source/PluginProcessor.h
        Source/PluginProcessor.cpp
        Source/PluginEditor.h
        Source/PluginEditor.cpp
        Source/DspEngine.h
        Source/PresetsAndJson.h
        Source/StudioLookAndFeel.h
)

target_compile_definitions(RrProEQ
    PUBLIC
        JUCE_WEB_BROWSER=0
        JUCE_USE_CURL=0
        JUCE_VST3_CAN_REPLACE_VST2=0
        JUCE_DISPLAY_SPLASH_SCREEN=0
)

target_link_libraries(RrProEQ
    PRIVATE
        RrProEQAssets
        juce::juce_audio_utils
        juce::juce_dsp
    PUBLIC
        juce::juce_recommended_config_flags
        juce::juce_recommended_lto_flags
        juce::juce_recommended_warning_flags
)
