package com.example.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.UserPreferencesRepository
import com.example.domain.PrayerSnapshotHelper
import com.example.notifications.PrayerAlarmScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PrayerWidgetRefreshReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                PrayerWidgetUpdater.updateAll(appContext)
                val prefs = UserPreferencesRepository(appContext).preferencesFlow.first()
                val snapshot = PrayerSnapshotHelper.computeSnapshot(prefs, System.currentTimeMillis())
                PrayerAlarmScheduler(appContext).scheduleWidgetRefreshAt(snapshot.nextTransitionTriggerMillis)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
