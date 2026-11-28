package com.example.domain

import java.util.Calendar

data class SimpleDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
) : Comparable<SimpleDate> {

    override fun compareTo(other: SimpleDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    fun toCalendar(): Calendar {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    fun plusDays(days: Int): SimpleDate {
        val cal = toCalendar()
        cal.add(Calendar.DAY_OF_MONTH, days)
        return SimpleDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun plusMonths(months: Int): SimpleDate {
        val cal = toCalendar()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, months)
        return SimpleDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = 1
        )
    }

    /** Returns Calendar.SUNDAY (1) .. Calendar.SATURDAY (7) */
    fun dayOfWeek(): Int = toCalendar().get(Calendar.DAY_OF_WEEK)

    fun daysInMonth(): Int = toCalendar().getActualMaximum(Calendar.DAY_OF_MONTH)

    fun dayOfWeekShortIndonesian(): String = when (dayOfWeek()) {
        Calendar.SUNDAY -> "Min"
        Calendar.MONDAY -> "Sen"
        Calendar.TUESDAY -> "Sel"
        Calendar.WEDNESDAY -> "Rab"
        Calendar.THURSDAY -> "Kam"
        Calendar.FRIDAY -> "Jum"
        Calendar.SATURDAY -> "Sab"
        else -> ""
    }

    fun dayOfWeekFullIndonesian(): String = when (dayOfWeek()) {
        Calendar.SUNDAY -> "Minggu"
        Calendar.MONDAY -> "Senin"
        Calendar.TUESDAY -> "Selasa"
        Calendar.WEDNESDAY -> "Rabu"
        Calendar.THURSDAY -> "Kamis"
        Calendar.FRIDAY -> "Jumat"
        Calendar.SATURDAY -> "Sabtu"
        else -> ""
    }

    fun monthNameIndonesian(): String = MONTH_NAMES_ID.getOrElse(month - 1) { "" }

    fun formatIndonesianFull(): String =
        "${dayOfWeekFullIndonesian()}, $day ${monthNameIndonesian()} $year"

    fun formatIndonesianShort(): String =
        "$day ${monthNameIndonesian().take(3)} $year"

    companion object {
        private val MONTH_NAMES_ID = listOf(
            "Januari", "Februari", "Maret", "April", "Mei", "Juni",
            "Juli", "Agustus", "September", "Oktober", "November", "Desember"
        )

        fun today(): SimpleDate {
            val cal = Calendar.getInstance()
            return SimpleDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH)
            )
        }
    }
}

enum class PrayerType(
    val displayName: String,
    val arabicName: String,
    val isWajib: Boolean,
    val subtitle: String
) {
    IMSAK("Imsak", "إمساك", false, "Batas waktu sahur"),
    SUBUH("Subuh", "الفجر", true, "Fajar shadiq"),
    TERBIT("Terbit", "الشروق", false, "Akhir waktu Subuh"),
    DHUHA("Dhuha", "الضحى", false, "Awal sholat Dhuha"),
    DZUHUR("Dzuhur", "الظهر", true, "Tergelincir matahari"),
    ASHAR("Ashar", "العصر", true, "Bayangan sepanjang benda"),
    MAGHRIB("Maghrib", "المغرب", true, "Terbenam matahari / Buka"),
    ISYA("Isya", "العشاء", true, "Hilangnya syafaq merah")
}

data class PrayerTimeEntry(
    val type: PrayerType,
    val minutesFromMidnight: Int,
    val formattedTime: String,
    val isReminderEnabled: Boolean
)

data class DailyPrayerSchedule(
    val date: SimpleDate,
    val entries: List<PrayerTimeEntry>,
    val qiblaBearingDeg: Double
) {
    fun entryFor(type: PrayerType): PrayerTimeEntry? = entries.find { it.type == type }
}

enum class CalculationMethod(
    val label: String,
    val description: String,
    val fajrAngle: Double,
    val ishaAngle: Double,
    val ishaMinutesAfterMaghrib: Int? = null
) {
    KEMENAG_RI(
        label = "Kemenag RI",
        description = "Standar Kementerian Agama RI (Subuh 20°, Isya 18°)",
        fajrAngle = 20.0,
        ishaAngle = 18.0
    ),
    MUHAMMADIYAH(
        label = "Muhammadiyah",
        description = "Kriteria Fajar 18°, Isya 18°",
        fajrAngle = 18.0,
        ishaAngle = 18.0
    ),
    MWL(
        label = "Muslim World League",
        description = "Standar Internasional MWL (Subuh 18°, Isya 17°)",
        fajrAngle = 18.0,
        ishaAngle = 17.0
    ),
    UMM_AL_QURA(
        label = "Umm al-Qura (Makkah)",
        description = "Subuh 18.5°, Isya 90 menit setelah Maghrib",
        fajrAngle = 18.5,
        ishaAngle = 0.0,
        ishaMinutesAfterMaghrib = 90
    )
}

enum class AsrMadhhab(val label: String, val description: String, val shadowFactor: Double) {
    SYAFII("Syafi'i / Jumhur", "Bayangan 1x tinggi benda (Indonesia)", 1.0),
    HANAFI("Hanafi", "Bayangan 2x tinggi benda", 2.0)
}

enum class CityRegion(val label: String) {
    SEMUA("Semua Dunia"),
    INDONESIA("Indonesia"),
    ASIA_TIMUR_TENGAH("Asia & Timteng"),
    EROPA("Eropa"),
    AMERIKA("Amerika"),
    AFRIKA_OSEANIA("Afrika & Oseania")
}

data class CityLocation(
    val id: String,
    val name: String,
    val province: String,
    val latitude: Double,
    val longitude: Double,
    val timezoneOffsetHours: Double,
    val isGps: Boolean = false,
    val region: CityRegion = CityRegion.INDONESIA,
    val accuracyMeters: Float? = null
) {
    fun formatUtcOffset(): String {
        val totalMinutes = kotlin.math.round(timezoneOffsetHours * 60.0).toInt()
        val sign = if (totalMinutes >= 0) "+" else "-"
        val absMins = kotlin.math.abs(totalMinutes)
        val hours = absMins / 60
        val mins = absMins % 60
        return if (mins == 0) "UTC$sign$hours" else "UTC$sign$hours:%02d".format(mins)
    }
}

data class HijriDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int,   // 1..30
    val monthName: String,
    val monthNameArabic: String
) {
    fun formatShort(): String = "$day $monthName $year H"
    fun formatDayMonth(): String = "$day $monthName"
}

enum class FastingType(val label: String) {
    WAJIB("Puasa Wajib"),
    SUNNAH_UTAMA("Puasa Sunnah Utama"),
    SUNNAH_RUTIN("Puasa Sunnah Rutin"),
    DIHARAMKAN("Diharamkan Berpuasa")
}

data class FastingInfo(
    val id: String,
    val title: String,
    val subtitle: String,
    val type: FastingType,
    val niatArabic: String,
    val niatLatin: String,
    val niatMeaning: String,
    val virtue: String
)

data class UpcomingFastingDay(
    val date: SimpleDate,
    val hijriDate: HijriDate,
    val primaryFasting: FastingInfo,
    val allFastings: List<FastingInfo>,
    val imsakTime: String,
    val maghribTime: String
)

data class CalendarDayCell(
    val date: SimpleDate,
    val hijriDate: HijriDate,
    val fastings: List<FastingInfo>,
    val isCurrentMonth: Boolean,
    val isToday: Boolean
)

data class RamadhanPeriod(
    val hijriYear: Int,
    val startDate: SimpleDate,
    val endDate: SimpleDate,
    val totalDays: Int,
    val daysUntilStart: Int, // 0 if ongoing
    val isOngoing: Boolean,
    val currentDayOfRamadhan: Int?, // 1..30 if ongoing
    val fastingInfo: FastingInfo
)

