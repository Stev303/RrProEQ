package com.rr.proeq.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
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
    val activePresetId: Long = 0L,
    val activePresetName: String = "Flat Studio (Reference)",
    val activePresetCategory: PresetCategory = PresetCategory.FACTORY,
    val isPresetModified: Boolean = false,
    val bands: List<EqBandState> = Iso31Bands.createDefaultBands(),
    val compressor: CompressorState = CompressorState(),
    val knobs: MasterKnobsState = MasterKnobsState(),
    val rotation360: Rotation360State = Rotation360State(),
    val currentRotationAngleDeg: Float = 0f,
    val currentPanBalance: Float = 0f, // -1f (Left) to +1f (Right)
    val spectrumMagnitudes: List<Float> = List(31) { 0f },
    val outputLevel: Float = 0f,
    val estimatedGainReductionDb: Float = 0f
)

class AudioEngineService : Service() {

    companion object {
        private const val CHANNEL_ID = "rr_pro_eq_engine_channel"
        private const val NOTIFICATION_ID = 3101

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
    private var oscillatorPhaseRad: Double = 0.0

    private val dynamicsController = DynamicsController()
    private val spatialManager = SpatialEffectsManager()
    private lateinit var spectrumManager: SpectrumAnalyzerManager
    private lateinit var repository: PresetRepository

    override fun onCreate() {
        super.onCreate()
        instance = this
        repository = PresetRepository.getInstance(applicationContext)

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())

        spectrumManager = SpectrumAnalyzerManager { bands31, level ->
            val currentState = _uiState.value
            val grDb = computeEstimatedGainReduction(level, currentState.compressor, currentState.isPoweredOn)
            _uiState.update {
                it.copy(
                    spectrumMagnitudes = if (it.isPoweredOn) bands31.toList() else List(31) { 0f },
                    outputLevel = if (it.isPoweredOn) level else 0f,
                    estimatedGainReductionDb = grDb
                )
            }
        }

        val attached = dynamicsController.attachToSession(0)
        spatialManager.attachToSession(0)
        spectrumManager.start(0)

        _uiState.update { it.copy(isEngineAttached = attached) }

        repository.loadLastSession()?.let { savedPreset ->
            applyPreset(savedPreset, persistAsLastSession = false)
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    fun restartVisualizer() {
        spectrumManager.start(0)
    }

    fun togglePower(enabled: Boolean) {
        dynamicsController.setEngineEnabled(enabled)
        spatialManager.setEngineEnabled(enabled)
        _uiState.update { it.copy(isPoweredOn = enabled) }
        syncRotationEngine()
    }

    fun updateSingleBand(updatedBand: EqBandState) {
        val newBands = _uiState.value.bands.map {
            if (it.index == updatedBand.index) updatedBand else it
        }
        dynamicsController.applyAllBands(newBands)
        _uiState.update { it.copy(bands = newBands, isPresetModified = true) }
        persistCurrentState()
    }

    fun updateCompressor(newCompressor: CompressorState) {
        dynamicsController.applyCompressor(newCompressor)
        _uiState.update { it.copy(compressor = newCompressor, isPresetModified = true) }
        persistCurrentState()
    }

    fun updateKnobs(newKnobs: MasterKnobsState) {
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
        _uiState.update { it.copy(rotation360 = newRotation, isPresetModified = true) }
        syncRotationEngine()
        persistCurrentState()
    }

    private fun syncRotationEngine() {
        val state = _uiState.value
        val shouldRun = state.isPoweredOn && state.rotation360.enabled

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

                val currentRot = _uiState.value.rotation360
                if (!currentRot.enabled || !_uiState.value.isPoweredOn) break

                val omega = 2.0 * PI * currentRot.speedHz.coerceIn(0.05f, 2.0f)
                oscillatorPhaseRad = (oscillatorPhaseRad + omega * dtSec) % (2.0 * PI)

                val angleRad: Double = when (currentRot.direction) {
                    RotationDirection.CLOCKWISE -> oscillatorPhaseRad
                    RotationDirection.COUNTER_CLOCKWISE -> (2.0 * PI - oscillatorPhaseRad) % (2.0 * PI)
                    RotationDirection.PING_PONG -> sin(oscillatorPhaseRad) * (PI / 2.0)
                }

                val depth = (currentRot.depthPercent.coerceIn(0f, 100f)) / 100f
                // 0 rad = Front (0 deg), +PI/2 = Right (90 deg), PI = Rear (180 deg), 3PI/2 = Left (270 deg)
                val pan = (sin(angleRad).toFloat() * depth).coerceIn(-1f, 1f)
                val frontBack = cos(angleRad).toFloat() // +1 Front, -1 Rear
                val rearProximity = if (frontBack < 0f) (-frontBack * depth).coerceIn(0f, 1f) else 0f

                // Smooth constant-power azimuth attenuation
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

                delay(25L) // ~40 fps ultra-smooth LFO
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
        syncRotationEngine()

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
                rotation360 = state.rotation360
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
        rotationJob?.cancel()
        serviceScope.cancel()
        spectrumManager.stop()
        dynamicsController.release()
        spatialManager.release()
        instance = null
        super.onDestroy()
    }
}
