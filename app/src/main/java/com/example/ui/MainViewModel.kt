package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LocationHelper
import com.example.data.ThemeMode
import com.example.data.UserPreferences
import com.example.data.UserPreferencesRepository
import com.example.domain.AsrMadhhab
import com.example.domain.AstronomicalPrayerCalculator
import com.example.domain.CalculationMethod
import com.example.domain.CalendarDayCell
import com.example.domain.CityCatalog
import com.example.domain.CityLocation
import com.example.domain.CityRegion
import com.example.domain.DailyPrayerSchedule
import com.example.domain.FastingInfo
import com.example.domain.FastingType
import com.example.domain.HijriAndFastingEngine
import com.example.domain.HijriDate
import com.example.domain.PrayerType
import com.example.domain.RamadhanPeriod
import com.example.domain.SimpleDate
import com.example.domain.UpcomingFastingDay
import com.example.notifications.PrayerAlarmScheduler
import com.example.widget.PrayerWidgetUpdater
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt

enum class FastingFilter(val label: String) {
    SEMUA("Semua"),
    WAJIB("Wajib"),
    SUNNAH("Sunnah"),
    DIHARAMKAN("Diharamkan")
}

data class MainUiState(
    val preferences: UserPreferences = UserPreferences(),
    val todayDate: SimpleDate = SimpleDate.today(),
    val todayHijri: HijriDate = HijriAndFastingEngine.toHijri(SimpleDate.today()),
    val todayFastings: List<FastingInfo> = HijriAndFastingEngine.getFastingInfoForDate(SimpleDate.today()),
    val todaySchedule: DailyPrayerSchedule = AstronomicalPrayerCalculator.calculate(
        date = SimpleDate.today(),
        location = CityCatalog.defaultCity,
        method = CalculationMethod.KEMENAG_RI,
        madhhab = AsrMadhhab.SYAFII,
        ihtiyatMinutes = 2,
        enabledReminders = emptySet()
    ),
    val prayerDate: SimpleDate = SimpleDate.today(),
    val prayerDateHijri: HijriDate = HijriAndFastingEngine.toHijri(SimpleDate.today()),
    val displayedSchedule: DailyPrayerSchedule = AstronomicalPrayerCalculator.calculate(
        date = SimpleDate.today(),
        location = CityCatalog.defaultCity,
        method = CalculationMethod.KEMENAG_RI,
        madhhab = AsrMadhhab.SYAFII,
        ihtiyatMinutes = 2,
        enabledReminders = emptySet()
    ),
    val nextPrayer: PrayerType = PrayerType.DZUHUR,
    val nextPrayerTimeText: String = "--:--",
    val countdownText: String = "00:00:00",
    val prayerProgress: Float = 0.5f,
    val fastingCountdownLabel: String = "Menuju Buka Puasa (Maghrib)",
    val fastingCountdownText: String = "00:00:00",
    val upcomingFastingDays: List<UpcomingFastingDay> = emptyList(),
    val ramadhanPeriod: RamadhanPeriod = HijriAndFastingEngine.findNextOrCurrentRamadhan(SimpleDate.today()),
    val ramadhanDays: List<UpcomingFastingDay> = emptyList(),
    val fastingFilter: FastingFilter = FastingFilter.SEMUA,
    val calendarYear: Int = SimpleDate.today().year,
    val calendarMonth: Int = SimpleDate.today().month,
    val calendarCells: List<CalendarDayCell> = emptyList(),
    val calendarHijriSpanTitle: String = "",
    val selectedCalendarDate: SimpleDate = SimpleDate.today(),
    val selectedCalendarHijri: HijriDate = HijriAndFastingEngine.toHijri(SimpleDate.today()),
    val selectedCalendarFastings: List<FastingInfo> = emptyList(),
    val selectedCalendarSchedule: DailyPrayerSchedule? = null,
    val citySearchQuery: String = "",
    val selectedCityRegion: CityRegion = CityRegion.SEMUA,
    val filteredCities: List<CityLocation> = CityCatalog.cities,
    val parsedCoordinateCity: CityLocation? = null,
    val globalSearchResults: List<CityLocation> = emptyList(),
    val isSearchingGlobal: Boolean = false,
    val globalSearchMessage: String? = null,
    val isDetectingGps: Boolean = false,
    val locationMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = UserPreferencesRepository(application)
    private val locationHelper = LocationHelper(application)
    private val alarmScheduler = PrayerAlarmScheduler(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        recomputeAll(UserPreferences())
        observePreferences()
        startTicker()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            prefsRepo.preferencesFlow.collectLatest { prefs ->
                recomputeAll(prefs)
                alarmScheduler.syncRemindersFromPreferences(prefs)
                runCatching { PrayerWidgetUpdater.updateAll(getApplication()) }
            }
        }
    }

    private fun startTicker() {
        viewModelScope.launch {
            while (isActive) {
                val currentToday = SimpleDate.today()
                val prevToday = _uiState.value.todayDate
                if (currentToday != prevToday) {
                    val prefs = _uiState.value.preferences
                    recomputeAll(prefs)
                    alarmScheduler.syncRemindersFromPreferences(prefs)
                    runCatching { PrayerWidgetUpdater.updateAll(getApplication()) }
                } else {
                    updateCountdowns()
                }
                delay(1000L)
            }
        }
    }

    private fun recomputeAll(prefs: UserPreferences) {
        val today = SimpleDate.today()
        val state = _uiState.value
        val prayerDate = state.prayerDate

        val todaySchedule = AstronomicalPrayerCalculator.calculate(
            date = today,
            location = prefs.location,
            method = prefs.calculationMethod,
            madhhab = prefs.madhhab,
            ihtiyatMinutes = prefs.ihtiyatMinutes,
            enabledReminders = prefs.enabledPrayerReminders
        )
        val displayedSchedule = if (prayerDate == today) {
            todaySchedule
        } else {
            AstronomicalPrayerCalculator.calculate(
                date = prayerDate,
                location = prefs.location,
                method = prefs.calculationMethod,
                madhhab = prefs.madhhab,
                ihtiyatMinutes = prefs.ihtiyatMinutes,
                enabledReminders = prefs.enabledPrayerReminders
            )
        }

        val todayHijri = HijriAndFastingEngine.toHijri(today, prefs.hijriOffsetDays)
        val todayFastings = HijriAndFastingEngine.getFastingInfoForDate(today, prefs.hijriOffsetDays)
        val prayerDateHijri = HijriAndFastingEngine.toHijri(prayerDate, prefs.hijriOffsetDays)

        val upcomingFastings = buildUpcomingFastingDays(today, prefs, daysAhead = 60)
        val ramadhanPeriod = HijriAndFastingEngine.findNextOrCurrentRamadhan(today, prefs.hijriOffsetDays)
        val ramadhanDays = buildRamadhanDays(ramadhanPeriod, prefs)
        val calCells = HijriAndFastingEngine.buildMonthCalendar(
            year = state.calendarYear,
            month = state.calendarMonth,
            today = today,
            hijriOffsetDays = prefs.hijriOffsetDays
        )
        val hijriSpan = computeHijriMonthSpan(calCells)

        val selDate = state.selectedCalendarDate
        val selHijri = HijriAndFastingEngine.toHijri(selDate, prefs.hijriOffsetDays)
        val selFastings = HijriAndFastingEngine.getFastingInfoForDate(selDate, prefs.hijriOffsetDays)
        val selSchedule = AstronomicalPrayerCalculator.calculate(
            date = selDate,
            location = prefs.location,
            method = prefs.calculationMethod,
            madhhab = prefs.madhhab,
            ihtiyatMinutes = prefs.ihtiyatMinutes,
            enabledReminders = prefs.enabledPrayerReminders
        )

        _uiState.update {
            it.copy(
                preferences = prefs,
                todayDate = today,
                todayHijri = todayHijri,
                todayFastings = todayFastings,
                todaySchedule = todaySchedule,
                prayerDateHijri = prayerDateHijri,
                displayedSchedule = displayedSchedule,
                upcomingFastingDays = upcomingFastings,
                ramadhanPeriod = ramadhanPeriod,
                ramadhanDays = ramadhanDays,
                calendarCells = calCells,
                calendarHijriSpanTitle = hijriSpan,
                selectedCalendarHijri = selHijri,
                selectedCalendarFastings = selFastings,
                selectedCalendarSchedule = selSchedule
            )
        }
        updateCountdowns()
    }

    private fun buildRamadhanDays(
        period: RamadhanPeriod,
        prefs: UserPreferences
    ): List<UpcomingFastingDay> {
        return (0 until period.totalDays).map { offset ->
            val date = period.startDate.plusDays(offset)
            val hijri = HijriAndFastingEngine.toHijri(date, prefs.hijriOffsetDays)
            val fastings = HijriAndFastingEngine.getFastingInfoForDate(date, prefs.hijriOffsetDays)
            val sched = AstronomicalPrayerCalculator.calculate(
                date = date,
                location = prefs.location,
                method = prefs.calculationMethod,
                madhhab = prefs.madhhab,
                ihtiyatMinutes = prefs.ihtiyatMinutes,
                enabledReminders = emptySet()
            )
            UpcomingFastingDay(
                date = date,
                hijriDate = hijri,
                primaryFasting = fastings.firstOrNull() ?: period.fastingInfo,
                allFastings = if (fastings.isNotEmpty()) fastings else listOf(period.fastingInfo),
                imsakTime = sched.entryFor(PrayerType.IMSAK)?.formattedTime ?: "--:--",
                maghribTime = sched.entryFor(PrayerType.MAGHRIB)?.formattedTime ?: "--:--"
            )
        }
    }

    private fun buildUpcomingFastingDays(
        startDate: SimpleDate,
        prefs: UserPreferences,
        daysAhead: Int
    ): List<UpcomingFastingDay> {
        val result = mutableListOf<UpcomingFastingDay>()
        for (offset in 0..daysAhead) {
            val date = startDate.plusDays(offset)
            val fastings = HijriAndFastingEngine.getFastingInfoForDate(date, prefs.hijriOffsetDays)
            if (fastings.isNotEmpty()) {
                val hijri = HijriAndFastingEngine.toHijri(date, prefs.hijriOffsetDays)
                val sched = AstronomicalPrayerCalculator.calculate(
                    date = date,
                    location = prefs.location,
                    method = prefs.calculationMethod,
                    madhhab = prefs.madhhab,
                    ihtiyatMinutes = prefs.ihtiyatMinutes,
                    enabledReminders = emptySet()
                )
                result.add(
                    UpcomingFastingDay(
                        date = date,
                        hijriDate = hijri,
                        primaryFasting = fastings.first(),
                        allFastings = fastings,
                        imsakTime = sched.entryFor(PrayerType.IMSAK)?.formattedTime ?: "--:--",
                        maghribTime = sched.entryFor(PrayerType.MAGHRIB)?.formattedTime ?: "--:--"
                    )
                )
            }
        }
        return result
    }

    private fun computeHijriMonthSpan(cells: List<CalendarDayCell>): String {
        val monthCells = cells.filter { it.isCurrentMonth }
        if (monthCells.isEmpty()) return ""
        val first = monthCells.first().hijriDate
        val last = monthCells.last().hijriDate
        return if (first.month == last.month && first.year == last.year) {
            "${first.monthName} ${first.year} H"
        } else if (first.year == last.year) {
            "${first.monthName} – ${last.monthName} ${last.year} H"
        } else {
            "${first.monthName} ${first.year} – ${last.monthName} ${last.year} H"
        }
    }

    private fun updateCountdowns() {
        val state = _uiState.value
        val schedule = state.todaySchedule
        if (schedule.entries.isEmpty()) return

        // Use selected city's timezone offset to get local time in that city!
        val cityTzOffsetMs = (state.preferences.location.timezoneOffsetHours * 3600_000).toLong()
        val utcNow = System.currentTimeMillis()
        val localInCity = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcNow + cityTzOffsetMs
        }
        val nowSeconds = localInCity.get(Calendar.HOUR_OF_DAY) * 3600 +
            localInCity.get(Calendar.MINUTE) * 60 +
            localInCity.get(Calendar.SECOND)

        val upcomingList = schedule.entries.filter { it.type != PrayerType.IMSAK }
        val nextEntry = upcomingList.firstOrNull { it.minutesFromMidnight * 60 > nowSeconds }
        val (targetType, targetSeconds, prevSeconds) = if (nextEntry != null) {
            val idx = upcomingList.indexOf(nextEntry)
            val prevMin = if (idx > 0) {
                upcomingList[idx - 1].minutesFromMidnight
            } else {
                // Previous was Isya yesterday
                (upcomingList.last().minutesFromMidnight) - 1440
            }
            Triple(nextEntry.type, nextEntry.minutesFromMidnight * 60, prevMin * 60)
        } else {
            // Next is Subuh tomorrow
            val subuh = schedule.entryFor(PrayerType.SUBUH)!!
            val isya = schedule.entryFor(PrayerType.ISYA)!!
            Triple(PrayerType.SUBUH, (subuh.minutesFromMidnight + 1440) * 60, isya.minutesFromMidnight * 60)
        }

        val diffSec = (targetSeconds - nowSeconds).coerceAtLeast(0)
        val totalWindow = (targetSeconds - prevSeconds).coerceAtLeast(1)
        val elapsed = (nowSeconds - prevSeconds).coerceIn(0, totalWindow)
        val progress = elapsed.toFloat() / totalWindow.toFloat()

        // Fasting countdown (Maghrib vs Imsak)
        val imsakMin = schedule.entryFor(PrayerType.IMSAK)?.minutesFromMidnight ?: 240
        val maghribMin = schedule.entryFor(PrayerType.MAGHRIB)?.minutesFromMidnight ?: 1080
        val imsakSec = imsakMin * 60
        val maghribSec = maghribMin * 60

        val (fastLabel, fastDiffSec) = when {
            nowSeconds < imsakSec -> "Menuju Imsak" to (imsakSec - nowSeconds)
            nowSeconds < maghribSec -> "Menuju Buka Puasa (Maghrib)" to (maghribSec - nowSeconds)
            else -> "Menuju Imsak Besok" to ((imsakSec + 86400) - nowSeconds)
        }

        _uiState.update {
            it.copy(
                nextPrayer = targetType,
                nextPrayerTimeText = AstronomicalPrayerCalculator.formatMinutes((targetSeconds / 60) % 1440),
                countdownText = formatSeconds(diffSec),
                prayerProgress = progress,
                fastingCountdownLabel = fastLabel,
                fastingCountdownText = formatSeconds(fastDiffSec)
            )
        }
    }

    private fun formatSeconds(totalSeconds: Int): String {
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return "%02d:%02d:%02d".format(h, m, s)
    }

    fun shiftPrayerDate(days: Int) {
        val newDate = _uiState.value.prayerDate.plusDays(days)
        val prefs = _uiState.value.preferences
        val newSchedule = AstronomicalPrayerCalculator.calculate(
            date = newDate,
            location = prefs.location,
            method = prefs.calculationMethod,
            madhhab = prefs.madhhab,
            ihtiyatMinutes = prefs.ihtiyatMinutes,
            enabledReminders = prefs.enabledPrayerReminders
        )
        _uiState.update {
            it.copy(
                prayerDate = newDate,
                prayerDateHijri = HijriAndFastingEngine.toHijri(newDate, prefs.hijriOffsetDays),
                displayedSchedule = newSchedule
            )
        }
    }

    fun resetPrayerDateToToday() {
        val today = SimpleDate.today()
        val prefs = _uiState.value.preferences
        _uiState.update {
            it.copy(
                prayerDate = today,
                prayerDateHijri = HijriAndFastingEngine.toHijri(today, prefs.hijriOffsetDays),
                displayedSchedule = it.todaySchedule
            )
        }
    }

    fun shiftCalendarMonth(months: Int) {
        val currentFirst = SimpleDate(_uiState.value.calendarYear, _uiState.value.calendarMonth, 1)
        val target = currentFirst.plusMonths(months)
        val prefs = _uiState.value.preferences
        val cells = HijriAndFastingEngine.buildMonthCalendar(
            year = target.year,
            month = target.month,
            today = _uiState.value.todayDate,
            hijriOffsetDays = prefs.hijriOffsetDays
        )
        _uiState.update {
            it.copy(
                calendarYear = target.year,
                calendarMonth = target.month,
                calendarCells = cells,
                calendarHijriSpanTitle = computeHijriMonthSpan(cells)
            )
        }
    }

    fun resetCalendarToToday() {
        val today = SimpleDate.today()
        val prefs = _uiState.value.preferences
        val cells = HijriAndFastingEngine.buildMonthCalendar(
            year = today.year,
            month = today.month,
            today = today,
            hijriOffsetDays = prefs.hijriOffsetDays
        )
        _uiState.update {
            it.copy(
                calendarYear = today.year,
                calendarMonth = today.month,
                calendarCells = cells,
                calendarHijriSpanTitle = computeHijriMonthSpan(cells)
            )
        }
        selectCalendarDate(today)
    }

    fun setCalendarMonthYear(year: Int, month: Int) {
        val safeYear = year.coerceIn(1900, 2100)
        val safeMonth = month.coerceIn(1, 12)
        val state = _uiState.value
        val today = state.todayDate
        val prefs = state.preferences

        val cells = HijriAndFastingEngine.buildMonthCalendar(
            year = safeYear,
            month = safeMonth,
            today = today,
            hijriOffsetDays = prefs.hijriOffsetDays
        )
        val targetDay = if (safeYear == today.year && safeMonth == today.month) {
            today.day
        } else {
            state.selectedCalendarDate.day.coerceIn(1, SimpleDate(safeYear, safeMonth, 1).daysInMonth())
        }
        val targetDate = SimpleDate(safeYear, safeMonth, targetDay)
        val hijri = HijriAndFastingEngine.toHijri(targetDate, prefs.hijriOffsetDays)
        val fastings = HijriAndFastingEngine.getFastingInfoForDate(targetDate, prefs.hijriOffsetDays)
        val sched = AstronomicalPrayerCalculator.calculate(
            date = targetDate,
            location = prefs.location,
            method = prefs.calculationMethod,
            madhhab = prefs.madhhab,
            ihtiyatMinutes = prefs.ihtiyatMinutes,
            enabledReminders = prefs.enabledPrayerReminders
        )

        _uiState.update {
            it.copy(
                calendarYear = safeYear,
                calendarMonth = safeMonth,
                calendarCells = cells,
                calendarHijriSpanTitle = computeHijriMonthSpan(cells),
                selectedCalendarDate = targetDate,
                selectedCalendarHijri = hijri,
                selectedCalendarFastings = fastings,
                selectedCalendarSchedule = sched
            )
        }
    }

    fun jumpCalendarToRamadhan() {
        val state = _uiState.value
        val ramadhan = state.ramadhanPeriod
        val targetDate = if (ramadhan.isOngoing) state.todayDate else ramadhan.startDate
        selectCalendarDate(targetDate)
    }

    fun selectCalendarDate(date: SimpleDate) {
        val prefs = _uiState.value.preferences
        val hijri = HijriAndFastingEngine.toHijri(date, prefs.hijriOffsetDays)
        val fastings = HijriAndFastingEngine.getFastingInfoForDate(date, prefs.hijriOffsetDays)
        val sched = AstronomicalPrayerCalculator.calculate(
            date = date,
            location = prefs.location,
            method = prefs.calculationMethod,
            madhhab = prefs.madhhab,
            ihtiyatMinutes = prefs.ihtiyatMinutes,
            enabledReminders = prefs.enabledPrayerReminders
        )
        // If user taps a date from adjacent month, keep month or jump smoothly
        val shouldSwitchMonth = date.month != _uiState.value.calendarMonth || date.year != _uiState.value.calendarYear
        val updatedCells = if (shouldSwitchMonth) {
            HijriAndFastingEngine.buildMonthCalendar(
                year = date.year,
                month = date.month,
                today = _uiState.value.todayDate,
                hijriOffsetDays = prefs.hijriOffsetDays
            )
        } else {
            _uiState.value.calendarCells
        }
        _uiState.update {
            it.copy(
                calendarYear = if (shouldSwitchMonth) date.year else it.calendarYear,
                calendarMonth = if (shouldSwitchMonth) date.month else it.calendarMonth,
                calendarCells = updatedCells,
                calendarHijriSpanTitle = if (shouldSwitchMonth) computeHijriMonthSpan(updatedCells) else it.calendarHijriSpanTitle,
                selectedCalendarDate = date,
                selectedCalendarHijri = hijri,
                selectedCalendarFastings = fastings,
                selectedCalendarSchedule = sched
            )
        }
    }

    fun setFastingFilter(filter: FastingFilter) {
        _uiState.update { it.copy(fastingFilter = filter) }
    }

    fun setCityRegion(region: CityRegion) {
        val query = _uiState.value.citySearchQuery
        val filtered = filterCatalogCities(query, region)
        _uiState.update {
            it.copy(
                selectedCityRegion = region,
                filteredCities = filtered
            )
        }
    }

    fun updateCitySearch(query: String) {
        val region = _uiState.value.selectedCityRegion
        val filtered = filterCatalogCities(query, region)
        val parsedCoord = LocationHelper.parseCoordinatesInput(query)
        _uiState.update {
            it.copy(
                citySearchQuery = query,
                filteredCities = filtered,
                parsedCoordinateCity = parsedCoord,
                globalSearchResults = if (query.trim().length < 2) emptyList() else it.globalSearchResults,
                globalSearchMessage = null
            )
        }
    }

    private fun filterCatalogCities(query: String, region: CityRegion): List<CityLocation> {
        val trimmed = query.trim().lowercase()
        val base = if (region == CityRegion.SEMUA || trimmed.isNotEmpty()) {
            CityCatalog.cities
        } else {
            CityCatalog.cities.filter { it.region == region }
        }
        return if (trimmed.isEmpty()) {
            base
        } else {
            base.filter {
                it.name.lowercase().contains(trimmed) ||
                    it.province.lowercase().contains(trimmed)
            }
        }
    }

    fun searchWorldLocations() {
        val query = _uiState.value.citySearchQuery.trim()
        if (query.length < 2) {
            _uiState.update {
                it.copy(globalSearchMessage = "Ketik minimal 2 huruf nama kota atau negara.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSearchingGlobal = true,
                    globalSearchMessage = null
                )
            }
            val result = locationHelper.searchGlobalLocations(query)
            result.onSuccess { list ->
                _uiState.update {
                    it.copy(
                        isSearchingGlobal = false,
                        globalSearchResults = list,
                        globalSearchMessage = if (list.isEmpty()) {
                            "Lokasi \"$query\" tidak ditemukan. Coba tulis nama kota beserta negaranya, atau masukkan koordinat (contoh: -6.20, 106.85)."
                        } else null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSearchingGlobal = false,
                        globalSearchMessage = err.message ?: "Gagal mencari lokasi dunia."
                    )
                }
            }
        }
    }

    fun selectCity(city: CityLocation) {
        viewModelScope.launch {
            _uiState.update { it.copy(locationMessage = null) }
            prefsRepo.saveLocation(city)
        }
    }

    fun detectGpsLocation(silent: Boolean = false, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDetectingGps = true,
                    locationMessage = if (silent) it.locationMessage else null
                )
            }
            val result = locationHelper.detectCurrentCity()
            result.onSuccess { gpsCity ->
                prefsRepo.saveLocation(gpsCity)
                val accuracySuffix = gpsCity.accuracyMeters?.let { " (±${it.roundToInt()} m)" } ?: ""
                _uiState.update {
                    it.copy(
                        isDetectingGps = false,
                        locationMessage = if (silent) null else "Lokasi GPS diperbarui: ${gpsCity.name}$accuracySuffix"
                    )
                }
                onSuccess()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isDetectingGps = false,
                        locationMessage = if (silent) null else (err.message ?: "Gagal mendeteksi lokasi GPS.")
                    )
                }
            }
        }
    }

    fun disableAutoGpsPrompt() {
        viewModelScope.launch {
            prefsRepo.setAutoGpsEnabled(false)
        }
    }

    fun setLocationMessage(message: String) {
        _uiState.update { it.copy(locationMessage = message) }
    }

    fun clearLocationMessage() {
        _uiState.update { it.copy(locationMessage = null, globalSearchMessage = null) }
    }

    fun togglePrayerReminder(type: PrayerType) {
        viewModelScope.launch {
            val currentlyEnabled = _uiState.value.preferences.enabledPrayerReminders.contains(type.name)
            prefsRepo.togglePrayerReminder(type, !currentlyEnabled)
        }
    }

    fun setAllWajibReminders(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAllWajibPrayerReminders(enabled)
        }
    }

    fun setAllPrayerReminders(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAllPrayerReminders(enabled)
        }
    }

    fun triggerSampleAdzanNotification() {
        val state = _uiState.value
        val prayer = if (state.nextPrayer.isWajib) state.nextPrayer else PrayerType.DZUHUR
        val timeText = state.todaySchedule.entryFor(prayer)?.formattedTime ?: state.nextPrayerTimeText
        alarmScheduler.triggerSampleAdzanNotification(
            nextPrayer = prayer,
            formattedTime = timeText,
            cityName = state.preferences.location.name
        )
    }

    fun toggleSahurReminder() {
        viewModelScope.launch {
            val current = _uiState.value.preferences.sahurReminderEnabled
            prefsRepo.saveSahurReminder(!current)
        }
    }

    fun setCalculationMethod(method: CalculationMethod) {
        viewModelScope.launch { prefsRepo.saveCalculationMethod(method) }
    }

    fun setMadhhab(madhhab: AsrMadhhab) {
        viewModelScope.launch { prefsRepo.saveMadhhab(madhhab) }
    }

    fun setIhtiyatMinutes(minutes: Int) {
        viewModelScope.launch { prefsRepo.saveIhtiyatMinutes(minutes) }
    }

    fun setHijriOffsetDays(offset: Int) {
        viewModelScope.launch { prefsRepo.saveHijriOffsetDays(offset) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.saveThemeMode(mode) }
    }

    fun toggleDarkMode(currentlyDark: Boolean) {
        viewModelScope.launch {
            prefsRepo.saveThemeMode(if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK)
        }
    }
}
