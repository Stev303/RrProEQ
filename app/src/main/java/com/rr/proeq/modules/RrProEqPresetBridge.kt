package com.rr.proeq.modules

import org.json.JSONObject

/**
 * Helper jembatan untuk menyatukan 6 Modul DSP Lanjutan ke alur preset RrProEQ Android
 * (kompatibel dengan GeminiPresetParser & DynamicsController di v34, tanpa VST).
 */
object RrProEqPresetBridge {

    fun mergeIntoPresetJson(basePresetJson: String, state: ProModulesState): String {
        val root = JSONObject(basePresetJson)
        root.put("pro_modules", state.toJsonObject())
        root.put("module_version", "v35-pro-modules")
        return root.toString(2)
    }

    fun extractModulesState(presetJson: String, fallback: ProModulesState = ProModulesState()): ProModulesState {
        return runCatching { ProModulesState.fromJson(presetJson, fallback) }.getOrDefault(fallback)
    }

    fun buildPromptSchemaInstruction(): String =
        ProModulesGeminiHelper.promptSchemaAddon()
}
