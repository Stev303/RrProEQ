package com.rr.proeq.data

import android.content.Context
import com.google.gson.Gson
import com.rr.proeq.model.CompressorState
import com.rr.proeq.model.EqBandState
import com.rr.proeq.model.Iso31Bands
import com.rr.proeq.model.MasterKnobsState
import com.rr.proeq.model.PresetCategory
import com.rr.proeq.model.Rotation360State
import com.rr.proeq.model.RrProEqPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class PresetRepository private constructor(context: Context) {

    companion object {
        private const val PREFS_NAME = "rr_pro_eq_session_prefs"
        private const val KEY_LAST_SESSION = "last_active_preset_json"

        @Volatile
        private var INSTANCE: PresetRepository? = null

        fun getInstance(context: Context): PresetRepository {
            return INSTANCE ?: synchronized(this) {
                val instance = PresetRepository(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }

    private val dbHelper = PresetDatabaseHelper.getInstance(context)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    private val _customPresetsFlow = MutableStateFlow<List<RrProEqPreset>>(emptyList())
    val customPresetsFlow: Flow<List<RrProEqPreset>> = _customPresetsFlow.asStateFlow()

    init {
        refreshFromDatabase()
    }

    private fun sanitizeDecodedPreset(decoded: RrProEqPreset): RrProEqPreset {
        val safeBands = (decoded.bands as List<EqBandState>?) ?: Iso31Bands.createDefaultBands()
        val safeComp = (decoded.compressor as CompressorState?) ?: CompressorState()
        val safeKnobs = (decoded.knobs as MasterKnobsState?) ?: MasterKnobsState()
        val safeRot = (decoded.rotation360 as Rotation360State?) ?: Rotation360State()
        return decoded.copy(
            bands = safeBands,
            compressor = safeComp,
            knobs = safeKnobs,
            rotation360 = safeRot
        )
    }

    private fun refreshFromDatabase() {
        val entities = dbHelper.getAllPresets()
        _customPresetsFlow.value = entities.mapNotNull { entity ->
            try {
                val decoded = sanitizeDecodedPreset(gson.fromJson(entity.payloadJson, RrProEqPreset::class.java))
                decoded.copy(
                    id = entity.id,
                    name = entity.name,
                    category = runCatching { PresetCategory.valueOf(entity.category) }.getOrDefault(PresetCategory.USER),
                    createdAt = entity.createdAt
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun saveNewPreset(preset: RrProEqPreset): RrProEqPreset = withContext(Dispatchers.IO) {
        val cleanCategory = if (preset.category == PresetCategory.FACTORY) PresetCategory.USER else preset.category
        val now = System.currentTimeMillis()
        val toSerialize = sanitizeDecodedPreset(preset).copy(id = 0L, category = cleanCategory, createdAt = now)
        val entity = PresetEntity(
            name = toSerialize.name.trim(),
            category = cleanCategory.name,
            payloadJson = gson.toJson(toSerialize),
            createdAt = now
        )
        val newId = dbHelper.insertPreset(entity)
        refreshFromDatabase()
        toSerialize.copy(id = newId)
    }

    suspend fun overwritePreset(preset: RrProEqPreset): RrProEqPreset = withContext(Dispatchers.IO) {
        if (preset.id <= 0L || preset.category == PresetCategory.FACTORY) {
            return@withContext saveNewPreset(preset)
        }
        val updated = sanitizeDecodedPreset(preset).copy(createdAt = System.currentTimeMillis())
        val entity = PresetEntity(
            id = updated.id,
            name = updated.name.trim(),
            category = updated.category.name,
            payloadJson = gson.toJson(updated),
            createdAt = updated.createdAt
        )
        dbHelper.updatePreset(entity)
        refreshFromDatabase()
        updated
    }

    suspend fun renamePreset(id: Long, newName: String) = withContext(Dispatchers.IO) {
        if (id > 0L && newName.isNotBlank()) {
            dbHelper.renamePreset(id, newName.trim())
            refreshFromDatabase()
        }
    }

    suspend fun deletePreset(id: Long) = withContext(Dispatchers.IO) {
        if (id > 0L) {
            dbHelper.deletePresetById(id)
            refreshFromDatabase()
        }
    }

    suspend fun deletePresets(ids: List<Long>) = withContext(Dispatchers.IO) {
        val validIds = ids.filter { it > 0L }
        if (validIds.isNotEmpty()) {
            dbHelper.deletePresetsByIds(validIds)
            refreshFromDatabase()
        }
    }

    fun saveLastSession(preset: RrProEqPreset) {
        try {
            prefs.edit().putString(KEY_LAST_SESSION, gson.toJson(sanitizeDecodedPreset(preset))).apply()
        } catch (_: Exception) {}
    }

    fun loadLastSession(): RrProEqPreset? {
        return try {
            val json = prefs.getString(KEY_LAST_SESSION, null) ?: return null
            sanitizeDecodedPreset(gson.fromJson(json, RrProEqPreset::class.java))
        } catch (_: Exception) {
            null
        }
    }
}
