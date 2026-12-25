package com.rr.proeq.modules

import org.json.JSONObject

/**
 * Kontrak adapter tipis antara 6 Modul Lanjutan RrProEQ dan MainViewModel / DSP engine
 * yang sudah ada di repo Stev303/RrProEQ (tanpa menimpa file inti).
 */
interface ProModulesDspAdapter {
    /** Kembalikan nilai gain 31-band ISO dasar saat ini (sebelum offset 6 modul). */
    fun getBase31BandEqDb(): Map<Float, Float>

    /**
     * Terapkan offset gain per band dari ke-6 modul (jumlahkan dengan baseEqDb pada
     * DynamicsProcessing / fallback Equalizer) beserta petunjuk MBC/limiter Android 9+.
     */
    fun onApplyProModules(offsetsDb: Map<Float, Float>, dynamicsHint: DynamicsHint)

    /** Persist the full UI state with the current audio session/preset. */
    fun onProModulesStateChanged(stateJson: String) {}

    /** Opsional: simpan konfigurasi ke-6 modul sebagai bagian dari preset JSON lokal. */
    fun onExportPresetJson(presetName: String, json: String) {}
}

/**
 * Helper sinkronisasi dengan Gemini AI Preset Bridge (khusus RrProEQ Android).
 * Berjalan lokal bersama preset teks/JSON Android.
 */
object ProModulesGeminiHelper {

    /** Tambahkan potongan ini ke prompt teks Gemini AI Preset Bridge yang sudah ada. */
    fun promptSchemaAddon(): String = """
        Sertakan juga blok opsional "pro_modules" di JSON preset RrProEQ Android:
        "pro_modules": {
          "bass_enhancement": { "enabled": true, "amount": 25, "focus_hz": 63, "tight_sub_guard": true },
          "analog_warmth": { "enabled": true, "amount": 22, "character": "tape" },
          "harmonic_generator": { "enabled": true, "amount": 18, "focus_hz": 3200, "odd_even_mix": 35 },
          "punch_control": { "enabled": true, "amount": 28, "attack_ms": 18, "release_ms": 110, "mode": "tight" },
          "de_esser": { "enabled": true, "amount": 30, "frequency_hz": 6300, "width": "narrow" },
          "frequency_masking_assistant": { "enabled": true, "sensitivity": 55, "max_cut_db": 4.5, "protect_vocals": true }
        }
        Rentang aman: amount/sensitivity/odd_even_mix [0..100], focus_hz bass [35..120],
        focus_hz harmonic [1200..10000], de_esser frequency_hz [4000..9000],
        character ["tape"|"tube"|"transformer"], mode ["tight"|"snap"|"glue"], width ["narrow"|"wide"].
    """.trimIndent()

    /** Gabungkan state 6 modul ke dalam JSON preset lokal yang sudah ada tanpa menghapus field lain. */
    fun mergeIntoPresetJson(existingPresetJson: String, state: ProModulesState): String {
        val root = JSONObject(existingPresetJson)
        root.put("pro_modules", state.toJsonObject())
        return root.toString(2)
    }
}
