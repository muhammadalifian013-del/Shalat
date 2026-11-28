package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.semantics.semantics
import androidx.glance.semantics.testTag
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.MainActivity
import com.example.R
import com.example.data.UserPreferences
import com.example.data.UserPreferencesRepository
import com.example.domain.PrayerSnapshotHelper
import com.example.domain.PrayerTimeEntry
import com.example.domain.PrayerType
import com.example.domain.PrayerWidgetSnapshot
import com.example.notifications.PrayerAlarmScheduler
import com.example.ui.theme.BrassGoldLight
import com.example.ui.theme.DarkColorScheme
import com.example.ui.theme.LightColorScheme
import com.example.ui.theme.MistLight
import kotlinx.coroutines.flow.first

object WaktuIbadahWidgetColorScheme {
    val colors = ColorProviders(
        light = LightColorScheme,
        dark = DarkColorScheme
    )
}

class PrayerScheduleWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, MEDIUM_SIZE, EXPANDED_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        val prefs = runCatching {
            UserPreferencesRepository(appContext).preferencesFlow.first()
        }.getOrDefault(UserPreferences())

        val snapshot = PrayerSnapshotHelper.computeSnapshot(prefs, System.currentTimeMillis())

        runCatching {
            PrayerAlarmScheduler(appContext).scheduleWidgetRefreshAt(snapshot.nextTransitionTriggerMillis)
        }

        provideContent {
            // Observe revision so manual refresh and preference updates always trigger recomposition
            val revision = currentState<Preferences>()[KEY_REVISION] ?: 0
            val size = LocalSize.current
            GlanceTheme(colors = WaktuIbadahWidgetColorScheme.colors) {
                PrayerWidgetContent(
                    snapshot = snapshot,
                    size = size,
                    revision = revision
                )
            }
        }
    }

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable
    ) {
        val fallback = RemoteViews(context.packageName, R.layout.widget_prayer_preview)
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }

    companion object {
        val KEY_REVISION = intPreferencesKey("widget_revision")
        val COMPACT_SIZE = DpSize(140.dp, 100.dp)
        val MEDIUM_SIZE = DpSize(240.dp, 110.dp)
        val EXPANDED_SIZE = DpSize(240.dp, 210.dp)
    }
}

class RefreshPrayerWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        PrayerWidgetUpdater.updateAll(context.applicationContext)
    }
}

@Composable
fun PrayerWidgetContent(
    snapshot: PrayerWidgetSnapshot,
    size: DpSize,
    revision: Int = 0
) {
    val isCompact = size.width < 210.dp
    val isExpanded = size.height >= 190.dp && !isCompact

    val heroPrimaryTextColor = ColorProvider(day = Color.White, night = MistLight)
    val heroAccentColor = ColorProvider(day = BrassGoldLight, night = BrassGoldLight)
    val heroMutedColor = ColorProvider(day = Color(0xFFDDEEE7), night = Color(0xFFC1D8CF))

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg_surface))
            .clickable(actionStartActivity<MainActivity>())
            .padding(if (isCompact) 10.dp else 14.dp)
            .semantics { testTag = "widget_root_rev_$revision" }
    ) {
        // Header Row: City + Date/Hijri + Refresh button
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_location),
                contentDescription = "Lokasi",
                colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
                modifier = GlanceModifier.size(if (isCompact) 14.dp else 16.dp)
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            Text(
                text = snapshot.locationName,
                maxLines = 1,
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = if (isCompact) 12.sp else 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier
                    .defaultWeight()
                    .semantics { testTag = "widget_location_name" }
            )
            if (!isCompact) {
                Text(
                    text = snapshot.hijriLabel,
                    maxLines = 1,
                    style = TextStyle(
                        color = GlanceTheme.colors.secondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = GlanceModifier
                        .padding(end = 6.dp)
                        .semantics { testTag = "widget_hijri_date" }
                )
            }
            Box(
                modifier = GlanceModifier
                    .size(28.dp)
                    .clickable(actionRunCallback<RefreshPrayerWidgetAction>())
                    .semantics { testTag = "widget_refresh_btn" },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_refresh),
                    contentDescription = "Perbarui jadwal sholat",
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurfaceVariant),
                    modifier = GlanceModifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(if (isCompact) 6.dp else 8.dp))

        if (isCompact) {
            // Compact 2x2 Layout: Hero Next Prayer Box filling available height
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .background(ImageProvider(R.drawable.widget_bg_hero))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SHOLAT BERIKUTNYA",
                    maxLines = 1,
                    style = TextStyle(
                        color = heroAccentColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = snapshot.nextPrayer.displayName,
                    maxLines = 1,
                    style = TextStyle(
                        color = heroPrimaryTextColor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = GlanceModifier.semantics { testTag = "widget_next_prayer_name" }
                )
                Text(
                    text = snapshot.nextPrayerTimeText,
                    maxLines = 1,
                    style = TextStyle(
                        color = heroAccentColor,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    ),
                    modifier = GlanceModifier.semantics { testTag = "widget_next_prayer_time" }
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = snapshot.remainingLabel,
                    maxLines = 1,
                    style = TextStyle(
                        color = heroMutedColor,
                        fontSize = 11.sp
                    ),
                    modifier = GlanceModifier.semantics { testTag = "widget_remaining_label" }
                )
            }
        } else {
            // Medium / Expanded Hero Banner
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(ImageProvider(R.drawable.widget_bg_hero))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = if (isExpanded) {
                            "SHOLAT BERIKUTNYA • ${snapshot.dateLabel.uppercase()}"
                        } else {
                            "SHOLAT BERIKUTNYA"
                        },
                        maxLines = 1,
                        style = TextStyle(
                            color = heroAccentColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = "${snapshot.nextPrayer.displayName} • ${snapshot.remainingLabel}",
                        maxLines = 1,
                        style = TextStyle(
                            color = heroPrimaryTextColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.semantics { testTag = "widget_next_prayer_name" }
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Text(
                    text = snapshot.nextPrayerTimeText,
                    maxLines = 1,
                    style = TextStyle(
                        color = heroAccentColor,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    ),
                    modifier = GlanceModifier.semantics { testTag = "widget_next_prayer_time" }
                )
            }

            Spacer(modifier = GlanceModifier.height(8.dp))

            if (!isExpanded) {
                // Medium 4x2: 5 Wajib Prayer Chips in one clean row
                Row(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    snapshot.wajibEntries.forEachIndexed { index, entry ->
                        val isNext = entry.type == snapshot.nextPrayer
                        WidgetPrayerChip(
                            entry = entry,
                            isHighlighted = isNext,
                            modifier = GlanceModifier
                                .defaultWeight()
                                .padding(end = if (index < snapshot.wajibEntries.lastIndex) 4.dp else 0.dp)
                        )
                    }
                }
            } else {
                // Expanded 4x3 / 4x4: Optional Fasting Info Pill + 6-slot Prayer Grid (Imsak + 5 Wajib)
                val fastingTitle = snapshot.fastingBadgeTitle
                if (fastingTitle != null) {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .background(ImageProvider(R.drawable.widget_bg_chip))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_crescent),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(GlanceTheme.colors.secondary),
                            modifier = GlanceModifier.size(14.dp)
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Text(
                            text = "Hari ini: $fastingTitle",
                            maxLines = 1,
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurface,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            modifier = GlanceModifier.semantics { testTag = "widget_fasting_banner" }
                        )
                    }
                    Spacer(modifier = GlanceModifier.height(8.dp))
                }

                val gridEntries = snapshot.todayEntries.filter {
                    it.type == PrayerType.IMSAK || it.type.isWajib
                }
                val rows = gridEntries.chunked(3)
                Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                    rows.forEachIndexed { rowIdx, rowItems ->
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .padding(bottom = if (rowIdx < rows.lastIndex) 6.dp else 0.dp)
                        ) {
                            rowItems.forEachIndexed { colIdx, entry ->
                                val isNext = entry.type == snapshot.nextPrayer
                                WidgetPrayerTile(
                                    entry = entry,
                                    isHighlighted = isNext,
                                    modifier = GlanceModifier
                                        .defaultWeight()
                                        .padding(end = if (colIdx < rowItems.lastIndex) 6.dp else 0.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetPrayerChip(
    entry: PrayerTimeEntry,
    isHighlighted: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val bgRes = if (isHighlighted) R.drawable.widget_bg_chip_active else R.drawable.widget_bg_chip
    val labelColor = if (isHighlighted) GlanceTheme.colors.primary else GlanceTheme.colors.onSurfaceVariant
    val timeColor = if (isHighlighted) GlanceTheme.colors.primary else GlanceTheme.colors.onSurface

    Column(
        modifier = modifier
            .background(ImageProvider(bgRes))
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .semantics { testTag = "widget_chip_${entry.type.name}" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = entry.type.displayName,
            maxLines = 1,
            style = TextStyle(
                color = labelColor,
                fontSize = 10.sp,
                fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium
            )
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = entry.formattedTime,
            maxLines = 1,
            style = TextStyle(
                color = timeColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        )
    }
}

@Composable
private fun WidgetPrayerTile(
    entry: PrayerTimeEntry,
    isHighlighted: Boolean,
    modifier: GlanceModifier = GlanceModifier
) {
    val bgRes = if (isHighlighted) R.drawable.widget_bg_chip_active else R.drawable.widget_bg_chip
    val labelColor = if (isHighlighted) GlanceTheme.colors.primary else GlanceTheme.colors.onSurfaceVariant
    val timeColor = if (isHighlighted) GlanceTheme.colors.primary else GlanceTheme.colors.onSurface

    Column(
        modifier = modifier
            .background(ImageProvider(bgRes))
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .semantics { testTag = "widget_tile_${entry.type.name}" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = entry.type.displayName,
            maxLines = 1,
            style = TextStyle(
                color = labelColor,
                fontSize = 11.sp,
                fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium
            )
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = entry.formattedTime,
            maxLines = 1,
            style = TextStyle(
                color = timeColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        )
    }
}
