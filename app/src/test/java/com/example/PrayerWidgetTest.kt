package com.example

import android.content.Context
import android.content.Intent
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.assertHasText
import androidx.glance.testing.unit.hasTestTag
import androidx.test.core.app.ApplicationProvider
import com.example.data.UserPreferences
import com.example.domain.CityCatalog
import com.example.domain.PrayerSnapshotHelper
import com.example.domain.PrayerType
import com.example.domain.PrayerWidgetSnapshot
import com.example.widget.PrayerScheduleWidget
import com.example.widget.PrayerWidgetContent
import com.example.widget.WaktuIbadahWidgetColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrayerWidgetTest {

    private fun middaySnapshot(): PrayerWidgetSnapshot {
        val prefs = UserPreferences(location = CityCatalog.defaultCity)
        val middayUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.NOVEMBER, 27, 6, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return PrayerSnapshotHelper.computeSnapshot(prefs, middayUtc)
    }

    @Test
    fun `snapshot computes next prayer and tomorrow subuh rollover`() {
        val jakarta = CityCatalog.defaultCity // UTC+7
        val prefs = UserPreferences(location = jakarta)

        // 13:00 WIB -> UTC 06:00 -> next prayer is Ashar
        val middayUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.NOVEMBER, 27, 6, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val middaySnap = PrayerSnapshotHelper.computeSnapshot(prefs, middayUtc)
        assertEquals(PrayerType.ASHAR, middaySnap.nextPrayer)
        assertFalse(middaySnap.isNextPrayerTomorrow)
        assertEquals(5, middaySnap.wajibEntries.size)
        assertTrue(middaySnap.nextTransitionTriggerMillis > middayUtc)

        // 23:30 WIB -> UTC 16:30 -> after Isya, next prayer is Subuh tomorrow
        val nightUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.NOVEMBER, 27, 16, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val nightSnap = PrayerSnapshotHelper.computeSnapshot(prefs, nightUtc)
        assertEquals(PrayerType.SUBUH, nightSnap.nextPrayer)
        assertTrue(nightSnap.isNextPrayerTomorrow)
        assertTrue(nightSnap.remainingLabel.contains("Besok"))
    }

    @Test
    fun `widget receiver is registered in manifest`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = Intent("android.appwidget.action.APPWIDGET_UPDATE").apply {
            setPackage(context.packageName)
        }
        val receivers = context.packageManager.queryBroadcastReceivers(intent, 0)
        assertTrue(receivers.any { it.activityInfo.name.endsWith("PrayerWidgetReceiver") })
    }

    @Test
    fun `glance widget renders compact layout`() = runGlanceAppWidgetUnitTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = middaySnapshot()

        setContext(context)
        setAppWidgetSize(PrayerScheduleWidget.COMPACT_SIZE)
        provideComposable {
            GlanceTheme(colors = WaktuIbadahWidgetColorScheme.colors) {
                PrayerWidgetContent(snapshot = snapshot, size = PrayerScheduleWidget.COMPACT_SIZE)
            }
        }
        onNode(hasTestTag("widget_location_name")).assertHasText("Jakarta")
        onNode(hasTestTag("widget_next_prayer_name")).assertHasText("Ashar")
        onNode(hasTestTag("widget_next_prayer_time")).assertHasText(snapshot.nextPrayerTimeText)
    }

    @Test
    fun `glance widget renders medium layout`() = runGlanceAppWidgetUnitTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = middaySnapshot()

        setContext(context)
        setAppWidgetSize(PrayerScheduleWidget.MEDIUM_SIZE)
        provideComposable {
            GlanceTheme(colors = WaktuIbadahWidgetColorScheme.colors) {
                PrayerWidgetContent(snapshot = snapshot, size = PrayerScheduleWidget.MEDIUM_SIZE)
            }
        }
        onNode(hasTestTag("widget_location_name")).assertHasText("Jakarta")
        onNode(hasTestTag("widget_hijri_date")).assertHasText(snapshot.hijriLabel)
        onNode(hasTestTag("widget_chip_SUBUH")).assertExists()
        onNode(hasTestTag("widget_chip_ISYA")).assertExists()
    }

    @Test
    fun `glance widget renders expanded layout`() = runGlanceAppWidgetUnitTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = middaySnapshot()

        setContext(context)
        setAppWidgetSize(PrayerScheduleWidget.EXPANDED_SIZE)
        provideComposable {
            GlanceTheme(colors = WaktuIbadahWidgetColorScheme.colors) {
                PrayerWidgetContent(snapshot = snapshot, size = PrayerScheduleWidget.EXPANDED_SIZE)
            }
        }
        onNode(hasTestTag("widget_tile_IMSAK")).assertExists()
        onNode(hasTestTag("widget_tile_MAGHRIB")).assertExists()
    }
}
