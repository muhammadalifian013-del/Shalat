package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import android.location.Location
import android.location.LocationManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocationHelper
import com.example.domain.AsrMadhhab
import com.example.domain.AstronomicalPrayerCalculator
import com.example.domain.CalculationMethod
import com.example.domain.CityCatalog
import com.example.domain.CityLocation
import com.example.domain.CityRegion
import com.example.domain.PrayerType
import com.example.domain.SimpleDate
import com.example.ui.MainViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocationHelperTest {

    @Test
    fun formatCoordinatesAndNearestCityWorkAccurately() {
        val formatted = LocationHelper.formatCoordinates(-6.9175, 107.6191)
        assertEquals("6.92° LS, 107.62° BT", formatted)

        val nearest = LocationHelper.findNearestCatalogCity(-6.92, 107.61, maxDistanceKm = 20.0)
        assertNotNull(nearest)
        assertEquals("bandung", nearest?.id)
    }

    @Test
    fun globalCatalogCoversAllRegionsAndFormatsUtcOffsetsProperly() {
        val regionsCovered = CityCatalog.cities.map { it.region }.toSet()
        assertTrue(regionsCovered.contains(CityRegion.INDONESIA))
        assertTrue(regionsCovered.contains(CityRegion.ASIA_TIMUR_TENGAH))
        assertTrue(regionsCovered.contains(CityRegion.EROPA))
        assertTrue(regionsCovered.contains(CityRegion.AMERIKA))
        assertTrue(regionsCovered.contains(CityRegion.AFRIKA_OSEANIA))
        assertTrue(CityCatalog.cities.size >= 120)

        assertEquals("UTC+7", CityCatalog.defaultCity.formatUtcOffset())
        assertEquals("UTC-5", CityLocation("ny", "New York", "AS", 40.7, -74.0, -5.0).formatUtcOffset())
        assertEquals("UTC+0", CityLocation("ldn", "London", "UK", 51.5, -0.1, 0.0).formatUtcOffset())
        assertEquals("UTC+5:30", CityLocation("del", "New Delhi", "India", 28.6, 77.2, 5.5).formatUtcOffset())
    }

    @Test
    fun coordinateInputAndTimezoneResolverWorkWorldwide() {
        val londonCoord = LocationHelper.parseCoordinatesInput("51.5074, -0.1278")
        assertNotNull(londonCoord)
        assertEquals(CityRegion.EROPA, londonCoord?.region)
        assertEquals(0.0, londonCoord!!.timezoneOffsetHours, 0.1)

        val remoteOcean = LocationHelper.parseCoordinatesInput("-15.5, -149.5")
        assertNotNull(remoteOcean)
        assertEquals(-10.0, remoteOcean!!.timezoneOffsetHours, 0.1)

        assertNull(LocationHelper.parseCoordinatesInput("95.0, 200.0"))
        assertNull(LocationHelper.parseCoordinatesInput("Jakarta"))

        // Multi-timezone countries & half-hour offsets
        assertEquals(7.0, LocationHelper.resolveTimezoneOffsetHours("ID", -6.2, 106.8), 0.1)
        assertEquals(8.0, LocationHelper.resolveTimezoneOffsetHours("ID", -5.1, 119.4), 0.1)
        assertEquals(9.0, LocationHelper.resolveTimezoneOffsetHours("ID", -2.5, 140.6), 0.1)
        assertEquals(5.5, LocationHelper.resolveTimezoneOffsetHours("IN", 28.6, 77.2), 0.1)
        assertEquals(9.0, LocationHelper.resolveTimezoneOffsetHours("JP", 35.6, 139.6), 0.1)
    }

    @Test
    fun viewModelFiltersWorldRegionsAndParsesCoordinateSearch() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = MainViewModel(app)

        viewModel.setCityRegion(CityRegion.EROPA)
        val europeState = viewModel.uiState.value
        assertTrue(europeState.filteredCities.isNotEmpty())
        assertTrue(europeState.filteredCities.all { it.region == CityRegion.EROPA })
        assertTrue(europeState.filteredCities.any { it.id == "london" })

        // Searching globally finds cities even outside currently selected region chip
        viewModel.updateCitySearch("Tokyo")
        val searchState = viewModel.uiState.value
        assertTrue(searchState.filteredCities.any { it.id == "tokyo" })

        // Typing coordinates surfaces parsedCoordinateCity
        viewModel.updateCitySearch("35.6762, 139.6503")
        assertNotNull(viewModel.uiState.value.parsedCoordinateCity)
    }

    @Test
    fun detectCurrentCityFallsBackToLocationManagerAndUpdatesPrayerSchedule() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(context).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val shadowLm = Shadows.shadowOf(locationManager)
        val surabayaLoc = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = -7.2575
            longitude = 112.7521
            accuracy = 12.5f
            time = System.currentTimeMillis()
        }
        shadowLm.setLastKnownLocation(LocationManager.GPS_PROVIDER, surabayaLoc)

        val helper = LocationHelper(context)
        val result = helper.detectCurrentCity()

        assertTrue(result.isSuccess)
        val detected = result.getOrThrow()
        assertTrue(detected.isGps)
        assertEquals(-7.2575, detected.latitude, 0.001)
        assertEquals(112.7521, detected.longitude, 0.001)
        assertEquals(12.5f, detected.accuracyMeters ?: 0f, 0.01f)

        val schedule = AstronomicalPrayerCalculator.calculate(
            date = SimpleDate(2026, 11, 27),
            location = detected,
            method = CalculationMethod.KEMENAG_RI,
            madhhab = AsrMadhhab.SYAFII,
            ihtiyatMinutes = 2,
            enabledReminders = emptySet()
        )
        assertTrue(schedule.entryFor(PrayerType.MAGHRIB) != null)
    }

    @Test
    fun chooseBetterLocationPrioritizesAccuracyAndRecency() {
        val now = System.currentTimeMillis()
        val coarseOld = Location(LocationManager.NETWORK_PROVIDER).apply {
            latitude = -6.2
            longitude = 106.8
            accuracy = 450f
            time = now - 30_000L
        }
        val fineRecent = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = -6.21
            longitude = 106.82
            accuracy = 9f
            time = now - 5_000L
        }
        val muchNewerFix = Location(LocationManager.FUSED_PROVIDER).apply {
            latitude = -6.22
            longitude = 106.83
            accuracy = 25f
            time = now + 200_000L
        }

        assertEquals(fineRecent, LocationHelper.chooseBetterLocation(fineRecent, coarseOld))
        assertEquals(fineRecent, LocationHelper.chooseBetterLocation(coarseOld, fineRecent))
        assertEquals(muchNewerFix, LocationHelper.chooseBetterLocation(muchNewerFix, fineRecent))
    }
}
