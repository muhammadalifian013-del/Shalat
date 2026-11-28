package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.LocationHelper
import com.example.domain.FastingInfo
import com.example.domain.PrayerTimeEntry
import com.example.domain.PrayerType
import com.example.ui.theme.BrassGoldLight
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt

@Composable
fun PrayerScheduleScreen(
    state: MainUiState,
    onShiftDate: (Int) -> Unit,
    onResetToday: () -> Unit,
    onToggleReminder: (PrayerType) -> Unit,
    onTestAdzanNotification: () -> Unit,
    onDetectGps: () -> Unit,
    onOpenLocationPicker: () -> Unit,
    onDismissGpsPrompt: () -> Unit,
    onOpenFastingDetail: (FastingInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pendingPrayerToggle by remember { mutableStateOf<PrayerType?>(null) }
    var pendingTestAdzan by remember { mutableStateOf(false) }
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.any { it }
        hasLocationPermission = granted
        if (granted) {
            onDetectGps()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        val target = pendingPrayerToggle
        pendingPrayerToggle = null
        if (granted && target != null) {
            onToggleReminder(target)
        }
        if (granted && pendingTestAdzan) {
            pendingTestAdzan = false
            onTestAdzanNotification()
        } else {
            pendingTestAdzan = false
        }
    }

    val handleReminderClick: (PrayerType) -> Unit = { type ->
        val alreadyEnabled = state.preferences.enabledPrayerReminders.contains(type.name)
        if (!alreadyEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            pendingPrayerToggle = type
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onToggleReminder(type)
        }
    }

    val handleTestNotificationClick: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            pendingTestAdzan = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onTestAdzanNotification()
        }
    }

    val isViewingToday = state.prayerDate == state.todayDate
    val activeReminderCount = state.preferences.enabledPrayerReminders.size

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
            item(key = "hero_card") {
                PrayerHeroCard(
                    state = state,
                    onOpenFastingDetail = onOpenFastingDetail,
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(MotionSpec.CONTENT_FADE_MS),
                        fadeOutSpec = tween(MotionSpec.TAB_EXIT_MS),
                        placementSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                    )
                )
            }

            if (state.preferences.autoGpsEnabled && !hasLocationPermission) {
                item(key = "gps_banner") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = tween(MotionSpec.CONTENT_FADE_MS),
                                fadeOutSpec = tween(MotionSpec.TAB_EXIT_MS),
                                placementSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                            )
                            .testTag("gps_permission_banner")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Filled.MyLocation,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Deteksi Lokasi GPS Otomatis",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                IconButton(
                                    onClick = onDismissGpsPrompt,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Close,
                                        contentDescription = "Tutup saran GPS",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Izinkan akses lokasi agar jadwal sholat & arah kiblat otomatis menyesuaikan koordinat Anda saat ini.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        locationPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    },
                                    enabled = !state.isDetectingGps,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("home_enable_gps_btn")
                                ) {
                                    if (state.isDetectingGps) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Mendeteksi…")
                                    } else {
                                        Text("Aktifkan GPS")
                                    }
                                }
                                OutlinedButton(
                                    onClick = onOpenLocationPicker,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Pilih Kota")
                                }
                            }
                        }
                    }
                }
            }

            if (!hasNotificationPermission && activeReminderCount > 0) {
                item(key = "notif_banner") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = tween(MotionSpec.CONTENT_FADE_MS),
                                fadeOutSpec = tween(MotionSpec.TAB_EXIT_MS),
                                placementSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                            )
                            .testTag("notification_permission_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Text(
                                    text = "Izinkan Notifikasi Adzan",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Aktifkan izin notifikasi agar pengingat adzan berbunyi saat waktu sholat tiba.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Button(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("grant_notification_btn")
                            ) {
                                Text("Izinkan")
                            }
                        }
                    }
                }
            }

            item(key = "notif_status") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(
                            fadeInSpec = tween(MotionSpec.CONTENT_FADE_MS),
                            fadeOutSpec = tween(MotionSpec.TAB_EXIT_MS),
                            placementSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            AnimatedContent(
                                targetState = activeReminderCount > 0,
                                transitionSpec = {
                                    (scaleIn(initialScale = 0.75f, animationSpec = tween(200)) + fadeIn(tween(200))) togetherWith
                                        (scaleOut(targetScale = 0.75f, animationSpec = tween(140)) + fadeOut(tween(140)))
                                },
                                label = "notifStatusBell"
                            ) { active ->
                                Icon(
                                    imageVector = if (active) {
                                        Icons.Filled.NotificationsActive
                                    } else {
                                        Icons.Outlined.NotificationsNone
                                    },
                                    contentDescription = null,
                                    tint = if (active) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.animateContentSize(spring(dampingRatio = 0.85f, stiffness = 400f))) {
                                Text(
                                    text = if (activeReminderCount > 0) {
                                        "Pengingat Otomatis Aktif ($activeReminderCount waktu)"
                                    } else {
                                        "Pengingat Sholat Nonaktif"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (activeReminderCount > 0) {
                                        "Berfungsi offline & online • Ketuk lonceng tiap waktu"
                                    } else {
                                        "Ketuk ikon lonceng tiap waktu untuk mengaktifkan"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = handleTestNotificationClick,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("test_adzan_button")
                        ) {
                            Text("Uji Adzan", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            item(key = "date_switcher") {
                DateSwitcherBar(
                    dateKey = "${state.prayerDate.year}-${state.prayerDate.month}-${state.prayerDate.day}",
                    dateLabel = state.prayerDate.formatIndonesianFull(),
                    hijriLabel = state.prayerDateHijri.formatShort(),
                    isToday = isViewingToday,
                    onPrevious = { onShiftDate(-1) },
                    onNext = { onShiftDate(1) },
                    onResetToday = onResetToday,
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(MotionSpec.CONTENT_FADE_MS),
                        fadeOutSpec = tween(MotionSpec.TAB_EXIT_MS),
                        placementSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                    )
                )
            }

            items(state.displayedSchedule.entries, key = { it.type.name }) { entry ->
                val isNext = isViewingToday && entry.type == state.nextPrayer
                PrayerTimeCard(
                    entry = entry,
                    isHighlighted = isNext,
                    onToggleReminder = { handleReminderClick(entry.type) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(MotionSpec.CONTENT_FADE_MS),
                        fadeOutSpec = tween(MotionSpec.TAB_EXIT_MS),
                        placementSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                    )
                )
            }

            item(key = "method_footer") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(
                            fadeInSpec = tween(MotionSpec.CONTENT_FADE_MS),
                            fadeOutSpec = tween(MotionSpec.TAB_EXIT_MS),
                            placementSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Metode: ${state.preferences.calculationMethod.label}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Ashar ${state.preferences.madhhab.label} • Ihtiyat +${state.preferences.ihtiyatMinutes} mnt",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val loc = state.preferences.location
                            val gpsAccLabel = if (loc.isGps && loc.accuracyMeters != null) {
                                " (±${loc.accuracyMeters.roundToInt()} m)"
                            } else {
                                ""
                            }
                            Text(
                                text = "${if (loc.isGps) "GPS Otomatis$gpsAccLabel" else "Kota Manual"} • ${LocationHelper.formatCoordinates(loc.latitude, loc.longitude)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.Explore,
                                contentDescription = "Arah Kiblat",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Kiblat ${state.displayedSchedule.qiblaBearingDeg.roundToInt()}°",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun PrayerHeroCard(
    state: MainUiState,
    onOpenFastingDetail: (FastingInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = state.prayerProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450),
        label = "prayerHeroProgress"
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("prayer_hero_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_mosque_dawn_banner),
                contentDescription = "Latar waktu sholat",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                EmeraldDeep.copy(alpha = 0.94f),
                                EmeraldDeep.copy(alpha = 0.78f),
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.todayHijri.formatShort(),
                            style = MaterialTheme.typography.titleMedium,
                            color = BrassGoldLight
                        )
                        Text(
                            text = state.todayDate.formatIndonesianFull(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    val todayFasting = state.todayFastings.firstOrNull()
                    if (todayFasting != null) {
                        val pillInteraction = remember { MutableInteractionSource() }
                        val pillScale by rememberPressScale(pillInteraction, pressedScale = 0.94f)
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = BrassGoldLight.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, BrassGoldLight.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = pillScale
                                    scaleY = pillScale
                                }
                                .clip(RoundedCornerShape(50))
                                .clickable(
                                    interactionSource = pillInteraction,
                                    indication = LocalIndication.current
                                ) { onOpenFastingDetail(todayFasting) }
                                .testTag("today_fasting_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Outlined.DarkMode,
                                    contentDescription = null,
                                    tint = BrassGoldLight,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = todayFasting.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrassGoldLight
                                )
                            }
                        }
                    }
                }

                Column(modifier = Modifier.animateContentSize(spring(dampingRatio = 0.85f, stiffness = 400f))) {
                    Text(
                        text = "Menuju ${state.nextPrayer.displayName} (${state.nextPrayerTimeText})",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = state.countdownText,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 38.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = BrassGoldLight,
                        trackColor = Color.White.copy(alpha = 0.2f),
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
private fun DateSwitcherBar(
    dateKey: String,
    dateLabel: String,
    hijriLabel: String,
    isToday: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onResetToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    var slideDirection by remember { mutableIntStateOf(0) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .swipeHorizontalResponsive(
                onSwipeNext = {
                    slideDirection = 1
                    onNext()
                },
                onSwipePrevious = {
                    slideDirection = -1
                    onPrevious()
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = {
                    slideDirection = -1
                    onPrevious()
                },
                modifier = Modifier.testTag("prayer_prev_day_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Hari sebelumnya"
                )
            }

            AnimatedContent(
                targetState = Triple(dateKey, dateLabel, hijriLabel),
                transitionSpec = {
                    val dir = if (slideDirection == 0) 1 else slideDirection
                    (slideInHorizontally(tween(MotionSpec.DATE_SLIDE_MS, easing = MotionSpec.EaseOutExpo)) { it * dir / 3 } +
                        fadeIn(tween(MotionSpec.DATE_SLIDE_MS, easing = MotionSpec.EaseOutExpo))) togetherWith
                        (slideOutHorizontally(tween(250, easing = MotionSpec.EaseOutExpo)) { -it * dir / 3 } +
                            fadeOut(tween(250, easing = MotionSpec.EaseOutExpo)))
                },
                modifier = Modifier.weight(1f),
                label = "prayerDateContent"
            ) { (_, label, hijri) ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = hijri,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        if (!isToday) {
                            TextButton(
                                onClick = {
                                    slideDirection = 0
                                    onResetToday()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(26.dp)
                            ) {
                                Text("Hari Ini", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            IconButton(
                onClick = {
                    slideDirection = 1
                    onNext()
                },
                modifier = Modifier.testTag("prayer_next_day_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Hari berikutnya"
                )
            }
        }
    }
}

@Composable
private fun PrayerTimeCard(
    entry: PrayerTimeEntry,
    isHighlighted: Boolean,
    onToggleReminder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
        label = "prayerCardColor"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
        label = "prayerCardBorderColor"
    )

    val badgeAlpha = if (isHighlighted) {
        val infiniteTransition = rememberInfiniteTransition(label = "nextPrayerPulse")
        val alpha by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0.72f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100),
                repeatMode = RepeatMode.Reverse
            ),
            label = "nextPrayerBadgeAlpha"
        )
        alpha
    } else {
        1f
    }

    val bellInteraction = remember { MutableInteractionSource() }
    val bellScale by rememberPressScale(bellInteraction, pressedScale = 0.84f, label = "bellPressScale")

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(if (isHighlighted) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("prayer_card_${entry.type.name}")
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
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (isHighlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForPrayer(entry.type),
                        contentDescription = null,
                        tint = if (isHighlighted) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = entry.type.displayName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = entry.type.arabicName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isHighlighted) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.graphicsLayer { alpha = badgeAlpha }
                            ) {
                                Text(
                                    text = "Berikutnya",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = entry.type.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.formattedTime,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isHighlighted) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onToggleReminder,
                    interactionSource = bellInteraction,
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = bellScale
                            scaleY = bellScale
                        }
                        .testTag("reminder_toggle_${entry.type.name}")
                ) {
                    AnimatedContent(
                        targetState = entry.isReminderEnabled,
                        transitionSpec = {
                            (scaleIn(
                                initialScale = 0.68f,
                                animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f)
                            ) + fadeIn(tween(180))) togetherWith
                                (scaleOut(targetScale = 0.68f, animationSpec = tween(120)) + fadeOut(tween(120)))
                        },
                        label = "prayerBellToggle"
                    ) { enabled ->
                        Icon(
                            imageVector = if (enabled) {
                                Icons.Filled.NotificationsActive
                            } else {
                                Icons.Outlined.NotificationsNone
                            },
                            contentDescription = if (enabled) {
                                "Matikan pengingat ${entry.type.displayName}"
                            } else {
                                "Aktifkan pengingat ${entry.type.displayName}"
                            },
                            tint = if (enabled) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun iconForPrayer(type: PrayerType): ImageVector = when (type) {
    PrayerType.IMSAK -> Icons.Outlined.Restaurant
    PrayerType.SUBUH -> Icons.Outlined.WbTwilight
    PrayerType.TERBIT -> Icons.Outlined.WbSunny
    PrayerType.DHUHA -> Icons.Outlined.LightMode
    PrayerType.DZUHUR -> Icons.Outlined.LightMode
    PrayerType.ASHAR -> Icons.Outlined.WbSunny
    PrayerType.MAGHRIB -> Icons.Outlined.NightsStay
    PrayerType.ISYA -> Icons.Outlined.Bedtime
}
