package com.example.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

object AstronomicalPrayerCalculator {

    private const val KAABA_LAT = 21.422487
    private const val KAABA_LON = 39.826206

    fun calculate(
        date: SimpleDate,
        location: CityLocation,
        method: CalculationMethod,
        madhhab: AsrMadhhab,
        ihtiyatMinutes: Int,
        enabledReminders: Set<String>
    ): DailyPrayerSchedule {
        val jd = gregorianToJulianDay(date.year, date.month, date.day)
        val lat = location.latitude
        val lon = location.longitude
        val tz = location.timezoneOffsetHours

        // Initial pass at local solar noon
        val baseJd = jd - lon / 360.0
        val subuhHours = computeSunAngleTime(
            jd = baseJd + 5.0 / 24.0,
            lat = lat,
            lon = lon,
            tz = tz,
            angle = -method.fajrAngle,
            isMorning = true
        )
        val terbitHours = computeSunAngleTime(
            jd = baseJd + 6.0 / 24.0,
            lat = lat,
            lon = lon,
            tz = tz,
            angle = -0.833,
            isMorning = true
        )
        val dhuhaMorning = computeSunAngleTime(
            jd = baseJd + 6.5 / 24.0,
            lat = lat,
            lon = lon,
            tz = tz,
            angle = 4.5,
            isMorning = true
        )
        val dzuhurHours = computeMidDay(baseJd + 12.0 / 24.0, lon, tz)
        val asharHours = computeAsrTime(
            jd = baseJd + 15.0 / 24.0,
            lat = lat,
            lon = lon,
            tz = tz,
            factor = madhhab.shadowFactor
        )
        val maghribHours = computeSunAngleTime(
            jd = baseJd + 18.0 / 24.0,
            lat = lat,
            lon = lon,
            tz = tz,
            angle = -0.833,
            isMorning = false
        )
        val isyaHours = if (method.ishaMinutesAfterMaghrib != null) {
            maghribHours + method.ishaMinutesAfterMaghrib / 60.0
        } else {
            computeSunAngleTime(
                jd = baseJd + 19.0 / 24.0,
                lat = lat,
                lon = lon,
                tz = tz,
                angle = -method.ishaAngle,
                isMorning = false
            )
        }

        // Convert to minutes from midnight with ihtiyat safety margin
        val subuhMin = hoursToMinutes(subuhHours) + ihtiyatMinutes
        val imsakMin = subuhMin - 10
        val terbitMin = hoursToMinutes(terbitHours) - (if (ihtiyatMinutes > 0) 1 else 0)
        val dhuhaMin = hoursToMinutes(dhuhaMorning) + ihtiyatMinutes
        val dzuhurMin = hoursToMinutes(dzuhurHours) + ihtiyatMinutes
        val asharMin = hoursToMinutes(asharHours) + ihtiyatMinutes
        val maghribMin = hoursToMinutes(maghribHours) + ihtiyatMinutes
        val isyaMin = hoursToMinutes(isyaHours) + ihtiyatMinutes

        val rawTimes = listOf(
            PrayerType.IMSAK to imsakMin,
            PrayerType.SUBUH to subuhMin,
            PrayerType.TERBIT to terbitMin,
            PrayerType.DHUHA to dhuhaMin,
            PrayerType.DZUHUR to dzuhurMin,
            PrayerType.ASHAR to asharMin,
            PrayerType.MAGHRIB to maghribMin,
            PrayerType.ISYA to isyaMin
        )

        val entries = rawTimes.map { (type, mins) ->
            val clamped = ((mins % 1440) + 1440) % 1440
            PrayerTimeEntry(
                type = type,
                minutesFromMidnight = clamped,
                formattedTime = formatMinutes(clamped),
                isReminderEnabled = enabledReminders.contains(type.name)
            )
        }

        return DailyPrayerSchedule(
            date = date,
            entries = entries,
            qiblaBearingDeg = calculateQiblaBearing(lat, lon)
        )
    }

    fun calculateQiblaBearing(latDeg: Double, lonDeg: Double): Double {
        val phi1 = degToRad(latDeg)
        val phi2 = degToRad(KAABA_LAT)
        val deltaLambda = degToRad(KAABA_LON - lonDeg)
        val y = sin(deltaLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(deltaLambda)
        val bearing = radToDeg(atan2(y, x))
        return ((bearing % 360.0) + 360.0) % 360.0
    }

    fun calculateDistanceToKaabaKm(latDeg: Double, lonDeg: Double): Double {
        val r = 6371.0
        val dLat = degToRad(KAABA_LAT - latDeg)
        val dLon = degToRad(KAABA_LON - lonDeg)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(degToRad(latDeg)) * cos(degToRad(KAABA_LAT)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))
        return r * c
    }

    fun cardinalDirectionIndonesian(bearingDeg: Double): String {
        val normalized = ((bearingDeg % 360.0) + 360.0) % 360.0
        val directions = listOf(
            "Utara", "Timur Laut", "Timur", "Tenggara",
            "Selatan", "Barat Daya", "Barat", "Barat Laut"
        )
        val idx = (((normalized + 22.5) % 360.0) / 45.0).toInt().coerceIn(0, 7)
        return directions[idx]
    }

    /** Signed shortest angle in [-180, +180]: positive means turn right (clockwise), negative means turn left. */
    fun shortestAngleDiff(currentHeadingDeg: Double, targetBearingDeg: Double): Double {
        var diff = (targetBearingDeg - currentHeadingDeg + 540.0) % 360.0 - 180.0
        if (diff == -180.0) diff = 180.0
        return diff
    }

    fun formatMinutes(totalMinutes: Int): String {
        val normalized = ((totalMinutes % 1440) + 1440) % 1440
        val h = normalized / 60
        val m = normalized % 60
        return "%02d:%02d".format(h, m)
    }

    private fun hoursToMinutes(hours: Double): Int {
        return (hours * 60.0).roundToInt()
    }

    private fun gregorianToJulianDay(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private data class SunPosition(val declinationRad: Double, val equationOfTimeHours: Double)

    private fun sunPosition(jd: Double): SunPosition {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sin(degToRad(g)) + 0.020 * sin(degToRad(2 * g)))
        val e = 23.439 - 0.00000036 * d

        val lRad = degToRad(l)
        val eRad = degToRad(e)
        val ra = radToDeg(atan2(cos(eRad) * sin(lRad), cos(lRad))) / 15.0
        val eqt = q / 15.0 - fixHour(ra)
        val declRad = asin(sin(eRad) * sin(lRad))
        return SunPosition(declinationRad = declRad, equationOfTimeHours = eqt)
    }

    private fun computeMidDay(jd: Double, lon: Double, tz: Double): Double {
        val pos = sunPosition(jd)
        return 12.0 + tz - lon / 15.0 - pos.equationOfTimeHours
    }

    private fun computeSunAngleTime(
        jd: Double,
        lat: Double,
        lon: Double,
        tz: Double,
        angle: Double,
        isMorning: Boolean
    ): Double {
        val pos = sunPosition(jd)
        val noon = 12.0 + tz - lon / 15.0 - pos.equationOfTimeHours
        val latRad = degToRad(lat)
        val decl = pos.declinationRad
        val numerator = sin(degToRad(angle)) - sin(latRad) * sin(decl)
        val denominator = cos(latRad) * cos(decl)
        val cosH = (numerator / denominator).coerceIn(-1.0, 1.0)
        val hHours = radToDeg(acos(cosH)) / 15.0
        return if (isMorning) noon - hHours else noon + hHours
    }

    private fun computeAsrTime(
        jd: Double,
        lat: Double,
        lon: Double,
        tz: Double,
        factor: Double
    ): Double {
        val pos = sunPosition(jd)
        val latRad = degToRad(lat)
        val decl = pos.declinationRad
        val angleRad = atan(1.0 / (factor + tan(abs(latRad - decl))))
        val angleDeg = radToDeg(angleRad)
        return computeSunAngleTime(
            jd = jd,
            lat = lat,
            lon = lon,
            tz = tz,
            angle = angleDeg,
            isMorning = false
        )
    }

    private fun degToRad(deg: Double): Double = deg * PI / 180.0
    private fun radToDeg(rad: Double): Double = rad * 180.0 / PI

    private fun fixAngle(a: Double): Double {
        var res = a % 360.0
        if (res < 0) res += 360.0
        return res
    }

    private fun fixHour(h: Double): Double {
        var res = h % 24.0
        if (res < 0) res += 24.0
        return res
    }
}
