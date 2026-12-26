package com.rr.proeq.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.rr.proeq.MainActivity
import com.rr.proeq.data.PresetRepository
import com.rr.proeq.model.CompressorState
import com.rr.proeq.model.EqBandState
import com.rr.proeq.model.Iso31Bands
import com.rr.proeq.model.MasterKnobsState
import com.rr.proeq.model.PresetCategory
import com.rr.proeq.model.Rotation360State
import com.rr.proeq.model.RotationDirection
import com.rr.proeq.model.RrProEqPreset
import com.rr.proeq.modules.DynamicsHint
import com.rr.proeq.modules.ProModulesDspAdapter
import com.rr.proeq.modules.ProModulesState
import com.rr.proeq.modules.ProModulesDspEngine
import com.rr.proeq.security.TrialLicenseManager
import com.rr.proeq.security.TrialLicenseUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class AudioEngineUiState(
    val isPoweredOn: Boolean = true,
    val isEngineAttached: Boolean = false,
    val isLegacyCompatMode: Boolean = false,
    val activePresetId: Long = 0L,
    val activePresetName: String = "Flat Studio (Reference)",
    val activePresetCategory: PresetCategory = PresetCategory.FACTORY,
    val isPresetModified: Boolean = false,
    val bands: List<EqBandState> = Iso31Bands.createDefaultBands(),
    val compressor: CompressorState = CompressorState(),
    val knobs: MasterKnobsState = MasterKnobsState(),
    val rotation360: Rotation360State = Rotation360State(),
    val currentRotationAngleDeg: Float = 0f,
    val currentPanBalance: Float = 0f,
    val spectrumMagnitudes: List<Float> = List(31) { 0f },
    val outputLevel: Float = 0f,
    val peakDbfs: Float = -100f,
    val rmsDbfs: Float = -100f,
    val spectralCentroidHz: Float = 0f,
    val estimatedGainReductionDb: Float = 0f,
    val trialState: TrialLicenseUiState = TrialLicenseUiState()
)

class AudioEngineService : Service(), ProModulesDspAdapter {

    companion object {
        const val CHANNEL_ID = "rr_pro_eq_engine_channel"
        const val NOTIFICATION_ID = 3101
        const val ACTION_TOGGLE_POWER = "com.rr.proeq.action.TOGGLE_POWER"
        const val ACTION_SET_POWER_ON = "com.rr.proeq.action.SET_POWER_ON"
        const val ACTION_SET_POWER_OFF = "com.rr.proeq.action.SET_POWER_OFF"
        const val ACTION_NEXT_PRESET = "com.rr.proeq.action.NEXT_PRESET" 

        private val _uiState = MutableStateFlow(AudioEngineUiState())
        val uiState: StateFlow<AudioEngineUiState> = _uiState.asStateFlow()

        private var instance: AudioEngineService? = null
        fun getInstance(): AudioEngineService? = instance
    }

    inner class LocalBinder : Binder() {
        fun getService(): AudioEngineService = this@AudioEngineService
    }

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var rotationJob: Job? = null
    private var licenseHeartbeatJob: Job? = null
    private var oscillatorPhaseRad: Double = 0.0
    private var cachedProModulesJson: String = ProModulesState().toJson()

    private val dynamicsController = DynamicsController()
    private val spatialManager = SpatialEffectsManager()
    private lateinit var spectrumManager: SpectrumAnalyzerManager
    private lateinit var repository: PresetRepository
    private lateinit var licenseManager: TrialLicenseManager

    override fun onCreate() {
        super.onCreate()
        instance = this
        repository = PresetRepository.getInstance(applicationContext)
        licenseManager = TrialLicenseManager.getInstance(applicationContext)

        val initialLicense = licenseManager.evaluateAndHeartbeat()
        _uiState.update { it.copy(trialState = initialLicense) }

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())

        spectrumManager = SpectrumAnalyzerManager { frame ->
            val currentState = _uiState.value
            val effectiveActive = currentState.isPoweredOn && currentState.trialState.hasFullAccess
            val grDb = computeEstimatedGainReduction(frame.outputLevel, currentState.compressor, effectiveActive)
            _uiState.update {
                it.copy(
                    spectrumMagnitudes = if (effectiveActive) frame.bands31.toList() else List(31) { 0f },
                    outputLevel = if (effectiveActive) frame.outputLevel else 0f,
                    peakDbfs = if (effectiveActive) frame.peakDbfs else -100f,
                    rmsDbfs = if (effectiveActive) frame.rmsDbfs else -100f,
                    spectralCentroidHz = if (effectiveActive) frame.spectralCentroidHz else 0f,
                    estimatedGainReductionDb = grDb
                )
            }
        }

        val attached = dynamicsController.attachToSession(0)
        spatialManager.attachToSession(0)
        spectrumManager.start(0)

        _uiState.update { it.copy(isEngineAttached = attached, isLegacyCompatMode = dynamicsController.isLegacyCompatMode) }

        repository.loadLastSession()?.let { savedPreset ->
            applyPreset(savedPreset, persistAsLastSession = false)
        }

        enforceLicenseState(initialLicense)
        startLicenseHeartbeat()
    }

    private fun startLicenseHeartbeat() {
        licenseHeartbeatJob?.cancel()
        licenseHeartbeatJob = serviceScope.launch {
            while (isActive) {
                delay(30_000L) // Heartbeat every 30s to prevent clock rollback & track uptime
                val latest = licenseManager.evaluateAndHeartbeat()
                _uiState.update { it.copy(trialState = latest) }
                enforceLicenseState(latest)
            }
        }
    }

    private fun enforceLicenseState(license: TrialLicenseUiState) {
        val allowed = _uiState.value.isPoweredOn && license.hasFullAccess
        dynamicsController.setEngineEnabled(allowed)
        spatialManager.setEngineEnabled(allowed)
        syncRotationEngine()
    }

    fun activateLicenseKey(rawKey: String): Result<TrialLicenseUiState> {
        val result = licenseManager.activateWithKey(rawKey)
        result.onSuccess { unlockedState ->
            _uiState.update { it.copy(trialState = unlockedState) }
            enforceLicenseState(unlockedState)
        }
        return result
    }

    fun refreshLicenseNow() {
        val latest = licenseManager.evaluateAndHeartbeat()
        _uiState.update { it.copy(trialState = latest) }
        enforceLicenseState(latest)
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_POWER -> togglePower(!_uiState.value.isPoweredOn)
            ACTION_SET_POWER_ON -> togglePower(true)
            ACTION_SET_POWER_OFF -> togglePower(false)
            ACTION_NEXT_PRESET -> cycleNextPreset()
        }
        RrProEqTileStateCache.sync(
            applicationContext,
            _uiState.value.isPoweredOn,
            _uiState.value.activePresetName
        )
        com.rr.proeq.ui.widget.RrProEqWidgetProvider.updateAllWidgets(applicationContext)
        return START_STICKY
    }

    fun cycleNextPreset() {
        val all: List<com.rr.proeq.model.RrProEqPreset> = com.rr.proeq.data.FactoryPresets.getAll()
        if (all.isEmpty()) return
        val currentId = _uiState.value.activePresetId
        val currentIdx = all.indexOfFirst { preset -> preset.id == currentId }
        val nextIdx = if (currentIdx < 0) 0 else (currentIdx + 1) % all.size
        val next = all[nextIdx]
        applyPreset(next)
        RrProEqTileStateCache.sync(
            applicationContext,
            _uiState.value.isPoweredOn,
            next.name
        )
        com.rr.proeq.ui.widget.RrProEqWidgetProvider.updateAllWidgets(applicationContext)
    }

    override fun getBase31BandEqDb(): Map<Float, Float> =
        _uiState.value.bands.associate { it.frequency to it.gainDb }

    override fun onApplyProModules(offsetsDb: Map<Float, Float>, dynamicsHint: DynamicsHint) {
        if (!_uiState.value.trialState.hasFullAccess) return
        dynamicsController.applyProModules(offsetsDb, dynamicsHint)
    }

    override fun onProModulesStateChanged(stateJson: String) {
        cachedProModulesJson = stateJson
        persistCurrentState()
    }

    fun restartVisualizer() {
        spectrumManager.start(0)
    }

    fun togglePower(enabled: Boolean) {
        val allowed = enabled && _uiState.value.trialState.hasFullAccess
        dynamicsController.setEngineEnabled(allowed)
        spatialManager.setEngineEnabled(allowed)
        _uiState.update { it.copy(isPoweredOn = enabled) }
        syncRotationEngine()
        RrProEqTileStateCache.sync(applicationContext, enabled, _uiState.value.activePresetName)
        com.rr.proeq.ui.widget.RrProEqWidgetProvider.updateAllWidgets(applicationContext)
    }

    fun updateSingleBand(updatedBand: EqBandState) {
        if (!_uiState.value.trialState.hasFullAccess) return
        val newBands = _uiState.value.bands.map {
            if (it.index == updatedBand.index) updatedBand else it
        }
        dynamicsController.applyAllBands(newBands)
        _uiState.update { it.copy(bands = newBands, isPresetModified = true) }
        persistCurrentState()
    }

    fun updateCompressor(newCompressor: CompressorState) {
        if (!_uiState.value.trialState.hasFullAccess) return
        dynamicsController.applyCompressor(newCompressor)
        _uiState.update { it.copy(compressor = newCompressor, isPresetModified = true) }
        persistCurrentState()
    }

    fun updateKnobs(newKnobs: MasterKnobsState) {
        if (!_uiState.value.trialState.hasFullAccess) return
        val old = _uiState.value.knobs
        if (old.clarity != newKnobs.clarity) {
            dynamicsController.applyClarity(newKnobs.clarity)
        }
        if (old.limiterCeilingDb != newKnobs.limiterCeilingDb || old.limiterDriveDb != newKnobs.limiterDriveDb) {
            dynamicsController.applyLimiter(newKnobs.limiterCeilingDb, newKnobs.limiterDriveDb)
        }
        if (old.virtualizer != newKnobs.virtualizer) {
            spatialManager.applyVirtualizer(newKnobs.virtualizer)
        }
        if (old.surround != newKnobs.surround) {
            spatialManager.applySurround(newKnobs.surround)
        }
        _uiState.update { it.copy(knobs = newKnobs, isPresetModified = true) }
        persistCurrentState()
    }

    fun updateRotation360(newRotation: Rotation360State) {
        if (!_uiState.value.trialState.hasFullAccess) return
        _uiState.update { it.copy(rotation360 = newRotation, isPresetModified = true) }
        syncRotationEngine()
        persistCurrentState()
    }

    private fun syncRotationEngine() {
        val state = _uiState.value
        val shouldRun = state.isPoweredOn && state.trialState.hasFullAccess && state.rotation360.enabled

        if (!shouldRun) {
            rotationJob?.cancel()
            rotationJob = null
            oscillatorPhaseRad = 0.0
            dynamicsController.resetSpatial360Cues()
            spatialManager.update360SpatialStage(active = false, surroundWidthPercent = 0f, rearProximity = 0f)
            _uiState.update {
                it.copy(
                    currentRotationAngleDeg = 0f,
                    currentPanBalance = 0f
                )
            }
            return
        }

        spatialManager.update360SpatialStage(
            active = true,
            surroundWidthPercent = state.rotation360.surroundWidthPercent,
            rearProximity = 0f
        )

        if (rotationJob?.isActive == true) return

        rotationJob = serviceScope.launch {
            var lastTimeNs = System.nanoTime()
            var frameCounter = 0

            while (isActive) {
                val nowNs = System.nanoTime()
                val dtSec = ((nowNs - lastTimeNs) / 1_000_000_000.0).coerceIn(0.001, 0.25)
                lastTimeNs = nowNs

                val currentState = _uiState.value
                val currentRot = currentState.rotation360
                if (!currentRot.enabled || !currentState.isPoweredOn || !currentState.trialState.hasFullAccess) break

                val omega = 2.0 * PI * currentRot.speedHz.coerceIn(0.05f, 2.0f)
                oscillatorPhaseRad = (oscillatorPhaseRad + omega * dtSec) % (2.0 * PI)

                val angleRad: Double = when (currentRot.direction) {
                    RotationDirection.CLOCKWISE -> oscillatorPhaseRad
                    RotationDirection.COUNTER_CLOCKWISE -> (2.0 * PI - oscillatorPhaseRad) % (2.0 * PI)
                    RotationDirection.PING_PONG -> sin(oscillatorPhaseRad) * (PI / 2.0)
                }

                val depth = (currentRot.depthPercent.coerceIn(0f, 100f)) / 100f
                val pan = (sin(angleRad).toFloat() * depth).coerceIn(-1f, 1f)
                val frontBack = cos(angleRad).toFloat()
                val rearProximity = if (frontBack < 0f) (-frontBack * depth).coerceIn(0f, 1f) else 0f

                val leftGainDb = if (pan > 0f) {
                    -14.5f * pan * pan
                } else {
                    1.5f * (-pan) * depth
                }
                val rightGainDb = if (pan < 0f) {
                    -14.5f * pan * pan
                } else {
                    1.5f * pan * depth
                }

                dynamicsController.applySpatial360Frame(
                    leftGainDb = leftGainDb,
                    rightGainDb = rightGainDb,
                    rearProximity = rearProximity
                )

                frameCounter++
                if (frameCounter % 4 == 0) {
                    spatialManager.update360SpatialStage(
                        active = true,
                        surroundWidthPercent = currentRot.surroundWidthPercent,
                        rearProximity = rearProximity
                    )
                }

                val normalizedDeg = (((Math.toDegrees(angleRad).toFloat()) % 360f) + 360f) % 360f
                _uiState.update {
                    it.copy(
                        currentRotationAngleDeg = normalizedDeg,
                        currentPanBalance = pan
                    )
                }

                delay(25L)
            }
        }
    }

    fun applyPreset(preset: RrProEqPreset, persistAsLastSession: Boolean = true) {
        val safeBands = (preset.bands as List<EqBandState>?) ?: Iso31Bands.createDefaultBands()
        val safeComp = (preset.compressor as CompressorState?) ?: CompressorState()
        val safeKnobs = (preset.knobs as MasterKnobsState?) ?: MasterKnobsState()
        val safeRot = (preset.rotation360 as Rotation360State?) ?: Rotation360State()

        dynamicsController.applyAllBands(safeBands)
        dynamicsController.applyCompressor(safeComp)
        dynamicsController.applyClarity(safeKnobs.clarity)
        dynamicsController.applyLimiter(safeKnobs.limiterCeilingDb, safeKnobs.limiterDriveDb)
        spatialManager.applyVirtualizer(safeKnobs.virtualizer)
        spatialManager.applySurround(safeKnobs.surround)

        cachedProModulesJson = preset.proModulesJson ?: ProModulesState().toJson()
        val moduleState = runCatching {
            ProModulesState.fromJson(cachedProModulesJson, ProModulesState())
        }.getOrDefault(ProModulesState())
        val baseEq = safeBands.associate { it.frequency to it.gainDb }
        dynamicsController.applyProModules(
            ProModulesDspEngine.computeEqOffsetsDb(moduleState, baseEq),
            ProModulesDspEngine.computeDynamicsHint(moduleState)
        )

        _uiState.update {
            it.copy(
                activePresetId = preset.id,
                activePresetName = preset.name,
                activePresetCategory = preset.category,
                isPresetModified = false,
                bands = safeBands,
                compressor = safeComp,
                knobs = safeKnobs,
                rotation360 = safeRot
            )
        }
        enforceLicenseState(_uiState.value.trialState)

        if (persistAsLastSession) {
            persistCurrentState()
        }
    }

    fun markPresetSaved(savedPreset: RrProEqPreset) {
        _uiState.update {
            it.copy(
                activePresetId = savedPreset.id,
                activePresetName = savedPreset.name,
                activePresetCategory = savedPreset.category,
                isPresetModified = false
            )
        }
        persistCurrentState()
    }

    fun resetFlat() {
        applyPreset(RrProEqPreset(id = -1L, name = "Flat Studio (Reference)", category = PresetCategory.FACTORY))
    }

    private fun persistCurrentState() {
        val state = _uiState.value
        repository.saveLastSession(
            RrProEqPreset(
                id = state.activePresetId,
                name = state.activePresetName,
                category = state.activePresetCategory,
                bands = state.bands,
                compressor = state.compressor,
                knobs = state.knobs,
                rotation360 = state.rotation360,
                proModulesJson = cachedProModulesJson
            )
        )
    }

    private fun computeEstimatedGainReduction(
        outputLevel: Float,
        comp: CompressorState,
        poweredOn: Boolean
    ): Float {
        if (!poweredOn || !comp.enabled || outputLevel <= 0.01f) return 0f
        val inputDb = -48f + (outputLevel * 48f)
        if (inputDb <= comp.thresholdDb) return 0f
        val overDb = inputDb - comp.thresholdDb
        val gr = overDb * (1f - (1f / comp.ratio.coerceAtLeast(1f)))
        return gr.coerceIn(0f, 24f)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Rr Pro EQ Audio Engine",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Menjaga pemrosesan audio 31-Band Pro EQ & 360° Audio tetap aktif"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Rr Pro EQ Aktif")
            .setContentText("31-Band Pro EQ, Dynamics & 360° Audio sedang memproses suara")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        licenseHeartbeatJob?.cancel()
        rotationJob?.cancel()
        serviceScope.cancel()
        spectrumManager.stop()
        dynamicsController.release()
        spatialManager.release()
        instance = null
        super.onDestroy()
    }
}