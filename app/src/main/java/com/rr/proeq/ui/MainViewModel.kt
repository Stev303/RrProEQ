package com.rr.proeq.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rr.proeq.audio.AudioEngineService
import com.rr.proeq.audio.AudioEngineUiState
import com.rr.proeq.BuildConfig
import com.rr.proeq.assistant.AiMusicAssistantEngine
import com.rr.proeq.assistant.AssistantApiClient
import com.rr.proeq.assistant.AssistantAudioAnalysis
import com.rr.proeq.assistant.MusicAssistantProposal
import com.rr.proeq.data.FactoryPresets
import com.rr.proeq.data.PresetRepository
import com.rr.proeq.model.CompressorState
import com.rr.proeq.model.EqBandState
import com.rr.proeq.model.MasterKnobsState
import com.rr.proeq.model.PresetCategory
import com.rr.proeq.model.Rotation360State
import com.rr.proeq.model.RrProEqPreset
import com.rr.proeq.preset.GeminiPresetParser
import com.rr.proeq.security.TrialLicenseManager
import com.rr.proeq.security.TrialLicenseUiState
import com.rr.proeq.modules.ProModulesViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PresetRepository.getInstance(application)
    private val licenseManager = TrialLicenseManager.getInstance(application)
    private var assistantUndoPreset: RrProEqPreset? = null

    val proModulesViewModel = ProModulesViewModel()

    val engineUiState: StateFlow<AudioEngineUiState> = AudioEngineService.uiState

    val factoryPresets: List<RrProEqPreset> = FactoryPresets.getAll()

    val customPresets: StateFlow<List<RrProEqPreset>> = repository.customPresetsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun refreshTrialStatus() {
        AudioEngineService.getInstance()?.refreshLicenseNow()
    }

    fun activateLicenseKey(rawKey: String): Result<TrialLicenseUiState> {
        val service = AudioEngineService.getInstance()
        val result = if (service != null) {
            service.activateLicenseKey(rawKey)
        } else {
            licenseManager.activateWithKey(rawKey)
        }
        result.onSuccess {
            showToast("PRO Lifetime berhasil diaktifkan!")
        }
        return result
    }

    fun togglePower(enabled: Boolean) {
        AudioEngineService.getInstance()?.togglePower(enabled)
    }

    fun updateBand(band: EqBandState) {
        AudioEngineService.getInstance()?.updateSingleBand(band)
    }

    fun updateCompressor(compressor: CompressorState) {
        AudioEngineService.getInstance()?.updateCompressor(compressor)
    }

    fun updateKnobs(knobs: MasterKnobsState) {
        AudioEngineService.getInstance()?.updateKnobs(knobs)
    }

    fun updateRotation360(rotation360: Rotation360State) {
        AudioEngineService.getInstance()?.updateRotation360(rotation360)
    }

    fun resetFlat() {
        AudioEngineService.getInstance()?.resetFlat()
        proModulesViewModel.restoreJson(com.rr.proeq.modules.ProModulesState().toJson())
        AudioEngineService.getInstance()?.let { proModulesViewModel.syncWithAdapter(it) }
        showToast("EQ dan Pro Modules dikembalikan ke Flat Studio")
    }

    fun loadPreset(preset: RrProEqPreset) {
        AudioEngineService.getInstance()?.applyPreset(preset)
        proModulesViewModel.restoreJson(preset.proModulesJson ?: com.rr.proeq.modules.ProModulesState().toJson())
        AudioEngineService.getInstance()?.let { proModulesViewModel.syncWithAdapter(it) }
        showToast("Preset dimuat: ${preset.name}")
    }

    fun saveAsNewPreset(name: String) {
        val state = engineUiState.value
        val category = if (state.activePresetCategory == PresetCategory.GEMINI_AI) {
            PresetCategory.GEMINI_AI
        } else {
            PresetCategory.USER
        }
        val toSave = RrProEqPreset(
            name = name,
            category = category,
            bands = state.bands,
            compressor = state.compressor,
            knobs = state.knobs,
            rotation360 = state.rotation360,
            proModulesJson = proModulesViewModel.exportJson()
        )
        viewModelScope.launch {
            val saved = repository.saveNewPreset(toSave)
            AudioEngineService.getInstance()?.markPresetSaved(saved)
            showToast("Preset '${saved.name}' tersimpan")
        }
    }

    fun overwriteCurrentPreset(name: String) {
        val state = engineUiState.value
        val toUpdate = RrProEqPreset(
            id = state.activePresetId,
            name = name,
            category = state.activePresetCategory,
            bands = state.bands,
            compressor = state.compressor,
            knobs = state.knobs,
            rotation360 = state.rotation360,
            proModulesJson = proModulesViewModel.exportJson()
        )
        viewModelScope.launch {
            val updated = repository.overwritePreset(toUpdate)
            AudioEngineService.getInstance()?.markPresetSaved(updated)
            showToast("Preset '${updated.name}' diperbarui")
        }
    }


    suspend fun proposeMusicAssistant(
        command: String,
        current: RrProEqPreset,
        analysis: AssistantAudioAnalysis
    ): MusicAssistantProposal = withContext(Dispatchers.IO) {
        val online = runCatching {
            AssistantApiClient.propose(BuildConfig.AI_ASSISTANT_API_URL, command, current, analysis)
        }.getOrNull()
        online ?: AiMusicAssistantEngine.propose(
            command,
            current,
            analysis.spectrum31,
            analysis.peakDbfs,
            analysis.rmsDbfs,
            analysis.spectralCentroidHz
        ).let { fallback ->
            fallback.copy(
                reply = "Mode lokal (backend AI online belum tersambung): ${fallback.reply}",
                spectrumSummary = "${fallback.spectrumSummary} Perintah bahasa bebas online aktif setelah URL Cloud Run dipasang."
            )
        }
    }

    private fun assistantSnapshot(): RrProEqPreset {
        val current = engineUiState.value
        return RrProEqPreset(
            id = current.activePresetId,
            name = current.activePresetName,
            category = current.activePresetCategory,
            bands = current.bands,
            compressor = current.compressor,
            knobs = current.knobs,
            rotation360 = current.rotation360,
            proModulesJson = proModulesViewModel.exportJson()
        )
    }

    private fun applyAssistantPresetState(preset: RrProEqPreset) {
        AudioEngineService.getInstance()?.applyPreset(preset)
        proModulesViewModel.restoreJson(preset.proModulesJson ?: com.rr.proeq.modules.ProModulesState().toJson())
        AudioEngineService.getInstance()?.let { proModulesViewModel.syncWithAdapter(it) }
    }

    fun previewAssistantPreset(preset: RrProEqPreset) {
        if (assistantUndoPreset == null) assistantUndoPreset = assistantSnapshot()
        applyAssistantPresetState(preset)
        showToast("Preview AI aktif — gunakan Undo semua untuk memulihkan")
    }

    fun applyAssistantPreset(preset: RrProEqPreset) {
        if (assistantUndoPreset == null) assistantUndoPreset = assistantSnapshot()
        applyAssistantPresetState(preset)
        showToast("Koreksi AI diterapkan. Undo semua masih tersedia.")
    }

    fun undoAssistantChanges() {
        val before = assistantUndoPreset ?: run {
            showToast("Belum ada perubahan assistant untuk di-undo")
            return
        }
        applyAssistantPresetState(before)
        assistantUndoPreset = null
        showToast("Semua perubahan AI dikembalikan")
    }

    fun saveAssistantPreset(preset: RrProEqPreset) {
        if (assistantUndoPreset == null) assistantUndoPreset = assistantSnapshot()
        applyAssistantPresetState(preset)
        val savedState = preset.copy(
            id = 0L,
            name = preset.name.ifBlank { "AI Music Assistant" },
            category = PresetCategory.USER,
            proModulesJson = proModulesViewModel.exportJson()
        )
        viewModelScope.launch {
            val saved = repository.saveNewPreset(savedState)
            AudioEngineService.getInstance()?.markPresetSaved(saved)
            showToast("Preset AI '${saved.name}' tersimpan")
        }
    }

    fun applyAndOptionallySaveAiPreset(preset: RrProEqPreset, saveToDb: Boolean) {
        AudioEngineService.getInstance()?.applyPreset(preset)
        if (saveToDb) {
            viewModelScope.launch {
                val saved = repository.saveNewPreset(preset.copy(
                    category = PresetCategory.GEMINI_AI,
                    proModulesJson = proModulesViewModel.exportJson()
                ))
                AudioEngineService.getInstance()?.markPresetSaved(saved)
                showToast("Preset Gemini AI '${saved.name}' dimuat & disimpan")
            }
        } else {
            showToast("Preset Gemini AI '${preset.name}' diterapkan")
        }
    }

    fun duplicatePreset(preset: RrProEqPreset) {
        viewModelScope.launch {
            val copy = preset.copy(
                id = 0L,
                name = "${preset.name} (Copy)",
                category = PresetCategory.USER
            )
            repository.saveNewPreset(copy)
            showToast("Preset digandakan: ${copy.name}")
        }
    }

    fun renamePreset(id: Long, newName: String) {
        viewModelScope.launch {
            repository.renamePreset(id, newName)
            if (engineUiState.value.activePresetId == id) {
                val current = engineUiState.value
                AudioEngineService.getInstance()?.markPresetSaved(
                    RrProEqPreset(
                        id = id,
                        name = newName,
                        category = current.activePresetCategory,
                        bands = current.bands,
                        compressor = current.compressor,
                        knobs = current.knobs,
                        rotation360 = current.rotation360,
                        proModulesJson = proModulesViewModel.exportJson()
                    )
                )
            }
            showToast("Nama preset diubah menjadi '$newName'")
        }
    }

    fun deletePreset(id: Long) {
        viewModelScope.launch {
            repository.deletePreset(id)
            showToast("Preset dihapus")
        }
    }

    fun deleteMultiplePresets(ids: List<Long>) {
        viewModelScope.launch {
            repository.deletePresets(ids)
            showToast("${ids.size} preset dihapus")
        }
    }

    fun importPresetJsonFromClipboard() {
        val raw = readFromClipboard()
        if (raw.isBlank()) {
            showToast("Clipboard kosong. Salin JSON preset terlebih dahulu.")
            return
        }
        val parsed = GeminiPresetParser.parseFromGeminiResponse(raw)
        parsed.onSuccess { preset ->
            applyAndOptionallySaveAiPreset(preset, saveToDb = true)
            showToast("Preset '${preset.name}' berhasil diimpor")
        }.onFailure {
            showToast("JSON preset tidak valid atau tidak dikenali")
        }
    }

    fun exportPresetJsonToClipboard(preset: RrProEqPreset) {
        val json = GeminiPresetParser.exportPresetToJson(preset)
        copyToClipboard("Rr Pro EQ Preset", json)
        showToast("JSON preset '${preset.name}' disalin ke clipboard")
    }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        showToast("$label disalin")
    }

    fun readFromClipboard(): String {
        val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip ?: return ""
        if (clip.itemCount == 0) return ""
        return clip.getItemAt(0).coerceToText(getApplication()).toString()
    }

    private fun showToast(message: String) {
        Toast.makeText(getApplication(), message, Toast.LENGTH_SHORT).show()
    }
}