package com.example

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.DEFAULT_WAJIB_REMINDERS
import com.example.data.UserPreferences
import com.example.domain.AsrMadhhab
import com.example.domain.AstronomicalPrayerCalculator
import com.example.domain.CalculationMethod
import com.example.domain.CityCatalog
import com.example.domain.PrayerType
import com.example.domain.SimpleDate
import com.example.notifications.BootCompletedReceiver
import com.example.notifications.PrayerAlarmScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrayerNotificationTest {

    @Test
    fun syncRemindersSchedulesAndCancelsAlarmsOfflineForEachEnabledPrayer() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)
        val scheduler = PrayerAlarmScheduler(context)

        val today = SimpleDate.today()
        val tomorrow = today.plusDays(1)
        val location = CityCatalog.defaultCity
        val todaySched = AstronomicalPrayerCalculator.calculate(
            date = today,
            location = location,
            method = CalculationMethod.KEMENAG_RI,
            madhhab = AsrMadhhab.SYAFII,
            ihtiyatMinutes = 2,
            enabledReminders = DEFAULT_WAJIB_REMINDERS
        )
        val tomorrowSched = AstronomicalPrayerCalculator.calculate(
            date = tomorrow,
            location = location,
            method = CalculationMethod.KEMENAG_RI,
            madhhab = AsrMadhhab.SYAFII,
            ihtiyatMinutes = 2,
            enabledReminders = DEFAULT_WAJIB_REMINDERS
        )

        // Default 5 wajib prayers enabled offline -> 5 alarms scheduled
        scheduler.syncReminders(
            todaySchedule = todaySched,
            tomorrowSchedule = tomorrowSched,
            location = location,
            enabledPrayers = DEFAULT_WAJIB_REMINDERS,
            sahurEnabled = false
        )
        assertEquals(5, shadowAlarmManager.scheduledAlarms.size)
        val nowMillis = System.currentTimeMillis()
        assertTrue(shadowAlarmManager.scheduledAlarms.all { it.triggerAtTime > nowMillis })

        // Enable all 8 prayer times + sahur -> 9 alarms scheduled
        val allEight = PrayerType.entries.map { it.name }.toSet()
        scheduler.syncReminders(
            todaySchedule = todaySched,
            tomorrowSchedule = tomorrowSched,
            location = location,
            enabledPrayers = allEight,
            sahurEnabled = true
        )
        assertEquals(9, shadowAlarmManager.scheduledAlarms.size)

        // Toggle off all except Subuh & Maghrib -> 2 alarms remain
        scheduler.syncReminders(
            todaySchedule = todaySched,
            tomorrowSchedule = tomorrowSched,
            location = location,
            enabledPrayers = setOf(PrayerType.SUBUH.name, PrayerType.MAGHRIB.name),
            sahurEnabled = false
        )
        assertEquals(2, shadowAlarmManager.scheduledAlarms.size)

        // Disable all -> 0 alarms remain
        scheduler.syncReminders(
            todaySchedule = todaySched,
            tomorrowSchedule = tomorrowSched,
            location = location,
            enabledPrayers = emptySet(),
            sahurEnabled = false
        )
        assertEquals(0, shadowAlarmManager.scheduledAlarms.size)
    }

    @Test
    fun syncRemindersFromPreferencesAndBootReceiverWorkOffline() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)

        val scheduler = PrayerAlarmScheduler(context)
        scheduler.syncRemindersFromPreferences(
            UserPreferences(
                enabledPrayerReminders = setOf(
                    PrayerType.IMSAK.name,
                    PrayerType.SUBUH.name,
                    PrayerType.DHUHA.name,
                    PrayerType.DZUHUR.name,
                    PrayerType.ASHAR.name,
                    PrayerType.MAGHRIB.name,
                    PrayerType.ISYA.name
                ),
                sahurReminderEnabled = true
            )
        )
        assertEquals(8, shadowAlarmManager.scheduledAlarms.size)

        // Verify BootCompletedReceiver handles BOOT_COMPLETED / MY_PACKAGE_REPLACED cleanly
        val receiver = BootCompletedReceiver()
        receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        receiver.onReceive(context, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
    }
}
