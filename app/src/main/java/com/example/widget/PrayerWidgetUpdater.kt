package com.example.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState

object PrayerWidgetUpdater {

    suspend fun updateAll(context: Context) {
        val appContext = context.applicationContext
        val manager = GlanceAppWidgetManager(appContext)
        val widget = PrayerScheduleWidget()
        val glanceIds = runCatching {
            manager.getGlanceIds(PrayerScheduleWidget::class.java)
        }.getOrDefault(emptyList())

        for (glanceId in glanceIds) {
            updateAppWidgetState(appContext, glanceId) { prefs ->
                val current = prefs[PrayerScheduleWidget.KEY_REVISION] ?: 0
                prefs[PrayerScheduleWidget.KEY_REVISION] = current + 1
            }
            widget.update(appContext, glanceId)
        }
    }
}
