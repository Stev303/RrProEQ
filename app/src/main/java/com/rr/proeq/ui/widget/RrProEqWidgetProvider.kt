package com.rr.proeq.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.widget.RemoteViews
import com.rr.proeq.MainActivity
import com.rr.proeq.R
import com.rr.proeq.audio.AudioEngineService
import com.rr.proeq.audio.RrProEqTileStateCache

class RrProEqWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(
                    ComponentName(context, RrProEqWidgetProvider::class.java)
                )
                if (ids.isNotEmpty()) {
                    for (id in ids) {
                        updateAppWidget(context, mgr, id)
                    }
                }
            } catch (_: Exception) {
            }
        }

        private fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val (isOn, presetLabel) = RrProEqTileStateCache.load(context)

            val views = RemoteViews(context.packageName, R.layout.widget_rr_pro_eq)
            views.setTextViewText(R.id.widget_status_text, if (isOn) "DSP AKTIF" else "BYPASS")
            views.setTextColor(
                R.id.widget_status_text,
                Color.parseColor(if (isOn) "#00D2FF" else "#FF9F2E")
            )
            views.setTextViewText(R.id.widget_preset_text, presetLabel)

            val openIntent = PendingIntent.getActivity(
                context,
                101,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widget_title_area, openIntent)

            val powerIntent = Intent(context, AudioEngineService::class.java).apply {
                action = AudioEngineService.ACTION_TOGGLE_POWER
            }
            val powerPending = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    context, 102, powerIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            } else {
                PendingIntent.getService(
                    context, 102, powerIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            }
            views.setOnClickPendingIntent(R.id.widget_btn_power, powerPending)

            val nextIntent = Intent(context, AudioEngineService::class.java).apply {
                action = AudioEngineService.ACTION_NEXT_PRESET
            }
            val nextPending = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    context, 103, nextIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            } else {
                PendingIntent.getService(
                    context, 103, nextIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            }
            views.setOnClickPendingIntent(R.id.widget_btn_next_preset, nextPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
