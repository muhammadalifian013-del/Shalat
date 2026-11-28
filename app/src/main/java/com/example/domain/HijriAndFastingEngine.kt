package com.example.domain

import java.util.Calendar
import kotlin.math.floor

object HijriAndFastingEngine {

    private val HIJRI_MONTHS_ID = listOf(
        "Muharram",
        "Safar",
        "Rabiul Awal",
        "Rabiul Akhir",
        "Jumadil Awal",
        "Jumadil Akhir",
        "Rajab",
        "Syaban",
        "Ramadhan",
        "Syawal",
        "Zulqaidah",
        "Zulhijah"
    )

    private val HIJRI_MONTHS_AR = listOf(
        "محرم",
        "صفر",
        "ربيع الأول",
        "ربيع الآخر",
        "جمادى الأولى",
        "جمادى الآخرة",
        "رجب",
        "شعبان",
        "رمضان",
        "شوال",
        "ذو القعدة",
        "ذو الحجة"
    )

    /**
     * Converts Gregorian date to Hijri date using the Kuwaiti / Civil Astronomical Tabular algorithm
     * plus optional user offset (-2..+2 days) for local rukyat alignment.
     */
    fun toHijri(date: SimpleDate, offsetDays: Int = 0): HijriDate {
        val shifted = if (offsetDays == 0) date else date.plusDays(offsetDays)
        val d = shifted.day
        val m = shifted.month
        val y = shifted.year

        val jd = if ((y > 1582) || (y == 1582 && m > 10) || (y == 1582 && m == 10 && d > 14)) {
            ((1461 * (y + 4800 + (m - 14) / 12)) / 4) +
                ((367 * (m - 2 - 12 * ((m - 14) / 12))) / 12) -
                ((3 * ((y + 4900 + (m - 14) / 12) / 100)) / 4) +
                d - 32075
        } else {
            367 * y - ((7 * (y + 5001 + (m - 9) / 7)) / 4) +
                ((275 * m) / 9) + d + 1729777
        }

        val l = jd - 1948440 + 10632
        val n = (l - 1) / 10631
        val l2 = l - 10631 * n + 354
        val j = ((10985 - l2) / 5316) * ((50 * l2) / 17719) +
            (l2 / 5670) * ((43 * l2) / 15238)
        val l3 = l2 - ((30 - j) / 15) * ((17719 * j) / 50) -
            (j / 16) * ((15238 * j) / 43) + 29

        val hijriMonth = (24 * l3) / 709
        val hijriDay = l3 - (709 * hijriMonth) / 24
        val hijriYear = 30 * n + j - 30

        val safeMonth = hijriMonth.coerceIn(1, 12)
        return HijriDate(
            year = hijriYear,
            month = safeMonth,
            day = hijriDay.coerceIn(1, 30),
            monthName = HIJRI_MONTHS_ID[safeMonth - 1],
            monthNameArabic = HIJRI_MONTHS_AR[safeMonth - 1]
        )
    }

    fun getFastingInfoForDate(date: SimpleDate, hijriOffsetDays: Int = 0): List<FastingInfo> {
        val hijri = toHijri(date, hijriOffsetDays)
        val dow = date.dayOfWeek()
        val list = mutableListOf<FastingInfo>()

        // 1. Check Forbidden Fasting Days first
        if (hijri.month == 10 && hijri.day == 1) {
            list.add(
                FastingInfo(
                    id = "idul_fitri",
                    title = "Hari Raya Idul Fitri",
                    subtitle = "1 Syawal • Diharamkan berpuasa",
                    type = FastingType.DIHARAMKAN,
                    niatArabic = "لَا يُصَامُ فِي هَذَا الْيَوْمِ",
                    niatLatin = "Dilarang berpuasa pada Hari Raya Idul Fitri",
                    niatMeaning = "Umat Islam diharamkan berpuasa pada 1 Syawal sebagai hari kemenangan.",
                    virtue = "Rasulullah SAW melarang berpuasa pada dua hari raya: Idul Fitri dan Idul Adha (HR. Bukhari & Muslim)."
                )
            )
            return list
        }
        if (hijri.month == 12 && hijri.day == 10) {
            list.add(
                FastingInfo(
                    id = "idul_adha",
                    title = "Hari Raya Idul Adha",
                    subtitle = "10 Zulhijah • Diharamkan berpuasa",
                    type = FastingType.DIHARAMKAN,
                    niatArabic = "لَا يُصَامُ فِي هَذَا الْيَوْمِ",
                    niatLatin = "Dilarang berpuasa pada Hari Raya Idul Adha",
                    niatMeaning = "Umat Islam diharamkan berpuasa pada 10 Zulhijah.",
                    virtue = "Hari raya kurban merupakan hari makan, minum, dan bertakbir."
                )
            )
            return list
        }
        if (hijri.month == 12 && hijri.day in 11..13) {
            list.add(
                FastingInfo(
                    id = "hari_tasyrik",
                    title = "Hari Tasyrik",
                    subtitle = "${hijri.day} Zulhijah • Diharamkan berpuasa",
                    type = FastingType.DIHARAMKAN,
                    niatArabic = "أَيَّامُ التَّشْرِيقِ أَيَّامُ أَكْلٍ وَشُرْبٍ",
                    niatLatin = "Ayyamut tasyriq ayyamu aklin wa syurbin",
                    niatMeaning = "Hari-hari Tasyrik adalah hari makan, minum, dan berdzikir kepada Allah.",
                    virtue = "Diharamkan berpuasa pada tanggal 11, 12, dan 13 Zulhijah (HR. Muslim)."
                )
            )
            return list
        }

        // 2. Ramadhan (Wajib)
        if (hijri.month == 9) {
            list.add(
                FastingInfo(
                    id = "ramadhan",
                    title = "Puasa Ramadhan Hari ke-${hijri.day}",
                    subtitle = "${hijri.day} Ramadhan ${hijri.year} H • Wajib",
                    type = FastingType.WAJIB,
                    niatArabic = "نَوَيْتُ صَوْمَ غَدٍ عَنْ أَدَاءِ فَرْضِ شَهْرِ رَمَضَانَ هَذِهِ السَّنَةِ لِلَّهِ تَعَالَى",
                    niatLatin = "Nawaitu shauma ghadin 'an ada'i fardhi syahri Ramadhana hadzihis sanati lillahi ta'ala",
                    niatMeaning = "Saya niat berpuasa esok hari untuk menunaikan kewajiban bulan Ramadhan tahun ini karena Allah Ta'ala.",
                    virtue = "Barangsiapa berpuasa Ramadhan atas dasar iman dan mengharap pahala, diampuni dosa-dosanya yang telah lalu (HR. Bukhari & Muslim)."
                )
            )
            return list
        }

        // 3. Special Sunnah Utama
        if (hijri.month == 12 && hijri.day == 9) {
            list.add(
                FastingInfo(
                    id = "arafah",
                    title = "Puasa Arafah",
                    subtitle = "9 Zulhijah • Sunnah Muakkad",
                    type = FastingType.SUNNAH_UTAMA,
                    niatArabic = "نَوَيْتُ صَوْمَ عَرَفَةَ سُنَّةً لِلَّهِ تَعَالَى",
                    niatLatin = "Nawaitu shauma 'Arafata sunnatan lillahi ta'ala",
                    niatMeaning = "Saya niat puasa sunnah Arafah karena Allah Ta'ala.",
                    virtue = "Puasa Arafah menghapuskan dosa setahun yang lalu dan setahun yang akan datang (HR. Muslim)."
                )
            )
        } else if (hijri.month == 12 && hijri.day == 8) {
            list.add(
                FastingInfo(
                    id = "tarwiyah",
                    title = "Puasa Tarwiyah",
                    subtitle = "8 Zulhijah • Sunnah",
                    type = FastingType.SUNNAH_UTAMA,
                    niatArabic = "نَوَيْتُ صَوْمَ تَرْوِيَةَ سُنَّةً لِلَّهِ تَعَالَى",
                    niatLatin = "Nawaitu shauma Tarwiyata sunnatan lillahi ta'ala",
                    niatMeaning = "Saya niat puasa sunnah Tarwiyah karena Allah Ta'ala.",
                    virtue = "Termasuk amal shalih utama di sepuluh hari pertama bulan Zulhijah."
                )
            )
        } else if (hijri.month == 12 && hijri.day in 1..7) {
            list.add(
                FastingInfo(
                    id = "awal_dzulhijjah",
                    title = "Puasa Awal Zulhijah",
                    subtitle = "${hijri.day} Zulhijah • Sunnah",
                    type = FastingType.SUNNAH_UTAMA,
                    niatArabic = "نَوَيْتُ صَوْمَ شَهْرِ ذِي الْحِجَّةِ سُنَّةً لِلَّهِ تَعَالَى",
                    niatLatin = "Nawaitu shauma syahri Dzil Hijjati sunnatan lillahi ta'ala",
                    niatMeaning = "Saya niat puasa sunnah bulan Zulhijah karena Allah Ta'ala.",
                    virtue = "Tidak ada hari-hari yang amal shalih padanya lebih dicintai Allah selain sepuluh hari awal Zulhijah (HR. Bukhari)."
                )
            )
        }

        if (hijri.month == 1 && hijri.day == 10) {
            list.add(
                FastingInfo(
                    id = "asyura",
                    title = "Puasa Asyura",
                    subtitle = "10 Muharram • Sunnah Muakkad",
                    type = FastingType.SUNNAH_UTAMA,
                    niatArabic = "نَوَيْتُ صَوْمَ عَاشُورَاءَ سُنَّةً لِلَّهِ تَعَالَى",
                    niatLatin = "Nawaitu shauma 'Asyura-a sunnatan lillahi ta'ala",
                    niatMeaning = "Saya niat puasa sunnah Asyura karena Allah Ta'ala.",
                    virtue = "Puasa hari Asyura menghapuskan dosa setahun yang lalu (HR. Muslim)."
                )
            )
        } else if (hijri.month == 1 && hijri.day == 9) {
            list.add(
                FastingInfo(
                    id = "tasua",
                    title = "Puasa Tasu'a",
                    subtitle = "9 Muharram • Sunnah",
                    type = FastingType.SUNNAH_UTAMA,
                    niatArabic = "نَوَيْتُ صَوْمَ تَاسُوعَاءَ سُنَّةً لِلَّهِ تَعَالَى",
                    niatLatin = "Nawaitu shauma Tasu'a-a sunnatan lillahi ta'ala",
                    niatMeaning = "Saya niat puasa sunnah Tasu'a karena Allah Ta'ala.",
                    virtue = "Dianjurkan mengiringi puasa Asyura untuk menyelisihi puasa kaum Yahudi (HR. Muslim)."
                )
            )
        }

        if (hijri.month == 10 && hijri.day in 2..7) {
            list.add(
                FastingInfo(
                    id = "syawal",
                    title = "Puasa Sunnah Syawal",
                    subtitle = "${hijri.day} Syawal • 6 Hari di Bulan Syawal",
                    type = FastingType.SUNNAH_UTAMA,
                    niatArabic = "نَوَيْتُ صَوْمَ غَدٍ عَنْ أَدَاءِ سُنَّةِ الشَّوَّالِ لِلَّهِ تَعَالَى",
                    niatLatin = "Nawaitu shauma ghadin 'an ada'i sunnatis Syawwali lillahi ta'ala",
                    niatMeaning = "Saya niat puasa sunnah bulan Syawal karena Allah Ta'ala.",
                    virtue = "Barangsiapa berpuasa Ramadhan kemudian mengikutinya dengan 6 hari di bulan Syawal, pahalanya seperti puasa setahun penuh (HR. Muslim)."
                )
            )
        }

        // 4. Ayyamul Bidh (13, 14, 15 every Hijri month except 13 Zulhijah handled above)
        if (hijri.day in 13..15) {
            val isNisfuSyaban = hijri.month == 8 && hijri.day == 15
            list.add(
                FastingInfo(
                    id = "ayyamul_bidh",
                    title = if (isNisfuSyaban) "Puasa Ayyamul Bidh & Nisfu Syaban" else "Puasa Ayyamul Bidh",
                    subtitle = "${hijri.day} ${hijri.monthName} • Pertengahan Bulan",
                    type = FastingType.SUNNAH_UTAMA,
                    niatArabic = "نَوَيْتُ صَوْمَ أَيَّامِ الْبِيضِ سُنَّةً لِلَّهِ تَعَالَى",
                    niatLatin = "Nawaitu shauma ayyamil bidhi sunnatan lillahi ta'ala",
                    niatMeaning = "Saya niat puasa sunnah Ayyamul Bidh karena Allah Ta'ala.",
                    virtue = "Puasa tiga hari setiap bulan (tanggal 13, 14, 15 Hijriah) pahalanya seperti puasa sepanjang tahun (HR. Bukhari & Muslim)."
                )
            )
        }

        // 5. Senin & Kamis
        if (dow == Calendar.MONDAY) {
            list.add(
                FastingInfo(
                    id = "senin",
                    title = "Puasa Sunnah Senin",
                    subtitle = "Setiap hari Senin • Sunnah Rutin",
                    type = FastingType.SUNNAH_RUTIN,
                    niatArabic = "نَوَيْتُ صَوْمَ يَوْمِ الِاثْنَيْنِ سُنَّةً لِلَّهِ تَعَالَى",
                    niatLatin = "Nawaitu shauma yaumil itsnaini sunnatan lillahi ta'ala",
                    niatMeaning = "Saya niat puasa sunnah hari Senin karena Allah Ta'ala.",
                    virtue = "Amalan manusia diperiksa pada hari Senin dan Kamis, maka aku suka jika amalanku diperiksa saat aku sedang berpuasa (HR. Tirmidzi)."
                )
            )
        } else if (dow == Calendar.THURSDAY) {
            list.add(
                FastingInfo(
                    id = "kamis",
                    title = "Puasa Sunnah Kamis",
                    subtitle = "Setiap hari Kamis • Sunnah Rutin",
                    type = FastingType.SUNNAH_RUTIN,
                    niatArabic = "نَوَيْتُ صَوْمَ يَوْمِ الْخَمِيسِ سُنَّةً لِلَّهِ تَعَالَى",
                    niatLatin = "Nawaitu shauma yaumil khamisi sunnatan lillahi ta'ala",
                    niatMeaning = "Saya niat puasa sunnah hari Kamis karena Allah Ta'ala.",
                    virtue = "Hari Senin dan Kamis adalah hari diangkatnya catatan amal hamba kepada Allah SWT (HR. Tirmidzi)."
                )
            )
        }

        return list
    }

    fun buildMonthCalendar(
        year: Int,
        month: Int,
        today: SimpleDate,
        hijriOffsetDays: Int
    ): List<CalendarDayCell> {
        val firstOfMonth = SimpleDate(year, month, 1)
        val firstDow = firstOfMonth.dayOfWeek() // 1=Sun, 2=Mon .. 7=Sat
        // Start grid on Monday (Senin = 2). Offset from Monday:
        val leadingEmptyDays = when (firstDow) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }

        val daysInMonth = firstOfMonth.daysInMonth()
        val totalCells = if (leadingEmptyDays + daysInMonth > 35) 42 else 35
        val startDate = firstOfMonth.plusDays(-leadingEmptyDays)

        return (0 until totalCells).map { index ->
            val cellDate = startDate.plusDays(index)
            val hijri = toHijri(cellDate, hijriOffsetDays)
            val fastings = getFastingInfoForDate(cellDate, hijriOffsetDays)
            CalendarDayCell(
                date = cellDate,
                hijriDate = hijri,
                fastings = fastings,
                isCurrentMonth = cellDate.month == month && cellDate.year == year,
                isToday = cellDate == today
            )
        }
    }

    fun findNextOrCurrentRamadhan(
        fromDate: SimpleDate,
        hijriOffsetDays: Int = 0
    ): RamadhanPeriod {
        val currentHijri = toHijri(fromDate, hijriOffsetDays)
        var startDate: SimpleDate
        var daysUntil = 0

        if (currentHijri.month == 9) {
            // Walk back to 1 Ramadhan
            var cursor = fromDate
            while (toHijri(cursor.plusDays(-1), hijriOffsetDays).month == 9) {
                cursor = cursor.plusDays(-1)
            }
            startDate = cursor
        } else {
            var offset = 1
            while (offset <= 400) {
                val candidate = fromDate.plusDays(offset)
                if (toHijri(candidate, hijriOffsetDays).month == 9) {
                    daysUntil = offset
                    break
                }
                offset++
            }
            startDate = fromDate.plusDays(daysUntil)
        }

        // Walk forward to find last day of Ramadhan
        var endDate = startDate
        var totalDays = 1
        while (totalDays < 32 && toHijri(endDate.plusDays(1), hijriOffsetDays).month == 9) {
            endDate = endDate.plusDays(1)
            totalDays++
        }

        val targetHijriYear = toHijri(startDate, hijriOffsetDays).year
        val isOngoing = currentHijri.month == 9
        val sampleFasting = getFastingInfoForDate(startDate, hijriOffsetDays)
            .firstOrNull { it.type == FastingType.WAJIB }
            ?: FastingInfo(
                id = "ramadhan",
                title = "Puasa Ramadhan $targetHijriYear H",
                subtitle = "1–$totalDays Ramadhan $targetHijriYear H • Wajib",
                type = FastingType.WAJIB,
                niatArabic = "نَوَيْتُ صَوْمَ غَدٍ عَنْ أَدَاءِ فَرْضِ شَهْرِ رَمَضَانَ هَذِهِ السَّنَةِ لِلَّهِ تَعَالَى",
                niatLatin = "Nawaitu shauma ghadin 'an ada'i fardhi syahri Ramadhana hadzihis sanati lillahi ta'ala",
                niatMeaning = "Saya niat berpuasa esok hari untuk menunaikan kewajiban bulan Ramadhan tahun ini karena Allah Ta'ala.",
                virtue = "Barangsiapa berpuasa Ramadhan atas dasar iman dan mengharap pahala, diampuni dosa-dosanya yang telah lalu (HR. Bukhari & Muslim)."
            )

        return RamadhanPeriod(
            hijriYear = targetHijriYear,
            startDate = startDate,
            endDate = endDate,
            totalDays = totalDays,
            daysUntilStart = daysUntil,
            isOngoing = isOngoing,
            currentDayOfRamadhan = if (isOngoing) currentHijri.day else null,
            fastingInfo = sampleFasting
        )
    }
}
