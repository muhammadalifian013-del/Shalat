package com.example

import com.example.domain.AsrMadhhab
import com.example.domain.AstronomicalPrayerCalculator
import com.example.domain.CalculationMethod
import com.example.domain.CityCatalog
import com.example.domain.FastingType
import com.example.domain.HijriAndFastingEngine
import com.example.domain.PrayerType
import com.example.domain.SimpleDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PrayerAndHijriTest {

    @Test
    fun jakartaPrayerTimesAreStrictlyOrdered() {
        val date = SimpleDate(2026, 11, 27)
        val schedule = AstronomicalPrayerCalculator.calculate(
            date = date,
            location = CityCatalog.defaultCity,
            method = CalculationMethod.KEMENAG_RI,
            madhhab = AsrMadhhab.SYAFII,
            ihtiyatMinutes = 2,
            enabledReminders = emptySet()
        )
        assertEquals(8, schedule.entries.size)
        for (i in 0 until schedule.entries.size - 1) {
            assertTrue(
                "${schedule.entries[i].type} should be before ${schedule.entries[i + 1].type}",
                schedule.entries[i].minutesFromMidnight < schedule.entries[i + 1].minutesFromMidnight
            )
        }
        val subuh = schedule.entryFor(PrayerType.SUBUH)!!.minutesFromMidnight
        val maghrib = schedule.entryFor(PrayerType.MAGHRIB)!!.minutesFromMidnight
        // Jakarta Subuh around 03:50 - 04:45, Maghrib around 17:30 - 18:20
        assertTrue(subuh in 220..290)
        assertTrue(maghrib in 1040..1110)
        // Qibla in Jakarta is ~295 degrees (WNW)
        assertTrue(schedule.qiblaBearingDeg in 290.0..300.0)
    }

    @Test
    fun fastingEngineDetectsSeninKamisAndAyyamulBidh() {
        // 2026-11-30 is Monday
        val monday = SimpleDate(2026, 11, 30)
        assertEquals(Calendar.MONDAY, monday.dayOfWeek())
        val mondayFastings = HijriAndFastingEngine.getFastingInfoForDate(monday)
        assertTrue(mondayFastings.any { it.id == "senin" && it.type == FastingType.SUNNAH_RUTIN })

        // Verify month calendar builds full 7-column grid
        val grid = HijriAndFastingEngine.buildMonthCalendar(2026, 11, SimpleDate(2026, 11, 27), 0)
        assertTrue(grid.size == 35 || grid.size == 42)
        assertTrue(grid.any { it.isToday && it.date == SimpleDate(2026, 11, 27) })
        assertTrue(grid.any { it.hijriDate.day in 13..15 && it.fastings.any { f -> f.id == "ayyamul_bidh" } })
    }

    @Test
    fun qiblaDistanceCardinalAndShortestAngleAreAccurate() {
        val jakartaLat = -6.1865
        val jakartaLon = 106.8341
        val bearing = AstronomicalPrayerCalculator.calculateQiblaBearing(jakartaLat, jakartaLon)
        val distanceKm = AstronomicalPrayerCalculator.calculateDistanceToKaabaKm(jakartaLat, jakartaLon)
        val cardinal = AstronomicalPrayerCalculator.cardinalDirectionIndonesian(bearing)

        assertTrue(bearing in 294.0..296.0)
        assertTrue(distanceKm in 7850.0..8000.0)
        assertEquals("Barat Laut", cardinal)

        // Shortest angle wraparound checks
        assertEquals(20.0, AstronomicalPrayerCalculator.shortestAngleDiff(350.0, 10.0), 0.001)
        assertEquals(-20.0, AstronomicalPrayerCalculator.shortestAngleDiff(10.0, 350.0), 0.001)
    }
}
