package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.domain.CityCatalog
import com.example.domain.CityLocation
import com.example.domain.CityRegion
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.Granularity
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class LocationHelper(private val context: Context) {

    @SuppressLint("MissingPermission")
    suspend fun detectCurrentCity(): Result<CityLocation> = withContext(Dispatchers.IO) {
        try {
            val hasFine = hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)
            val hasCoarse = hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (!hasFine && !hasCoarse) {
                return@withContext Result.failure(
                    IllegalStateException("Izin lokasi belum diberikan. Aktifkan izin lokasi agar GPS dapat mendeteksi posisi Anda.")
                )
            }

            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val locationEnabled = lm?.let { LocationManagerCompat.isLocationEnabled(it) } ?: true

            // Check cached fixes first (instant if fresh and accurate!)
            val warmCached = getBestCachedLocation(lm)
            if (!locationEnabled && warmCached == null) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Layanan lokasi (GPS) perangkat sedang nonaktif. Nyalakan Lokasi di pengaturan cepat HP Anda."
                    )
                )
            }

            val now = System.currentTimeMillis()
            val location: Location? = if (
                warmCached != null &&
                (now - warmCached.time) <= 25_000L &&
                warmCached.hasAccuracy() &&
                warmCached.accuracy <= 35f
            ) {
                warmCached
            } else {
                // Race FusedLocationProviderClient and native LocationManager in parallel
                val liveFix = acquireFastAccurateLiveLocation(
                    lm = lm,
                    hasFine = hasFine,
                    fallbackCandidate = warmCached
                )
                chooseBetterLocation(liveFix, warmCached)
            }

            if (location == null) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Sinyal GPS belum terkunci. Coba lagi di area terbuka atau pilih kota dunia secara manual."
                    )
                )
            }

            val tzHours = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / (1000.0 * 60.0 * 60.0)
            val (cityName, provinceName) = resolveLocationName(location.latitude, location.longitude)
            val accuracyMeters = if (location.hasAccuracy() && location.accuracy > 0f) location.accuracy else null

            Result.success(
                CityLocation(
                    id = "gps_${formatCoordId(location.latitude)}_${formatCoordId(location.longitude)}",
                    name = cityName,
                    province = provinceName,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    timezoneOffsetHours = tzHours,
                    isGps = true,
                    region = inferRegion(location.latitude, location.longitude, null),
                    accuracyMeters = accuracyMeters
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    private suspend fun getBestCachedLocation(lm: LocationManager?): Location? = coroutineScope {
        val lmBest = getBestLocationManagerLastKnown(lm)
        val fusedDeferred = async { fetchFusedLastLocationQuick() }
        val fusedLast = withTimeoutOrNull(450L) { fusedDeferred.await() }
        chooseBetterLocation(fusedLast, lmBest)
    }

    @SuppressLint("MissingPermission")
    private fun getBestLocationManagerLastKnown(lm: LocationManager?): Location? {
        if (lm == null) return null
        return try {
            val providers = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    add(LocationManager.FUSED_PROVIDER)
                }
                add(LocationManager.GPS_PROVIDER)
                add(LocationManager.NETWORK_PROVIDER)
                add(LocationManager.PASSIVE_PROVIDER)
            }
            var best: Location? = null
            for (provider in providers) {
                val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
                best = chooseBetterLocation(loc, best)
            }
            best
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchFusedLastLocationQuick(): Location? {
        return runCatching {
            val client = LocationServices.getFusedLocationProviderClient(context)
            suspendCancellableCoroutine { cont ->
                client.lastLocation
                    .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                    .addOnFailureListener { if (cont.isActive) cont.resume(null) }
            }
        }.getOrNull()
    }

    /**
     * Races Google Play Services FusedLocationProviderClient (active high-accuracy scan + updates)
     * against native LocationManager providers concurrently, accepting the first accurate fix
     * immediately or allowing a brief 1.2s refinement window if only a coarse fix arrived first.
     */
    @SuppressLint("MissingPermission")
    private suspend fun acquireFastAccurateLiveLocation(
        lm: LocationManager?,
        hasFine: Boolean,
        fallbackCandidate: Location?
    ): Location? = coroutineScope {
        val lock = Any()
        var bestLive: Location? = null
        val firstFixSignal = CompletableDeferred<Unit>()
        val highAccuracySignal = CompletableDeferred<Unit>()

        fun onCandidate(loc: Location?) {
            if (loc == null) return
            synchronized(lock) {
                bestLive = chooseBetterLocation(loc, bestLive)
                if (!firstFixSignal.isCompleted) {
                    firstFixSignal.complete(Unit)
                }
                if (loc.hasAccuracy() && loc.accuracy <= 35f && !highAccuracySignal.isCompleted) {
                    highAccuracySignal.complete(Unit)
                }
            }
        }

        val fusedCts = CancellationTokenSource()
        val fusedClient = runCatching {
            LocationServices.getFusedLocationProviderClient(context)
        }.getOrNull()

        val priority = if (hasFine) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY

        // 1. Fused CurrentLocation active request
        val fusedCurrentJob = launch {
            if (fusedClient == null) return@launch
            runCatching {
                val req = CurrentLocationRequest.Builder()
                    .setPriority(priority)
                    .setGranularity(Granularity.GRANULARITY_PERMISSION_LEVEL)
                    .setMaxUpdateAgeMillis(60_000L)
                    .setDurationMillis(4_500L)
                    .build()
                suspendCancellableCoroutine<Location?> { cont ->
                    cont.invokeOnCancellation { fusedCts.cancel() }
                    fusedClient.getCurrentLocation(req, fusedCts.token)
                        .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                }?.let { onCandidate(it) }
            }
        }

        // 2. Fused active location updates stream (handles devices where getCurrentLocation returns null)
        var fusedCallback: LocationCallback? = null
        if (fusedClient != null) {
            runCatching {
                val updateReq = LocationRequest.Builder(priority, 350L)
                    .setMinUpdateIntervalMillis(200L)
                    .setMaxUpdates(3)
                    .build()
                val cb = object : LocationCallback() {
                    override fun onLocationResult(result: LocationResult) {
                        result.lastLocation?.let { onCandidate(it) }
                    }
                }
                fusedCallback = cb
                fusedClient.requestLocationUpdates(updateReq, cb, Looper.getMainLooper())
            }
        }

        // 3. Native LocationManager providers in parallel (GPS + Network + Fused)
        val lmListeners = mutableListOf<LocationListener>()
        if (lm != null) {
            val activeProviders = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    add(LocationManager.FUSED_PROVIDER)
                }
                if (hasFine) add(LocationManager.GPS_PROVIDER)
                add(LocationManager.NETWORK_PROVIDER)
            }.filter { provider ->
                runCatching { lm.isProviderEnabled(provider) }.getOrDefault(false)
            }

            activeProviders.forEach { provider ->
                val listener = LocationListener { loc -> onCandidate(loc) }
                val registered = runCatching {
                    lm.requestLocationUpdates(
                        provider,
                        250L,
                        0f,
                        listener,
                        Looper.getMainLooper()
                    )
                    true
                }.getOrDefault(false)
                if (registered) {
                    lmListeners.add(listener)
                }
            }
        }

        try {
            val hasFreshWarmFallback = fallbackCandidate != null &&
                (System.currentTimeMillis() - fallbackCandidate.time) <= 180_000L
            val initialTimeoutMs = if (hasFreshWarmFallback) 2_500L else 4_500L

            withTimeoutOrNull(initialTimeoutMs) {
                firstFixSignal.await()
            }

            val alreadyAccurate = synchronized(lock) {
                bestLive?.let { it.hasAccuracy() && it.accuracy <= 35f } == true
            }
            if (bestLive != null && !alreadyAccurate && hasFine) {
                // Allow a short refinement window for GNSS/fine lock if only coarse arrived first
                withTimeoutOrNull(1_200L) {
                    highAccuracySignal.await()
                }
            } else if (bestLive == null) {
                // Brief grace period before returning null
                delay(150L)
            }
        } finally {
            fusedCts.cancel()
            fusedCurrentJob.cancel()
            fusedCallback?.let { cb ->
                runCatching { fusedClient?.removeLocationUpdates(cb) }
            }
            if (lm != null) {
                lmListeners.forEach { listener ->
                    runCatching { lm.removeUpdates(listener) }
                }
            }
        }

        synchronized(lock) { bestLive }
    }

    suspend fun searchGlobalLocations(query: String): Result<List<CityLocation>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            return@withContext Result.success(emptyList())
        }
        if (!Geocoder.isPresent()) {
            return@withContext Result.failure(
                IllegalStateException("Layanan Geocoder perangkat tidak tersedia saat ini.")
            )
        }

        try {
            val rawAddresses = geocodeByName(trimmed, Locale.Builder().setLanguage("id").setRegion("ID").build())
                .ifEmpty { geocodeByName(trimmed, Locale.ENGLISH) }

            val results = rawAddresses
                .filter { it.hasLatitude() && it.hasLongitude() }
                .map { addr -> addressToCityLocation(addr, fallbackName = trimmed) }
                .distinctBy { "${it.name.lowercase()}|${it.province.lowercase()}" }

            Result.success(results)
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Gagal mencari lokasi global. Periksa koneksi internet Anda.", e)
            )
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun geocodeByName(query: String, locale: Locale): List<Address> {
        return try {
            val geocoder = Geocoder(context, locale)
            withTimeoutOrNull(4000L) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocationName(query, 8) { list ->
                            if (cont.isActive) cont.resume(list)
                        }
                    }
                } else {
                    geocoder.getFromLocationName(query, 8).orEmpty()
                }
            }.orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun addressToCityLocation(addr: Address, fallbackName: String): CityLocation {
        val primary = addr.locality
            ?: addr.subAdminArea
            ?: addr.adminArea
            ?: addr.featureName
            ?: fallbackName
        val country = addr.countryName
        val admin = addr.adminArea
        val subtitle = listOfNotNull(
            admin?.takeIf { !it.equals(primary, ignoreCase = true) },
            country?.takeIf { !it.equals(primary, ignoreCase = true) }
        ).joinToString(", ").ifBlank {
            country ?: formatCoordinates(addr.latitude, addr.longitude)
        }
        val tzHours = resolveTimezoneOffsetHours(
            countryCode = addr.countryCode,
            latitude = addr.latitude,
            longitude = addr.longitude
        )
        return CityLocation(
            id = "world_${formatCoordId(addr.latitude)}_${formatCoordId(addr.longitude)}",
            name = primary,
            province = subtitle,
            latitude = addr.latitude,
            longitude = addr.longitude,
            timezoneOffsetHours = tzHours,
            isGps = false,
            region = inferRegion(addr.latitude, addr.longitude, addr.countryCode)
        )
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveLocationName(lat: Double, lon: Double): Pair<String, String> {
        val geocoded = geocodeByCoordinates(lat, lon, Locale.Builder().setLanguage("id").setRegion("ID").build(), 1200L)
            ?: geocodeByCoordinates(lat, lon, Locale.ENGLISH, 800L)

        if (geocoded != null) {
            val city = geocoded.locality
                ?: geocoded.subAdminArea
                ?: geocoded.adminArea
                ?: geocoded.countryName
            val province = listOfNotNull(
                geocoded.adminArea?.takeIf { !it.equals(city, ignoreCase = true) },
                geocoded.countryName?.takeIf { !it.equals(city, ignoreCase = true) }
            ).joinToString(", ").ifBlank {
                geocoded.countryName ?: formatCoordinates(lat, lon)
            }
            if (!city.isNullOrBlank()) {
                return city to province
            }
        }

        val nearest = findNearestCatalogCity(lat, lon, maxDistanceKm = 150.0)
        return if (nearest != null) {
            "Sekitar ${nearest.name}" to "${nearest.province} (${formatCoordinates(lat, lon)})"
        } else {
            "Lokasi GPS" to formatCoordinates(lat, lon)
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun geocodeByCoordinates(
        lat: Double,
        lon: Double,
        locale: Locale,
        timeoutMs: Long
    ): Address? {
        if (!Geocoder.isPresent()) return null
        return try {
            val geocoder = Geocoder(context, locale)
            val addresses = withTimeoutOrNull(timeoutMs) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(lat, lon, 1) { list ->
                            if (cont.isActive) cont.resume(list)
                        }
                    }
                } else {
                    geocoder.getFromLocation(lat, lon, 1).orEmpty()
                }
            }.orEmpty()
            addresses.firstOrNull()
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val TWO_MINUTES_MS = 120_000L

        private val COORD_REGEX = Regex(
            "^\\s*([-+]?\\d+(?:\\.\\d+)?)\\s*[,;\\s]\\s*([-+]?\\d+(?:\\.\\d+)?)\\s*$"
        )

        /**
         * Compares two Location fixes by recency and accuracy (follows Android Location quality model).
         */
        fun chooseBetterLocation(candidate: Location?, currentBest: Location?): Location? {
            if (candidate == null) return currentBest
            if (currentBest == null) return candidate

            val timeDelta = candidate.time - currentBest.time
            val isSignificantlyNewer = timeDelta > TWO_MINUTES_MS
            val isSignificantlyOlder = timeDelta < -TWO_MINUTES_MS
            val isNewer = timeDelta > 0

            if (isSignificantlyNewer) return candidate
            if (isSignificantlyOlder) return currentBest

            val accDelta = if (candidate.hasAccuracy() && currentBest.hasAccuracy()) {
                (candidate.accuracy - currentBest.accuracy).toInt()
            } else {
                0
            }
            val isMoreAccurate = accDelta < 0
            val isLessAccurate = accDelta > 0
            val isSignificantlyLessAccurate = accDelta > 150
            val isFromSameProvider = candidate.provider == currentBest.provider

            return when {
                isMoreAccurate -> candidate
                isNewer && !isLessAccurate -> candidate
                isNewer && !isSignificantlyLessAccurate && isFromSameProvider -> candidate
                else -> currentBest
            }
        }

        fun formatCoordId(value: Double): String =
            String.format(Locale.US, "%.4f", value)

        fun formatCoordinates(lat: Double, lon: Double): String {
            val latDir = if (lat >= 0) "LU" else "LS"
            val lonDir = if (lon >= 0) "BT" else "BB"
            return String.format(
                Locale.US,
                "%.2f° %s, %.2f° %s",
                kotlin.math.abs(lat),
                latDir,
                kotlin.math.abs(lon),
                lonDir
            )
        }

        fun parseCoordinatesInput(input: String): CityLocation? {
            val match = COORD_REGEX.matchEntire(input) ?: return null
            val lat = match.groupValues[1].toDoubleOrNull() ?: return null
            val lon = match.groupValues[2].toDoubleOrNull() ?: return null
            if (lat !in -85.0..85.0 || lon !in -180.0..180.0) return null

            val nearest = findNearestCatalogCity(lat, lon, maxDistanceKm = 180.0)
            val tzHours = resolveTimezoneOffsetHours(
                countryCode = null,
                latitude = lat,
                longitude = lon
            )
            val displayName = if (nearest != null) {
                "Sekitar ${nearest.name}"
            } else {
                "Koordinat ${formatCoordinates(lat, lon)}"
            }
            val displaySub = if (nearest != null) {
                "${nearest.province} • ${formatCoordinates(lat, lon)}"
            } else {
                "Lokasi Koordinat Bebas"
            }

            return CityLocation(
                id = "coord_${formatCoordId(lat)}_${formatCoordId(lon)}",
                name = displayName,
                province = displaySub,
                latitude = lat,
                longitude = lon,
                timezoneOffsetHours = tzHours,
                isGps = false,
                region = inferRegion(lat, lon, null)
            )
        }

        fun buildCustomCoordinateLocation(
            customLabel: String,
            latitude: Double,
            longitude: Double,
            timezoneOffsetHours: Double
        ): CityLocation {
            val clampedLat = latitude.coerceIn(-85.0, 85.0)
            val clampedLon = longitude.coerceIn(-180.0, 180.0)
            val nearest = findNearestCatalogCity(clampedLat, clampedLon, maxDistanceKm = 180.0)
            val label = customLabel.trim().ifEmpty {
                nearest?.let { "Sekitar ${it.name}" } ?: "Lokasi Koordinat"
            }
            val province = nearest?.let { "${it.province} • ${formatCoordinates(clampedLat, clampedLon)}" }
                ?: formatCoordinates(clampedLat, clampedLon)

            return CityLocation(
                id = "custom_${formatCoordId(clampedLat)}_${formatCoordId(clampedLon)}",
                name = label,
                province = province,
                latitude = clampedLat,
                longitude = clampedLon,
                timezoneOffsetHours = timezoneOffsetHours.coerceIn(-12.0, 14.0),
                isGps = false,
                region = inferRegion(clampedLat, clampedLon, null)
            )
        }

        fun resolveTimezoneOffsetHours(
            countryCode: String?,
            latitude: Double,
            longitude: Double
        ): Double {
            val tzId = resolveTimeZoneId(countryCode?.uppercase(Locale.US), latitude, longitude)
            if (tzId != null) {
                val tz = TimeZone.getTimeZone(tzId)
                return tz.getOffset(System.currentTimeMillis()) / 3_600_000.0
            }
            val nearest = findNearestCatalogCity(latitude, longitude, maxDistanceKm = 300.0)
            if (nearest != null) {
                return nearest.timezoneOffsetHours
            }
            return (longitude / 15.0).roundToInt().toDouble().coerceIn(-12.0, 14.0)
        }

        private fun resolveTimeZoneId(
            countryCode: String?,
            lat: Double,
            lon: Double
        ): String? {
            if (countryCode.isNullOrBlank()) return null
            return when (countryCode) {
                "ID" -> when {
                    lon < 114.2 -> "Asia/Jakarta"
                    lon < 126.2 -> "Asia/Makassar"
                    else -> "Asia/Jayapura"
                }
                "MY" -> if (lon < 108.0) "Asia/Kuala_Lumpur" else "Asia/Kuching"
                "SG" -> "Asia/Singapore"
                "BN" -> "Asia/Brunei"
                "TH" -> "Asia/Bangkok"
                "VN" -> "Asia/Ho_Chi_Minh"
                "KH" -> "Asia/Phnom_Penh"
                "LA" -> "Asia/Vientiane"
                "MM" -> "Asia/Yangon"
                "PH" -> "Asia/Manila"
                "TL" -> "Asia/Dili"
                "SA" -> "Asia/Riyadh"
                "AE" -> "Asia/Dubai"
                "QA" -> "Asia/Qatar"
                "KW" -> "Asia/Kuwait"
                "BH" -> "Asia/Bahrain"
                "OM" -> "Asia/Muscat"
                "YE" -> "Asia/Aden"
                "JO" -> "Asia/Amman"
                "PS", "IL" -> "Asia/Jerusalem"
                "LB" -> "Asia/Beirut"
                "SY" -> "Asia/Damascus"
                "IQ" -> "Asia/Baghdad"
                "IR" -> "Asia/Tehran"
                "TR" -> "Europe/Istanbul"
                "AZ" -> "Asia/Baku"
                "UZ" -> "Asia/Tashkent"
                "KZ" -> if (lon < 55.0) "Asia/Aqtobe" else "Asia/Almaty"
                "KG" -> "Asia/Bishkek"
                "TJ" -> "Asia/Dushanbe"
                "TM" -> "Asia/Ashgabat"
                "AF" -> "Asia/Kabul"
                "PK" -> "Asia/Karachi"
                "IN" -> "Asia/Kolkata"
                "BD" -> "Asia/Dhaka"
                "LK" -> "Asia/Colombo"
                "MV" -> "Indian/Maldives"
                "NP" -> "Asia/Kathmandu"
                "JP" -> "Asia/Tokyo"
                "KR" -> "Asia/Seoul"
                "CN" -> "Asia/Shanghai"
                "HK" -> "Asia/Hong_Kong"
                "TW" -> "Asia/Taipei"
                "MN" -> "Asia/Ulaanbaatar"
                "GB" -> "Europe/London"
                "IE" -> "Europe/Dublin"
                "PT" -> "Europe/Lisbon"
                "IS" -> "Atlantic/Reykjavik"
                "FR" -> "Europe/Paris"
                "DE" -> "Europe/Berlin"
                "NL" -> "Europe/Amsterdam"
                "BE" -> "Europe/Brussels"
                "ES" -> "Europe/Madrid"
                "IT" -> "Europe/Rome"
                "CH" -> "Europe/Zurich"
                "AT" -> "Europe/Vienna"
                "SE" -> "Europe/Stockholm"
                "NO" -> "Europe/Oslo"
                "DK" -> "Europe/Copenhagen"
                "FI" -> "Europe/Helsinki"
                "PL" -> "Europe/Warsaw"
                "CZ" -> "Europe/Prague"
                "HU" -> "Europe/Budapest"
                "BA" -> "Europe/Sarajevo"
                "GR" -> "Europe/Athens"
                "RO" -> "Europe/Bucharest"
                "UA" -> "Europe/Kyiv"
                "RU" -> when {
                    lon < 45.0 -> "Europe/Moscow"
                    lon < 70.0 -> "Asia/Yekaterinburg"
                    lon < 95.0 -> "Asia/Novosibirsk"
                    lon < 120.0 -> "Asia/Irkutsk"
                    else -> "Asia/Vladivostok"
                }
                "US" -> when {
                    lon < -150.0 -> "Pacific/Honolulu"
                    lat > 52.0 && lon < -130.0 -> "America/Anchorage"
                    lon < -114.5 -> "America/Los_Angeles"
                    lon < -102.0 -> "America/Denver"
                    lon < -85.0 -> "America/Chicago"
                    else -> "America/New_York"
                }
                "CA" -> when {
                    lon < -114.0 -> "America/Vancouver"
                    lon < -101.0 -> "America/Edmonton"
                    lon < -90.0 -> "America/Winnipeg"
                    else -> "America/Toronto"
                }
                "MX" -> when {
                    lon < -110.0 -> "America/Tijuana"
                    else -> "America/Mexico_City"
                }
                "CO" -> "America/Bogota"
                "PE" -> "America/Lima"
                "CL" -> "America/Santiago"
                "AR" -> "America/Argentina/Buenos_Aires"
                "BR" -> when {
                    lon < -60.0 -> "America/Manaus"
                    else -> "America/Sao_Paulo"
                }
                "EG" -> "Africa/Cairo"
                "MA" -> "Africa/Casablanca"
                "DZ" -> "Africa/Algiers"
                "TN" -> "Africa/Tunis"
                "LY" -> "Africa/Tripoli"
                "SD" -> "Africa/Khartoum"
                "ET" -> "Africa/Addis_Ababa"
                "KE" -> "Africa/Nairobi"
                "TZ" -> "Africa/Dar_es_Salaam"
                "UG" -> "Africa/Kampala"
                "NG" -> "Africa/Lagos"
                "SN" -> "Africa/Dakar"
                "GH" -> "Africa/Accra"
                "ZA" -> "Africa/Johannesburg"
                "AU" -> when {
                    lon < 129.0 -> "Australia/Perth"
                    lon < 141.0 -> if (lat < -26.0) "Australia/Adelaide" else "Australia/Darwin"
                    lat > -29.0 -> "Australia/Brisbane"
                    else -> "Australia/Sydney"
                }
                "NZ" -> "Pacific/Auckland"
                "PG" -> "Pacific/Port_Moresby"
                "FJ" -> "Pacific/Fiji"
                else -> null
            }
        }

        private fun inferRegion(lat: Double, lon: Double, countryCode: String?): CityRegion {
            val cc = countryCode?.uppercase(Locale.US)
            if (cc == "ID") return CityRegion.INDONESIA
            if (lat in -11.5..6.5 && lon in 94.5..141.5 && cc == null) return CityRegion.INDONESIA
            return when {
                lon < -28.0 -> CityRegion.AMERIKA
                lat >= 35.0 && lon in -25.0..60.0 && cc !in setOf("TR", "MA", "DZ", "TN", "EG") -> CityRegion.EROPA
                (lat < 36.0 && lon in -20.0..52.0 && cc !in setOf("SA", "AE", "QA", "KW", "BH", "OM", "YE", "JO", "PS", "IL", "LB", "SY", "IQ", "IR")) ||
                    (lat < -10.0 && lon > 110.0) -> CityRegion.AFRIKA_OSEANIA
                else -> CityRegion.ASIA_TIMUR_TENGAH
            }
        }

        fun findNearestCatalogCity(
            lat: Double,
            lon: Double,
            maxDistanceKm: Double = Double.MAX_VALUE
        ): CityLocation? {
            var bestCity: CityLocation? = null
            var bestDist = Double.MAX_VALUE
            for (city in CityCatalog.cities) {
                val dist = haversineKm(lat, lon, city.latitude, city.longitude)
                if (dist < bestDist) {
                    bestDist = dist
                    bestCity = city
                }
            }
            return if (bestDist <= maxDistanceKm) bestCity else null
        }

        internal fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return r * c
        }
    }
}
