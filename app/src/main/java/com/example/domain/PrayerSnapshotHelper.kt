package com.example.domain

import com.example.data.UserPreferences
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToLong

data class PrayerWidgetSnapshot(
    val locationName: String,
    val isGpsLocation: Boolean,
    val dateLabel: String,
    val hijriLabel: String,
    val nextPrayer: PrayerType,
    val nextPrayerTimeText: String,
    val isNextPrayerTomorrow: Boolean,
    val remainingLabel: String,
    val fastingBadgeTitle: String?,
    val todayEntries: List<PrayerTimeEntry>,
    val wajibEntries: List<PrayerTimeEntry>,
    val nextTransitionTriggerMillis: Long
)

object PrayerSnapshotHelper {

    fun computeSnapshot(
        prefs: UserPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ): PrayerWidgetSnapshot {
        val cityTzOffsetMs = (prefs.location.timezoneOffsetHours * 3600_000.0).roundToLong()
        val localInCity = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = nowMillis + cityTzOffsetMs
        }
        val today = SimpleDate(
            year = localInCity.get(Calendar.YEAR),
            month = localInCity.get(Calendar.MONTH) + 1,
            day = localInCity.get(Calendar.DAY_OF_MONTH)
        )
        val nowSeconds = localInCity.get(Calendar.HOUR_OF_DAY) * 3600 +
            localInCity.get(Calendar.MINUTE) * 60 +
            localInCity.get(Calendar.SECOND)

        val todaySchedule = AstronomicalPrayerCalculator.calculate(
            date = today,
            location = prefs.location,
            method = prefs.calculationMethod,
            madhhab = prefs.madhhab,
            ihtiyatMinutes = prefs.ihtiyatMinutes,
            enabledReminders = prefs.enabledPrayerReminders
        )
        val tomorrowSchedule = AstronomicalPrayerCalculator.calculate(
            date = today.plusDays(1),
            location = prefs.location,
            method = prefs.calculationMethod,
            madhhab = prefs.madhhab,
            ihtiyatMinutes = prefs.ihtiyatMinutes,
            enabledReminders = prefs.enabledPrayerReminders
        )

        val upcomingList = todaySchedule.entries.filter { it.type != PrayerType.IMSAK }
        val nextToday = upcomingList.firstOrNull { it.minutesFromMidnight * 60 > nowSeconds }

        val targetType: PrayerType
        val targetEntry: PrayerTimeEntry
        val targetSecondsFromTodayMidnight: Int
        val isTomorrow: Boolean

        if (nextToday != null) {
            targetType = nextToday.type
            targetEntry = nextToday
            targetSecondsFromTodayMidnight = nextToday.minutesFromMidnight * 60
            isTomorrow = false
        } else {
            val tomorrowSubuh = tomorrowSchedule.entryFor(PrayerType.SUBUH)
                ?: todaySchedule.entryFor(PrayerType.SUBUH)!!
            targetType = PrayerType.SUBUH
            targetEntry = tomorrowSubuh
            targetSecondsFromTodayMidnight = (tomorrowSubuh.minutesFromMidnight + 1440) * 60
            isTomorrow = true
        }

        val diffSec = (targetSecondsFromTodayMidnight - nowSeconds).coerceAtLeast(0)
        val remainingLabel = formatRemainingCompact(diffSec, isTomorrow)
        val nextTransitionTriggerMillis = nowMillis + (diffSec.coerceAtLeast(60)) * 1000L

        val todayHijri = HijriAndFastingEngine.toHijri(today, prefs.hijriOffsetDays)
        val todayFasting = HijriAndFastingEngine.getFastingInfoForDate(today, prefs.hijriOffsetDays).firstOrNull()
        val wajibEntries = todaySchedule.entries.filter { it.type.isWajib }

        return PrayerWidgetSnapshot(
            locationName = prefs.location.name,
            isGpsLocation = prefs.location.isGps,
            dateLabel = "${today.dayOfWeekShortIndonesian()}, ${today.formatIndonesianShort()}",
            hijriLabel = todayHijri.formatShort(),
            nextPrayer = targetType,
            nextPrayerTimeText = targetEntry.formattedTime,
            isNextPrayerTomorrow = isTomorrow,
            remainingLabel = remainingLabel,
            fastingBadgeTitle = todayFasting?.title,
            todayEntries = todaySchedule.entries,
            wajibEntries = wajibEntries,
            nextTransitionTriggerMillis = nextTransitionTriggerMillis
        )
    }

    internal fun formatRemainingCompact(diffSeconds: Int, isTomorrow: Boolean = false): String {
        val totalMinutes = (diffSeconds + 59) / 60
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        val base = when {
            diffSeconds < 60 -> "Sebentar lagi"
            hours > 0 && minutes > 0 -> "$hours j $minutes mnt lagi"
            hours > 0 -> "$hours jam lagi"
            else -> "$minutes mnt lagi"
        }
        return if (isTomorrow && hours >= 1) "$base (Besok)" else base
    }
}
