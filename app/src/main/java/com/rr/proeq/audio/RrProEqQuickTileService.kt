package com.rr.proeq.audio

import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.rr.proeq.ui.widget.RrProEqWidgetProvider

object RrProEqTileStateCache {
    private const val PREFS_NAME = "rr_proeq_tile_prefs"
    private const val KEY_POWERED_ON = "powered_on"
    private const val KEY_PRESET_NAME = "preset_name"

    @Volatile
    var isPoweredOn: Boolean = true
        private set

    @Volatile
    var activePresetName: String = "Flat Studio (Reference)"
        private set

    fun sync(context: Context, poweredOn: Boolean, presetName: String) {
        isPoweredOn = poweredOn
        activePresetName = presetName
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_POWERED_ON, poweredOn)
                .putString(KEY_PRESET_NAME, presetName)
                .apply()
        } catch (_: Exception) {
        }
    }

    fun load(context: Context): Pair<Boolean, String> {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val p = prefs.getBoolean(KEY_POWERED_ON, isPoweredOn)
            val n = prefs.getString(KEY_PRESET_NAME, activePresetName) ?: activePresetName
            isPoweredOn = p
            activePresetName = n
            return p to n
        } catch (_: Exception) {
            return isPoweredOn to activePresetName
        }
    }
}

@RequiresApi(Build.VERSION_CODES.N)
class RrProEqQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        val (currentPowered, currentPreset) = RrProEqTileStateCache.load(applicationContext)
        val targetPowered = !currentPowered
        RrProEqTileStateCache.sync(applicationContext, targetPowered, currentPreset)

        val svc = AudioEngineService.getInstance()
        if (svc != null) {
            svc.togglePower(targetPowered)
        } else {
            val action = if (targetPowered) {
                AudioEngineService.ACTION_SET_POWER_ON
            } else {
                AudioEngineService.ACTION_SET_POWER_OFF
            }
            val intent = Intent(this, AudioEngineService::class.java).apply {
                this.action = action
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        }
        RrProEqWidgetProvider.updateAllWidgets(applicationContext)
        refreshTileState()
    }

    private fun refreshTileState() {
        val qsTile = qsTile ?: return
        val (active, presetName) = RrProEqTileStateCache.load(applicationContext)

        qsTile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        qsTile.label = "Rr Pro EQ"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            qsTile.subtitle = if (active) "ON • $presetName" else "OFF • Bypass"
        }
        qsTile.updateTile()
    }
}