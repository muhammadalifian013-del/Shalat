package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.domain.FastingType
import com.example.domain.PrayerType
import com.example.domain.RamadhanPeriod
import com.example.domain.UpcomingFastingDay
import com.example.ui.theme.BrassGoldLight
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun FastingScreen(
    state: MainUiState,
    onSelectFilter: (FastingFilter) -> Unit,
    onToggleSahurReminder: () -> Unit,
    onSelectFastingDay: (UpcomingFastingDay) -> Unit,
    onOpenRamadhanNiat: () -> Unit,
    onJumpToRamadhanCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleSahurReminder()
        }
    }

    val handleSahurToggle: () -> Unit = {
        val enabling = !state.preferences.sahurReminderEnabled
        if (enabling && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                onToggleSahurReminder()
            }
        } else {
            onToggleSahurReminder()
        }
    }

    val filteredDays = when (state.fastingFilter) {
        FastingFilter.WAJIB -> state.ramadhanDays
        FastingFilter.SEMUA -> state.upcomingFastingDays
        FastingFilter.SUNNAH -> state.upcomingFastingDays.filter { day ->
            day.primaryFasting.type == FastingType.SUNNAH_UTAMA ||
                day.primaryFasting.type == FastingType.SUNNAH_RUTIN
        }
        FastingFilter.DIHARAMKAN -> state.upcomingFastingDays.filter { day ->
            day.primaryFasting.type == FastingType.DIHARAMKAN
        }
    }
    val sectionTitle = if (state.fastingFilter == FastingFilter.WAJIB) {
        "Jadwal Puasa Ramadhan ${state.ramadhanPeriod.hijriYear} H (${state.ramadhanPeriod.totalDays} Hari)"
    } else {
        "Jadwal Puasa 60 Hari Mendatang"
    }
    val firstRamadhanDay = state.ramadhanDays.firstOrNull()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "fasting_hero") {
                FastingHeroCard(
                    state = state,
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(MotionSpec.CONTENT_FADE_MS),
                        fadeOutSpec = tween(MotionSpec.TAB_EXIT_MS),
                        placementSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                    )
                )
            }

            item(key = "sahur_reminder") {
                SahurReminderCard(
                    enabled = state.preferences.sahurReminderEnabled,
                    imsakTime = state.todaySchedule.entryFor(PrayerType.IMSAK)?.formattedTime ?: "--:--",
                    onToggle = handleSahurToggle,
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(MotionSpec.CONTENT_FADE_MS),
                        fadeOutSpec = tween(MotionSpec.TAB_EXIT_MS),
                        placementSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                    )
                )
            }

            item(key = "ramadhan_spotlight") {
                RamadhanSpotlightCard(
                    ramadhan = state.ramadhanPeriod,
                    day1Imsak = firstRamadhanDay?.imsakTime ?: "--:--",
                    day1Maghrib = firstRamadhanDay?.maghribTime ?: "--:--",
                    onOpenNiat = onOpenRamadhanNiat,
                    onViewCalendar = onJumpToRamadhanCalendar,
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(MotionSpec.CONTENT_FADE_MS),
                        fadeOutSpec = tween(MotionSpec.TAB_EXIT_MS),
                        placementSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                    )
                )
            }

            item(key = "fasting_filter_header") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(MotionSpec.CONTENT_FADE_MS),
                        fadeOutSpec = tween(MotionSpec.TAB_EXIT_MS),
                        placementSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                    )
                ) {
                    Text(
                        text = sectionTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FastingFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = state.fastingFilter == filter,
                                onClick = { onSelectFilter(filter) },
                                label = {
                                    Text(
                                        if (filter == FastingFilter.WAJIB) "Wajib (Ramadhan)" else filter.label
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("fasting_filter_${filter.name}")
                            )
                        }
                    }
                }
            }

            if (filteredDays.isEmpty()) {
                item(key = "fasting_empty") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = tween(MotionSpec.CONTENT_FADE_MS),
                                fadeOutSpec = tween(MotionSpec.TAB_EXIT_MS),
                                placementSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Outlined.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Tidak ada jadwal untuk kategori ini dalam 60 hari ke depan.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredDays, key = { "${it.date.year}-${it.date.month}-${it.date.day}" }) { item ->
                    UpcomingFastingCard(
                        item = item,
                        isToday = item.date == state.todayDate,
                        onClick = { onSelectFastingDay(item) },
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(MotionSpec.CONTENT_FADE_MS),
                            fadeOutSpec = tween(MotionSpec.TAB_EXIT_MS),
                            placementSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                        )
                    )
                }
            }

            item(key = "fasting_spacer") { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun RamadhanSpotlightCard(
    ramadhan: RamadhanPeriod,
    day1Imsak: String,
    day1Maghrib: String,
    onOpenNiat: () -> Unit,
    onViewCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ramadhan_spotlight_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PUASA WAJIB • RAMADHAN ${ramadhan.hijriYear} H",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = if (ramadhan.isOngoing) {
                            "Hari ke-${ramadhan.currentDayOfRamadhan} / ${ramadhan.totalDays}"
                        } else {
                            "${ramadhan.daysUntilStart} hari lagi"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Ramadhan ${ramadhan.hijriYear} H (${ramadhan.totalDays} Hari)",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Perkiraan hisab: ${ramadhan.startDate.formatIndonesianShort()} – ${ramadhan.endDate.formatIndonesianShort()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "1 Ramadhan: Imsak $day1Imsak  •  Buka $day1Maghrib",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onViewCalendar,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ramadhan_calendar_btn")
                ) {
                    Icon(
                        Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Lihat Kalender")
                }
                Button(
                    onClick = onOpenNiat,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ramadhan_niat_btn")
                ) {
                    Icon(
                        Icons.Outlined.AutoStories,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Baca Niat")
                }
            }
        }
    }
}

@Composable
private fun FastingHeroCard(
    state: MainUiState,
    modifier: Modifier = Modifier
) {
    val todayFasting = state.todayFastings.firstOrNull()
    val nextFasting = state.upcomingFastingDays.firstOrNull {
        it.date > state.todayDate && it.primaryFasting.type != FastingType.DIHARAMKAN
    }
    val imsak = state.todaySchedule.entryFor(PrayerType.IMSAK)?.formattedTime ?: "--:--"
    val maghrib = state.todaySchedule.entryFor(PrayerType.MAGHRIB)?.formattedTime ?: "--:--"

    Surface(
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("fasting_hero_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_fasting_crescent),
                contentDescription = "Ilustrasi bulan sabit puasa",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                EmeraldDeep.copy(alpha = 0.95f),
                                EmeraldDeep.copy(alpha = 0.80f),
                                EmeraldDeep.copy(alpha = 0.45f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (todayFasting != null) {
                            "HARI INI • ${todayFasting.type.label.uppercase()}"
                        } else {
                            "PUASA TERDEKAT"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = BrassGoldLight
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = todayFasting?.title
                            ?: (nextFasting?.let { "${it.primaryFasting.title} (${it.date.formatIndonesianShort()})" }
                                ?: "Jadwal Puasa"),
                        style = MaterialTheme.typography.displayMedium.copy(fontSize = 24.sp),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = state.fastingCountdownLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = state.fastingCountdownText,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = BrassGoldLight
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "Imsak",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                            Text(
                                imsak,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFamily
                                ),
                                color = Color.White
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "Maghrib",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                            Text(
                                maghrib,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFamily
                                ),
                                color = BrassGoldLight
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SahurReminderCard(
    enabled: Boolean,
    imsakTime: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f).padding(end = 12.dp)
            ) {
                Icon(
                    Icons.Outlined.Alarm,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Pengingat Waktu Sahur",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Notifikasi 30 menit sebelum Imsak ($imsakTime)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Switch(
                checked = enabled,
                onCheckedChange = { onToggle() },
                modifier = Modifier.testTag("sahur_reminder_switch")
            )
        }
    }
}

@Composable
private fun UpcomingFastingCard(
    item: UpcomingFastingDay,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val type = item.primaryFasting.type
    val badgeBg = when (type) {
        FastingType.WAJIB -> MaterialTheme.colorScheme.primaryContainer
        FastingType.SUNNAH_UTAMA -> MaterialTheme.colorScheme.secondaryContainer
        FastingType.SUNNAH_RUTIN -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        FastingType.DIHARAMKAN -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val badgeFg = when (type) {
        FastingType.WAJIB -> MaterialTheme.colorScheme.onPrimaryContainer
        FastingType.SUNNAH_UTAMA -> MaterialTheme.colorScheme.onSecondaryContainer
        FastingType.SUNNAH_RUTIN -> MaterialTheme.colorScheme.onPrimaryContainer
        FastingType.DIHARAMKAN -> MaterialTheme.colorScheme.onTertiaryContainer
    }
    val icon = when (type) {
        FastingType.WAJIB -> Icons.Outlined.AutoStories
        FastingType.SUNNAH_UTAMA -> Icons.Outlined.StarOutline
        FastingType.SUNNAH_RUTIN -> Icons.Outlined.DarkMode
        FastingType.DIHARAMKAN -> Icons.Outlined.Block
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressScale by rememberPressScale(interactionSource, pressedScale = 0.975f)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isToday) 1.5.dp else 1.dp,
            color = if (isToday) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .testTag("fasting_card_${item.date.year}_${item.date.month}_${item.date.day}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = badgeBg,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.primaryFasting.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isToday) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondary
                            ) {
                                Text(
                                    text = "Hari Ini",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${item.date.formatIndonesianFull()} • ${item.hijriDate.formatShort()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (item.allFastings.size > 1) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "+ ${item.allFastings.drop(1).joinToString { it.title }}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    if (type != FastingType.DIHARAMKAN) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Imsak ${item.imsakTime}  •  Buka ${item.maghribTime}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Lihat niat puasa",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
