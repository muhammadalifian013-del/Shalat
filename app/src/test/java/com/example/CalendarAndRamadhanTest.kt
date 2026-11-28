package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.domain.FastingType
import com.example.domain.HijriAndFastingEngine
import com.example.domain.SimpleDate
import com.example.ui.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CalendarAndRamadhanTest {

    @Test
    fun `findNextOrCurrentRamadhan finds full upcoming ramadhan span`() {
        val nov2026 = SimpleDate(2026, 11, 27)
        val period = HijriAndFastingEngine.findNextOrCurrentRamadhan(nov2026)

        assertFalse(period.isOngoing)
        assertTrue(period.daysUntilStart > 0)
        assertTrue(period.totalDays in 29..30)
        assertEquals(FastingType.WAJIB, period.fastingInfo.type)

        val startHijri = HijriAndFastingEngine.toHijri(period.startDate)
        val endHijri = HijriAndFastingEngine.toHijri(period.endDate)
        val dayAfterEndHijri = HijriAndFastingEngine.toHijri(period.endDate.plusDays(1))

        assertEquals(9, startHijri.month)
        assertEquals(1, startHijri.day)
        assertEquals(9, endHijri.month)
        assertEquals(period.totalDays, endHijri.day)
        assertEquals(10, dayAfterEndHijri.month)
        assertEquals(1, dayAfterEndHijri.day)
    }

    @Test
    fun `findNextOrCurrentRamadhan detects ongoing ramadhan`() {
        val upcoming = HijriAndFastingEngine.findNextOrCurrentRamadhan(SimpleDate(2026, 11, 27))
        val day5 = upcoming.startDate.plusDays(4)

        val ongoing = HijriAndFastingEngine.findNextOrCurrentRamadhan(day5)
        assertTrue(ongoing.isOngoing)
        assertEquals(0, ongoing.daysUntilStart)
        assertEquals(5, ongoing.currentDayOfRamadhan)
        assertEquals(upcoming.startDate, ongoing.startDate)
        assertEquals(upcoming.endDate, ongoing.endDate)
    }

    @Test
    fun `viewModel jumps directly to distant month year and ramadhan`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = MainViewModel(app)

        // Direct jump to June 2035 without clicking month-by-month
        viewModel.setCalendarMonthYear(2035, 6)
        val jumpedState = viewModel.uiState.value
        assertEquals(2035, jumpedState.calendarYear)
        assertEquals(6, jumpedState.calendarMonth)
        assertEquals(2035, jumpedState.selectedCalendarDate.year)
        assertEquals(6, jumpedState.selectedCalendarDate.month)
        assertTrue(jumpedState.calendarCells.isNotEmpty())
        assertNotNull(jumpedState.selectedCalendarSchedule)

        // Ramadhan days list populated for Wajib filter
        assertTrue(jumpedState.ramadhanDays.size in 29..30)
        assertTrue(jumpedState.ramadhanDays.all { it.primaryFasting.type == FastingType.WAJIB })

        // Direct jump to Ramadhan in calendar
        viewModel.jumpCalendarToRamadhan()
        val ramadhanState = viewModel.uiState.value
        val ramadhan = ramadhanState.ramadhanPeriod
        val expectedDate = if (ramadhan.isOngoing) ramadhanState.todayDate else ramadhan.startDate
        assertEquals(expectedDate, ramadhanState.selectedCalendarDate)
        assertEquals(expectedDate.year, ramadhanState.calendarYear)
        assertEquals(expectedDate.month, ramadhanState.calendarMonth)
        assertTrue(ramadhanState.selectedCalendarFastings.any { it.type == FastingType.WAJIB })
    }
}
