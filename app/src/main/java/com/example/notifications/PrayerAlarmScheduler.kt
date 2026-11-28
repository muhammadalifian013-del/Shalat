package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.UserPreferences
import com.example.domain.AstronomicalPrayerCalculator
import com.example.domain.CityLocation
import com.example.domain.DailyPrayerSchedule
import com.example.domain.PrayerType
import com.example.domain.SimpleDate
import com.example.widget.PrayerWidgetRefreshReceiver
import java.util.Calendar
import java.util.TimeZone

class PrayerAlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun syncRemindersFromPreferences(prefs: UserPreferences) {
        val today = SimpleDate.today()
        val tomorrow = today.plusDays(1)
        val todaySchedule = AstronomicalPrayerCalculator.calculate(
            date = today,
            location = prefs.location,
            method = prefs.calculationMethod,
            madhhab = prefs.madhhab,
            ihtiyatMinutes = prefs.ihtiyatMinutes,
            enabledReminders = prefs.enabledPrayerReminders
        )
        val tomorrowSchedule = AstronomicalPrayerCalculator.calculate(
            date = tomorrow,
            location = prefs.location,
            method = prefs.calculationMethod,
            madhhab = prefs.madhhab,
            ihtiyatMinutes = prefs.ihtiyatMinutes,
            enabledReminders = prefs.enabledPrayerReminders
        )
        syncReminders(
            todaySchedule = todaySchedule,
            tomorrowSchedule = tomorrowSchedule,
            location = prefs.location,
            enabledPrayers = prefs.enabledPrayerReminders,
            sahurEnabled = prefs.sahurReminderEnabled
        )
    }

    fun syncReminders(
        todaySchedule: DailyPrayerSchedule,
        tomorrowSchedule: DailyPrayerSchedule,
        location: CityLocation,
        enabledPrayers: Set<String>,
        sahurEnabled: Boolean
    ) {
        PrayerReminderReceiver.ensureChannel(context)
        val nowMillis = System.currentTimeMillis()

        PrayerType.entries.forEach { type ->
            val requestCode = 2000 + type.ordinal
            if (enabledPrayers.contains(type.name)) {
                val todayEntry = todaySchedule.entryFor(type) ?: return@forEach
                val todayTrigger = computeTriggerMillis(todaySchedule.date, todayEntry.minutesFromMidnight, location.timezoneOffsetHours)

                val (targetEntry, targetMillis) = if (todayTrigger > nowMillis) {
                    todayEntry to todayTrigger
                } else {
                    val tomorrowEntry = tomorrowSchedule.entryFor(type) ?: todayEntry
                    val tomorrowTrigger = computeTriggerMillis(tomorrowSchedule.date, tomorrowEntry.minutesFromMidnight, location.timezoneOffsetHours)
                    val safeTomorrowTrigger = if (tomorrowTrigger > nowMillis) tomorrowTrigger else tomorrowTrigger + 86_400_000L
                    tomorrowEntry to safeTomorrowTrigger
                }

                val (title, message) = buildPrayerCopy(type, targetEntry.formattedTime, location.name)
                scheduleAtMillis(
                    requestCode = requestCode,
                    triggerAtMillis = targetMillis,
                    title = title,
                    message = message,
                    subText = "Adzan ${type.displayName} (${type.arabicName})"
                )
            } else {
                cancel(requestCode)
            }
        }

        val sahurRequestCode = 3001
        if (sahurEnabled) {
            val todayImsak = todaySchedule.entryFor(PrayerType.IMSAK)
            if (todayImsak != null) {
                val todaySahurMin = ((todayImsak.minutesFromMidnight - 30) + 1440) % 1440
                val todaySahurMillis = computeTriggerMillis(todaySchedule.date, todaySahurMin, location.timezoneOffsetHours)

                val (imsakLabel, sahurMillis) = if (todaySahurMillis > nowMillis) {
                    todayImsak.formattedTime to todaySahurMillis
                } else {
                    val tomorrowImsak = tomorrowSchedule.entryFor(PrayerType.IMSAK) ?: todayImsak
                    val tomorrowSahurMin = ((tomorrowImsak.minutesFromMidnight - 30) + 1440) % 1440
                    val tomorrowSahurMillis = computeTriggerMillis(tomorrowSchedule.date, tomorrowSahurMin, location.timezoneOffsetHours)
                    val safeTomorrowSahurMillis = if (tomorrowSahurMillis > nowMillis) tomorrowSahurMillis else tomorrowSahurMillis + 86_400_000L
                    tomorrowImsak.formattedTime to safeTomorrowSahurMillis
                }

                scheduleAtMillis(
                    requestCode = sahurRequestCode,
                    triggerAtMillis = sahurMillis,
                    title = "Pengingat Sahur • ${location.name}",
                    message = "30 menit menuju waktu Imsak ($imsakLabel). Jangan lupa membaca niat puasa.",
                    subText = "Pengingat Sahur"
                )
            }
        } else {
            cancel(sahurRequestCode)
        }
    }

    fun triggerSampleAdzanNotification(
        nextPrayer: PrayerType,
        formattedTime: String,
        cityName: String
    ) {
        val (title, message) = buildPrayerCopy(nextPrayer, formattedTime, cityName)
        PrayerReminderReceiver.showNotification(
            context = context,
            notificationId = 9001,
            title = "$title (Uji Coba)",
            message = message,
            subText = "Simulasi Notifikasi Adzan"
        )
    }

    private fun buildPrayerCopy(
        type: PrayerType,
        formattedTime: String,
        cityName: String
    ): Pair<String, String> {
        return when (type) {
            PrayerType.IMSAK -> {
                "Waktu Imsak • $cityName" to
                    "Waktu Imsak ($formattedTime) untuk wilayah $cityName telah tiba. Segera selesaikan sahur sebelum Subuh."
            }
            PrayerType.TERBIT -> {
                "Waktu Syuruq / Terbit • $cityName" to
                    "Matahari telah terbit pukul $formattedTime di $cityName (akhir waktu Subuh)."
            }
            PrayerType.DHUHA -> {
                "Waktu Sholat Dhuha • $cityName" to
                    "Telah masuk waktu sholat sunnah Dhuha pukul $formattedTime untuk wilayah $cityName."
            }
            PrayerType.SUBUH -> {
                "Adzan Subuh • $cityName" to
                    "Ash-shalatu khairum minan naum. Telah masuk waktu Subuh ($formattedTime) untuk wilayah $cityName."
            }
            PrayerType.MAGHRIB -> {
                "Adzan Maghrib • $cityName" to
                    "Allahu Akbar! Telah masuk waktu Maghrib ($formattedTime) di $cityName. Selamat berbuka bagi yang berpuasa."
            }
            else -> {
                "Adzan ${type.displayName} • $cityName" to
                    "Hayya 'alash sholah! Telah masuk waktu sholat ${type.displayName} pukul $formattedTime untuk wilayah $cityName."
            }
        }
    }

    internal fun computeTriggerMillis(
        date: SimpleDate,
        minutesFromMidnight: Int,
        timezoneOffsetHours: Double
    ): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.YEAR, date.year)
            set(Calendar.MONTH, date.month - 1)
            set(Calendar.DAY_OF_MONTH, date.day)
            set(Calendar.HOUR_OF_DAY, minutesFromMidnight / 60)
            set(Calendar.MINUTE, minutesFromMidnight % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val offsetMillis = (timezoneOffsetHours * 3600_000.0).toLong()
        return utcCal.timeInMillis - offsetMillis
    }

    private fun scheduleAtMillis(
        requestCode: Int,
        triggerAtMillis: Long,
        title: String,
        message: String,
        subText: String
    ) {
        val intent = Intent(context, PrayerReminderReceiver::class.java).apply {
            putExtra(PrayerReminderReceiver.EXTRA_TITLE, title)
            putExtra(PrayerReminderReceiver.EXTRA_MESSAGE, message)
            putExtra(PrayerReminderReceiver.EXTRA_SUBTEXT, subText)
            putExtra(PrayerReminderReceiver.EXTRA_NOTIFICATION_ID, requestCode)
            putExtra(PrayerReminderReceiver.EXTRA_IS_TEST, false)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canUseExact = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()
        if (canUseExact) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
                return
            } catch (_: SecurityException) {
                // Fall back to setAndAllowWhileIdle if exact alarm permission is revoked
            }
        }
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent
        )
    }

    private fun cancel(requestCode: Int) {
        val intent = Intent(context, PrayerReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun scheduleWidgetRefreshAt(triggerAtMillis: Long) {
        val intent = Intent(context, PrayerWidgetRefreshReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            4001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent
        )
    }
}
