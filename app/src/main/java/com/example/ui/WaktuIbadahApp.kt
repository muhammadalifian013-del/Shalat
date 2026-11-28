package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.FastingInfo
import com.example.domain.PrayerType
import com.example.domain.SimpleDate

const val ROUTE_SHOLAT = "sholat"
const val ROUTE_PUASA = "puasa"
const val ROUTE_KALENDER = "kalender"
const val ROUTE_KIBLAT = "kiblat"

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private data class FastingSheetPayload(
    val date: SimpleDate,
    val hijriLabel: String,
    val fasting: FastingInfo,
    val imsakTime: String,
    val maghribTime: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaktuIbadahApp(
    viewModel: MainViewModel = viewModel(),
    isDarkTheme: Boolean = isSystemInDarkTheme()
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    var showLocationSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var fastingSheetPayload by remember { mutableStateOf<FastingSheetPayload?>(null) }
    var startupGpsChecked by remember { mutableStateOf(false) }

    LaunchedEffect(state.preferences.autoGpsEnabled) {
        if (!startupGpsChecked && state.preferences.autoGpsEnabled) {
            startupGpsChecked = true
            val hasFine = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val hasCoarse = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            if (hasFine || hasCoarse) {
                viewModel.detectGpsLocation(silent = true)
            }
        }
    }

    val tabs = remember {
        listOf(
            NavTab(
                route = ROUTE_SHOLAT,
                label = "Sholat",
                selectedIcon = Icons.Filled.AccessTime,
                unselectedIcon = Icons.Outlined.AccessTime
            ),
            NavTab(
                route = ROUTE_PUASA,
                label = "Puasa",
                selectedIcon = Icons.Filled.DarkMode,
                unselectedIcon = Icons.Outlined.DarkMode
            ),
            NavTab(
                route = ROUTE_KALENDER,
                label = "Kalender",
                selectedIcon = Icons.Filled.CalendarMonth,
                unselectedIcon = Icons.Outlined.CalendarMonth
            ),
            NavTab(
                route = ROUTE_KIBLAT,
                label = "Kiblat",
                selectedIcon = Icons.Filled.Explore,
                unselectedIcon = Icons.Outlined.Explore
            )
        )
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    title = {
                        Column {
                            Text(
                                text = "Waktu Ibadah",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    actions = {
                        val locationPillInteraction = remember { MutableInteractionSource() }
                        val locationPillScale by rememberPressScale(locationPillInteraction, pressedScale = 0.95f)
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = locationPillScale
                                    scaleY = locationPillScale
                                }
                                .clip(RoundedCornerShape(50))
                                .clickable(
                                    interactionSource = locationPillInteraction,
                                    indication = LocalIndication.current
                                ) {
                                    viewModel.clearLocationMessage()
                                    showLocationSheet = true
                                }
                                .testTag("location_selector_pill")
                        ) {
                            Row(
                                modifier = Modifier
                                    .animateContentSize(spring(dampingRatio = 0.8f, stiffness = 420f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (state.preferences.location.isGps) {
                                        Icons.Filled.MyLocation
                                    } else {
                                        Icons.Filled.LocationOn
                                    },
                                    contentDescription = "Lokasi saat ini",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = state.preferences.location.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(
                                    Icons.Filled.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { viewModel.toggleDarkMode(isDarkTheme) },
                            modifier = Modifier.testTag("theme_toggle_button")
                        ) {
                            AnimatedContent(
                                targetState = isDarkTheme,
                                transitionSpec = {
                                    (scaleIn(
                                        initialScale = 0.72f,
                                        animationSpec = tween(MotionSpec.CONTENT_FADE_MS)
                                    ) + fadeIn(tween(MotionSpec.CONTENT_FADE_MS))) togetherWith
                                        (scaleOut(
                                            targetScale = 0.72f,
                                            animationSpec = tween(140)
                                        ) + fadeOut(tween(140)))
                                },
                                label = "themeToggleIcon"
                            ) { dark ->
                                Icon(
                                    imageVector = if (dark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                    contentDescription = if (dark) "Beralih ke Mode Terang" else "Beralih ke Mode Gelap",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("settings_button")
                        ) {
                            Icon(
                                Icons.Outlined.Tune,
                                contentDescription = "Pengaturan Hisab & Kalender",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.12f else 1f,
                                animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                                label = "navBarIconScale"
                            )
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.weight(0.2f))
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.12f else 1f,
                                animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                                label = "navRailIconScale"
                            )
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_rail_${tab.route}")
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_SHOLAT,
                        enterTransition = {
                            fadeIn(tween(MotionSpec.TAB_ENTER_MS, easing = MotionSpec.EaseOutExpo)) +
                                slideInHorizontally(tween(MotionSpec.TAB_ENTER_MS, easing = MotionSpec.EaseOutExpo)) { it / 18 }
                        },
                        exitTransition = {
                            fadeOut(tween(MotionSpec.TAB_EXIT_MS, easing = MotionSpec.EaseOutExpo)) +
                                slideOutHorizontally(tween(MotionSpec.TAB_EXIT_MS, easing = MotionSpec.EaseOutExpo)) { -it / 24 }
                        },
                        popEnterTransition = {
                            fadeIn(tween(MotionSpec.TAB_ENTER_MS, easing = MotionSpec.EaseOutExpo)) +
                                slideInHorizontally(tween(MotionSpec.TAB_ENTER_MS, easing = MotionSpec.EaseOutExpo)) { -it / 18 }
                        },
                        popExitTransition = {
                            fadeOut(tween(MotionSpec.TAB_EXIT_MS, easing = MotionSpec.EaseOutExpo)) +
                                slideOutHorizontally(tween(MotionSpec.TAB_EXIT_MS, easing = MotionSpec.EaseOutExpo)) { it / 24 }
                        }
                    ) {
                        composable(ROUTE_SHOLAT) {
                            PrayerScheduleScreen(
                                state = state,
                                onShiftDate = viewModel::shiftPrayerDate,
                                onResetToday = viewModel::resetPrayerDateToToday,
                                onToggleReminder = viewModel::togglePrayerReminder,
                                onTestAdzanNotification = viewModel::triggerSampleAdzanNotification,
                                onDetectGps = { viewModel.detectGpsLocation(silent = false) },
                                onOpenLocationPicker = {
                                    viewModel.clearLocationMessage()
                                    showLocationSheet = true
                                },
                                onDismissGpsPrompt = viewModel::disableAutoGpsPrompt,
                                onOpenFastingDetail = { fasting ->
                                    fastingSheetPayload = FastingSheetPayload(
                                        date = state.todayDate,
                                        hijriLabel = state.todayHijri.formatShort(),
                                        fasting = fasting,
                                        imsakTime = state.todaySchedule.entryFor(PrayerType.IMSAK)?.formattedTime ?: "--:--",
                                        maghribTime = state.todaySchedule.entryFor(PrayerType.MAGHRIB)?.formattedTime ?: "--:--"
                                    )
                                }
                            )
                        }
                        composable(ROUTE_PUASA) {
                            FastingScreen(
                                state = state,
                                onSelectFilter = viewModel::setFastingFilter,
                                onToggleSahurReminder = viewModel::toggleSahurReminder,
                                onSelectFastingDay = { upcoming ->
                                    fastingSheetPayload = FastingSheetPayload(
                                        date = upcoming.date,
                                        hijriLabel = upcoming.hijriDate.formatShort(),
                                        fasting = upcoming.primaryFasting,
                                        imsakTime = upcoming.imsakTime,
                                        maghribTime = upcoming.maghribTime
                                    )
                                },
                                onOpenRamadhanNiat = {
                                    val firstRamadhanDay = state.ramadhanDays.firstOrNull()
                                    fastingSheetPayload = FastingSheetPayload(
                                        date = firstRamadhanDay?.date ?: state.ramadhanPeriod.startDate,
                                        hijriLabel = firstRamadhanDay?.hijriDate?.formatShort()
                                            ?: "1 Ramadhan ${state.ramadhanPeriod.hijriYear} H",
                                        fasting = state.ramadhanPeriod.fastingInfo,
                                        imsakTime = firstRamadhanDay?.imsakTime
                                            ?: state.todaySchedule.entryFor(PrayerType.IMSAK)?.formattedTime
                                            ?: "--:--",
                                        maghribTime = firstRamadhanDay?.maghribTime
                                            ?: state.todaySchedule.entryFor(PrayerType.MAGHRIB)?.formattedTime
                                            ?: "--:--"
                                    )
                                },
                                onJumpToRamadhanCalendar = {
                                    viewModel.jumpCalendarToRamadhan()
                                    navigateToTab(ROUTE_KALENDER)
                                }
                            )
                        }
                        composable(ROUTE_KALENDER) {
                            CalendarScreen(
                                state = state,
                                onShiftMonth = viewModel::shiftCalendarMonth,
                                onSelectMonthYear = viewModel::setCalendarMonthYear,
                                onJumpToRamadhan = viewModel::jumpCalendarToRamadhan,
                                onResetToToday = viewModel::resetCalendarToToday,
                                onSelectDate = viewModel::selectCalendarDate,
                                onOpenFastingDetail = { fasting ->
                                    val sched = state.selectedCalendarSchedule
                                    fastingSheetPayload = FastingSheetPayload(
                                        date = state.selectedCalendarDate,
                                        hijriLabel = state.selectedCalendarHijri.formatShort(),
                                        fasting = fasting,
                                        imsakTime = sched?.entryFor(PrayerType.IMSAK)?.formattedTime ?: "--:--",
                                        maghribTime = sched?.entryFor(PrayerType.MAGHRIB)?.formattedTime ?: "--:--"
                                    )
                                }
                            )
                        }
                        composable(ROUTE_KIBLAT) {
                            QiblaCompassScreen(
                                state = state,
                                onDetectGps = { viewModel.detectGpsLocation(silent = false) },
                                onOpenLocationPicker = {
                                    viewModel.clearLocationMessage()
                                    showLocationSheet = true
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLocationSheet) {
        LocationPickerSheet(
            currentCity = state.preferences.location,
            searchQuery = state.citySearchQuery,
            selectedRegion = state.selectedCityRegion,
            filteredCities = state.filteredCities,
            parsedCoordinateCity = state.parsedCoordinateCity,
            globalSearchResults = state.globalSearchResults,
            isSearchingGlobal = state.isSearchingGlobal,
            globalSearchMessage = state.globalSearchMessage,
            isDetectingGps = state.isDetectingGps,
            locationMessage = state.locationMessage,
            onSearchChange = viewModel::updateCitySearch,
            onSelectRegion = viewModel::setCityRegion,
            onSearchWorld = viewModel::searchWorldLocations,
            onSelectCity = viewModel::selectCity,
            onDetectGps = {
                viewModel.detectGpsLocation(silent = false, onSuccess = { showLocationSheet = false })
            },
            onPermissionDenied = {
                viewModel.setLocationMessage("Izin lokasi ditolak. Anda tetap dapat mencari kota dunia secara manual di bawah ini.")
            },
            onDismiss = { showLocationSheet = false }
        )
    }

    if (showSettingsSheet) {
        SettingsSheet(
            preferences = state.preferences,
            onSelectThemeMode = viewModel::setThemeMode,
            onSelectMethod = viewModel::setCalculationMethod,
            onSelectMadhhab = viewModel::setMadhhab,
            onChangeIhtiyat = viewModel::setIhtiyatMinutes,
            onChangeHijriOffset = viewModel::setHijriOffsetDays,
            onTogglePrayerReminder = viewModel::togglePrayerReminder,
            onToggleAllWajibReminders = viewModel::setAllWajibReminders,
            onToggleAllReminders = viewModel::setAllPrayerReminders,
            onTestAdzanNotification = viewModel::triggerSampleAdzanNotification,
            onDismiss = { showSettingsSheet = false }
        )
    }

    fastingSheetPayload?.let { payload ->
        FastingDetailSheet(
            date = payload.date,
            hijriLabel = payload.hijriLabel,
            fasting = payload.fasting,
            imsakTime = payload.imsakTime,
            maghribTime = payload.maghribTime,
            onDismiss = { fastingSheetPayload = null }
        )
    }
}
