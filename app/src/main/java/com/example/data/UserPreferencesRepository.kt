package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AsrMadhhab
import com.example.domain.CalculationMethod
import com.example.domain.CityCatalog
import com.example.domain.CityLocation
import com.example.domain.PrayerType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "waktu_ibadah_prefs")

val DEFAULT_WAJIB_REMINDERS: Set<String> = setOf(
    PrayerType.SUBUH.name,
    PrayerType.DZUHUR.name,
    PrayerType.ASHAR.name,
    PrayerType.MAGHRIB.name,
    PrayerType.ISYA.name
)

enum class ThemeMode(val label: String, val subtitle: String) {
    SYSTEM("Sistem", "Ikuti perangkat"),
    LIGHT("Terang", "Mode siang"),
    DARK("Gelap", "Mode malam")
}

data class UserPreferences(
    val location: CityLocation = CityCatalog.defaultCity,
    val calculationMethod: CalculationMethod = CalculationMethod.KEMENAG_RI,
    val madhhab: AsrMadhhab = AsrMadhhab.SYAFII,
    val ihtiyatMinutes: Int = 2,
    val hijriOffsetDays: Int = 0,
    val enabledPrayerReminders: Set<String> = DEFAULT_WAJIB_REMINDERS,
    val sahurReminderEnabled: Boolean = false,
    val autoGpsEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val CITY_ID = stringPreferencesKey("city_id")
        val CITY_NAME = stringPreferencesKey("city_name")
        val CITY_PROVINCE = stringPreferencesKey("city_province")
        val CITY_LAT = doublePreferencesKey("city_lat")
        val CITY_LON = doublePreferencesKey("city_lon")
        val CITY_TZ = doublePreferencesKey("city_tz")
        val CITY_IS_GPS = booleanPreferencesKey("city_is_gps")
        val CALC_METHOD = stringPreferencesKey("calc_method")
        val MADHHAB = stringPreferencesKey("madhhab")
        val IHTIYAT = intPreferencesKey("ihtiyat_minutes")
        val HIJRI_OFFSET = intPreferencesKey("hijri_offset_days")
        val REMINDERS = stringSetPreferencesKey("enabled_reminders")
        val SAHUR_REMINDER = booleanPreferencesKey("sahur_reminder_enabled")
        val AUTO_GPS = booleanPreferencesKey("auto_gps_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val default = CityCatalog.defaultCity
        val city = CityLocation(
            id = prefs[Keys.CITY_ID] ?: default.id,
            name = prefs[Keys.CITY_NAME] ?: default.name,
            province = prefs[Keys.CITY_PROVINCE] ?: default.province,
            latitude = prefs[Keys.CITY_LAT] ?: default.latitude,
            longitude = prefs[Keys.CITY_LON] ?: default.longitude,
            timezoneOffsetHours = prefs[Keys.CITY_TZ] ?: default.timezoneOffsetHours,
            isGps = prefs[Keys.CITY_IS_GPS] ?: false
        )

        val method = prefs[Keys.CALC_METHOD]?.let { name ->
            CalculationMethod.entries.find { it.name == name }
        } ?: CalculationMethod.KEMENAG_RI

        val madhhab = prefs[Keys.MADHHAB]?.let { name ->
            AsrMadhhab.entries.find { it.name == name }
        } ?: AsrMadhhab.SYAFII

        val themeMode = prefs[Keys.THEME_MODE]?.let { name ->
            ThemeMode.entries.find { it.name == name }
        } ?: ThemeMode.SYSTEM

        UserPreferences(
            location = city,
            calculationMethod = method,
            madhhab = madhhab,
            ihtiyatMinutes = prefs[Keys.IHTIYAT] ?: 2,
            hijriOffsetDays = prefs[Keys.HIJRI_OFFSET] ?: 0,
            enabledPrayerReminders = prefs[Keys.REMINDERS] ?: DEFAULT_WAJIB_REMINDERS,
            sahurReminderEnabled = prefs[Keys.SAHUR_REMINDER] ?: false,
            autoGpsEnabled = prefs[Keys.AUTO_GPS] ?: true,
            themeMode = themeMode
        )
    }

    suspend fun saveLocation(location: CityLocation) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CITY_ID] = location.id
            prefs[Keys.CITY_NAME] = location.name
            prefs[Keys.CITY_PROVINCE] = location.province
            prefs[Keys.CITY_LAT] = location.latitude
            prefs[Keys.CITY_LON] = location.longitude
            prefs[Keys.CITY_TZ] = location.timezoneOffsetHours
            prefs[Keys.CITY_IS_GPS] = location.isGps
            prefs[Keys.AUTO_GPS] = location.isGps
        }
    }

    suspend fun setAutoGpsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_GPS] = enabled }
    }

    suspend fun saveCalculationMethod(method: CalculationMethod) {
        context.dataStore.edit { it[Keys.CALC_METHOD] = method.name }
    }

    suspend fun saveMadhhab(madhhab: AsrMadhhab) {
        context.dataStore.edit { it[Keys.MADHHAB] = madhhab.name }
    }

    suspend fun saveIhtiyatMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.IHTIYAT] = minutes.coerceIn(0, 5) }
    }

    suspend fun saveHijriOffsetDays(offset: Int) {
        context.dataStore.edit { it[Keys.HIJRI_OFFSET] = offset.coerceIn(-2, 2) }
    }

    suspend fun togglePrayerReminder(type: PrayerType, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.REMINDERS] ?: DEFAULT_WAJIB_REMINDERS).toMutableSet()
            if (enabled) current.add(type.name) else current.remove(type.name)
            prefs[Keys.REMINDERS] = current
        }
    }

    suspend fun setAllWajibPrayerReminders(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.REMINDERS] ?: DEFAULT_WAJIB_REMINDERS).toMutableSet()
            if (enabled) {
                current.addAll(DEFAULT_WAJIB_REMINDERS)
            } else {
                current.removeAll(DEFAULT_WAJIB_REMINDERS)
            }
            prefs[Keys.REMINDERS] = current
        }
    }

    suspend fun setAllPrayerReminders(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REMINDERS] = if (enabled) {
                PrayerType.entries.map { it.name }.toSet()
            } else {
                emptySet()
            }
        }
    }

    suspend fun saveSahurReminder(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SAHUR_REMINDER] = enabled }
    }

    suspend fun saveThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }
}
