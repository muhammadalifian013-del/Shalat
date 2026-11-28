package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.domain.CalendarDayCell
import com.example.domain.FastingInfo
import com.example.domain.FastingType
import com.example.domain.HijriAndFastingEngine
import com.example.domain.PrayerType
import com.example.domain.SimpleDate
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun CalendarScreen(
    state: MainUiState,
    onShiftMonth: (Int) -> Unit,
    onSelectMonthYear: (Int, Int) -> Unit,
    onJumpToRamadhan: () -> Unit,
    onResetToToday: () -> Unit,
    onSelectDate: (SimpleDate) -> Unit,
    onOpenFastingDetail: (FastingInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.15f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CalendarCard(
                        state = state,
                        onShiftMonth = onShiftMonth,
                        onSelectMonthYear = onSelectMonthYear,
                        onJumpToRamadhan = onJumpToRamadhan,
                        onResetToToday = onResetToToday,
                        onSelectDate = onSelectDate
                    )
                    CalendarLegendCard()
                }
                Column(
                    modifier = Modifier
                        .weight(0.85f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SelectedDateDetailPanel(
                        state = state,
                        onOpenFastingDetail = onOpenFastingDetail
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CalendarCard(
                    state = state,
                    onShiftMonth = onShiftMonth,
                    onSelectMonthYear = onSelectMonthYear,
                    onJumpToRamadhan = onJumpToRamadhan,
                    onResetToToday = onResetToToday,
                    onSelectDate = onSelectDate
                )
                CalendarLegendCard()
                SelectedDateDetailPanel(
                    state = state,
                    onOpenFastingDetail = onOpenFastingDetail
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun CalendarCard(
    state: MainUiState,
    onShiftMonth: (Int) -> Unit,
    onSelectMonthYear: (Int, Int) -> Unit,
    onJumpToRamadhan: () -> Unit,
    onResetToToday: () -> Unit,
    onSelectDate: (SimpleDate) -> Unit
) {
    val currentMonthName = SimpleDate(state.calendarYear, state.calendarMonth, 1).monthNameIndonesian()
    val isViewingCurrentMonth = state.calendarYear == state.todayDate.year &&
        state.calendarMonth == state.todayDate.month
    var monthDirection by remember { mutableIntStateOf(0) }
    var showMonthYearPicker by remember { mutableStateOf(false) }

    val hasRamadhanInView = state.calendarCells.any { cell ->
        cell.isCurrentMonth && cell.fastings.any { it.type == FastingType.WAJIB }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        monthDirection = -1
                        onShiftMonth(-1)
                    },
                    modifier = Modifier.testTag("calendar_prev_month")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Bulan sebelumnya"
                    )
                }

                AnimatedContent(
                    targetState = Triple(
                        "${state.calendarYear}-${state.calendarMonth}",
                        "$currentMonthName ${state.calendarYear}",
                        state.calendarHijriSpanTitle
                    ),
                    transitionSpec = {
                        val dir = if (monthDirection == 0) 1 else monthDirection
                        (slideInHorizontally(tween(MotionSpec.DATE_SLIDE_MS, easing = MotionSpec.EaseOutExpo)) { it * dir / 3 } +
                            fadeIn(tween(MotionSpec.DATE_SLIDE_MS, easing = MotionSpec.EaseOutExpo))) togetherWith
                            (slideOutHorizontally(tween(250, easing = MotionSpec.EaseOutExpo)) { -it * dir / 3 } +
                                fadeOut(tween(250, easing = MotionSpec.EaseOutExpo)))
                    },
                    modifier = Modifier.weight(1f),
                    label = "calendarMonthHeader"
                ) { (_, monthTitle, hijriSpan) ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val headerInteraction = remember { MutableInteractionSource() }
                        val headerScale by rememberPressScale(headerInteraction, pressedScale = 0.96f)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = headerScale
                                    scaleY = headerScale
                                }
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    interactionSource = headerInteraction,
                                    indication = LocalIndication.current
                                ) { showMonthYearPicker = true }
                                .testTag("calendar_month_year_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = monthTitle,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Pilih bulan dan tahun",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = hijriSpan,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            textAlign = TextAlign.Center
                        )
                        if (!isViewingCurrentMonth) {
                            TextButton(
                                onClick = {
                                    monthDirection = 0
                                    onResetToToday()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Today,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Kembali ke Hari Ini", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                IconButton(
                    onClick = {
                        monthDirection = 1
                        onShiftMonth(1)
                    },
                    modifier = Modifier.testTag("calendar_next_month")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Bulan berikutnya"
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Ramadhan indicator / quick jump strip
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (hasRamadhanInView) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Outlined.AutoStories,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (hasRamadhanInView) {
                                "Bulan Puasa Ramadhan • Puasa Wajib"
                            } else {
                                "Ramadhan ${state.ramadhanPeriod.hijriYear} H: ${state.ramadhanPeriod.startDate.formatIndonesianShort()}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasRamadhanInView) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!hasRamadhanInView) {
                        TextButton(
                            onClick = {
                                val currentYm = state.calendarYear * 12 + state.calendarMonth
                                val targetYm = state.ramadhanPeriod.startDate.year * 12 + state.ramadhanPeriod.startDate.month
                                monthDirection = if (targetYm >= currentYm) 1 else -1
                                onJumpToRamadhan()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(28.dp)
                                .testTag("calendar_jump_ramadhan_btn")
                        ) {
                            Text("Lihat", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Weekday headers (Sen - Min)
            val weekDays = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
            Row(modifier = Modifier.fillMaxWidth()) {
                weekDays.forEachIndexed { idx, label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (idx == 4) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Weeks rows (supports real-time horizontal finger swipe to change months)
            AnimatedContent(
                targetState = state.calendarYear to state.calendarMonth,
                transitionSpec = {
                    val dir = if (monthDirection == 0) 1 else monthDirection
                    (slideInHorizontally(tween(MotionSpec.DATE_SLIDE_MS, easing = MotionSpec.EaseOutExpo)) { it * dir / 6 } +
                        fadeIn(tween(MotionSpec.DATE_SLIDE_MS, easing = MotionSpec.EaseOutExpo))) togetherWith
                        (slideOutHorizontally(tween(250, easing = MotionSpec.EaseOutExpo)) { -it * dir / 6 } +
                            fadeOut(tween(250, easing = MotionSpec.EaseOutExpo)))
                },
                modifier = Modifier.swipeHorizontalResponsive(
                    onSwipeNext = {
                        monthDirection = 1
                        onShiftMonth(1)
                    },
                    onSwipePrevious = {
                        monthDirection = -1
                        onShiftMonth(-1)
                    }
                ),
                label = "calendarMonthGrid"
            ) { _ ->
                val rows = state.calendarCells.chunked(7)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    rows.forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            week.forEach { cell ->
                                CalendarDayItem(
                                    cell = cell,
                                    isSelected = cell.date == state.selectedCalendarDate,
                                    onClick = { onSelectDate(cell.date) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMonthYearPicker) {
        CalendarMonthYearPickerDialog(
            initialYear = state.calendarYear,
            initialMonth = state.calendarMonth,
            ramadhanStart = state.ramadhanPeriod.startDate,
            todayDate = state.todayDate,
            hijriOffsetDays = state.preferences.hijriOffsetDays,
            onApply = { targetYear, targetMonth ->
                val currentYm = state.calendarYear * 12 + state.calendarMonth
                val targetYm = targetYear * 12 + targetMonth
                monthDirection = when {
                    targetYm > currentYm -> 1
                    targetYm < currentYm -> -1
                    else -> 0
                }
                onSelectMonthYear(targetYear, targetMonth)
                showMonthYearPicker = false
            },
            onJumpRamadhan = {
                val currentYm = state.calendarYear * 12 + state.calendarMonth
                val targetYm = state.ramadhanPeriod.startDate.year * 12 + state.ramadhanPeriod.startDate.month
                monthDirection = if (targetYm >= currentYm) 1 else -1
                onJumpToRamadhan()
                showMonthYearPicker = false
            },
            onDismiss = { showMonthYearPicker = false }
        )
    }
}

@Composable
private fun CalendarMonthYearPickerDialog(
    initialYear: Int,
    initialMonth: Int,
    ramadhanStart: SimpleDate,
    todayDate: SimpleDate,
    hijriOffsetDays: Int,
    onApply: (Int, Int) -> Unit,
    onJumpRamadhan: () -> Unit,
    onDismiss: () -> Unit
) {
    var pickedYear by remember { mutableIntStateOf(initialYear) }
    var pickedMonth by remember { mutableIntStateOf(initialMonth) }
    var showYearGrid by remember { mutableStateOf(false) }

    val yearList = remember { (1950..2060).toList() }
    val yearGridState = rememberLazyGridState()
    LaunchedEffect(showYearGrid, pickedYear) {
        if (showYearGrid) {
            val idx = yearList.indexOf(pickedYear).coerceAtLeast(0)
            yearGridState.scrollToItem((idx - 4).coerceAtLeast(0))
        }
    }

    val previewDate = SimpleDate(pickedYear, pickedMonth, 15)
    val previewHijri = HijriAndFastingEngine.toHijri(previewDate, hijriOffsetDays)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calendar_month_year_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .animateContentSize(spring(dampingRatio = 0.85f, stiffness = 400f)),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Pilih Bulan & Tahun",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${previewDate.monthNameIndonesian()} $pickedYear • ${previewHijri.monthName} ${previewHijri.year} H",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Icon(
                        Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                // Year selector bar (-10, -1, Year Grid Toggle, +1, +10)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = { pickedYear = (pickedYear - 10).coerceIn(1900, 2100) },
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                modifier = Modifier.testTag("picker_year_minus10")
                            ) {
                                Text("-10", style = MaterialTheme.typography.labelMedium)
                            }
                            IconButton(
                                onClick = { pickedYear = (pickedYear - 1).coerceIn(1900, 2100) },
                                modifier = Modifier.testTag("picker_year_prev")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Tahun sebelumnya"
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (showYearGrid) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showYearGrid = !showYearGrid }
                                .testTag("picker_year_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = pickedYear.toString(),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (showYearGrid) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(
                                    imageVector = if (showYearGrid) {
                                        Icons.Filled.KeyboardArrowUp
                                    } else {
                                        Icons.Filled.KeyboardArrowDown
                                    },
                                    contentDescription = "Daftar tahun",
                                    tint = if (showYearGrid) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { pickedYear = (pickedYear + 1).coerceIn(1900, 2100) },
                                modifier = Modifier.testTag("picker_year_next")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Tahun berikutnya"
                                )
                            }
                            TextButton(
                                onClick = { pickedYear = (pickedYear + 10).coerceIn(1900, 2100) },
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                modifier = Modifier.testTag("picker_year_plus10")
                            ) {
                                Text("+10", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                // Expandable Year Grid (1950..2060) for fast multi-decade jumping
                AnimatedVisibility(visible = showYearGrid) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        state = yearGridState,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 176.dp)
                            .testTag("picker_year_grid")
                    ) {
                        items(yearList, key = { it }) { yr ->
                            val selected = yr == pickedYear
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        pickedYear = yr
                                        showYearGrid = false
                                    }
                                    .testTag("picker_year_$yr")
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = yr.toString(),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = JetBrainsMonoFamily
                                        ),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3x4 Month Grid with Hijri month indicator & Ramadhan highlight
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (rowIndex in 0 until 4) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (colIndex in 0 until 3) {
                                val m = rowIndex * 3 + colIndex + 1
                                val firstDayHijri = HijriAndFastingEngine.toHijri(SimpleDate(pickedYear, m, 1), hijriOffsetDays)
                                val midDayHijri = HijriAndFastingEngine.toHijri(SimpleDate(pickedYear, m, 15), hijriOffsetDays)
                                val lastDayHijri = HijriAndFastingEngine.toHijri(
                                    SimpleDate(pickedYear, m, SimpleDate(pickedYear, m, 1).daysInMonth()),
                                    hijriOffsetDays
                                )
                                val touchesRamadhan = firstDayHijri.month == 9 ||
                                    midDayHijri.month == 9 ||
                                    lastDayHijri.month == 9
                                val isSelected = m == pickedMonth
                                val monthName = SimpleDate(pickedYear, m, 1).monthNameIndonesian()

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        touchesRamadhan -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    },
                                    border = if (touchesRamadhan && !isSelected) {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                                    } else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { pickedMonth = m }
                                        .testTag("picker_month_$m")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = monthName,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (touchesRamadhan) "Ramadhan" else midDayHijri.monthName,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                                touchesRamadhan -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            fontWeight = if (touchesRamadhan) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Quick shortcuts: Hari Ini & Ramadhan
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            pickedYear = todayDate.year
                            pickedMonth = todayDate.month
                            showYearGrid = false
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("picker_today_btn")
                    ) {
                        Icon(
                            Icons.Outlined.Today,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Hari Ini", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onJumpRamadhan,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("picker_ramadhan_btn")
                    ) {
                        Icon(
                            Icons.Outlined.AutoStories,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Ramadhan (${ramadhanStart.monthNameIndonesian().take(3)})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Cancel / Apply
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("picker_cancel_btn")
                    ) {
                        Text("Batal")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onApply(pickedYear, pickedMonth) },
                        modifier = Modifier.testTag("picker_apply_btn")
                    ) {
                        Text("Terapkan")
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayItem(
    cell: CalendarDayCell,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryFasting = cell.fastings.firstOrNull()
    val dotColor = when (primaryFasting?.type) {
        FastingType.WAJIB -> MaterialTheme.colorScheme.primary
        FastingType.SUNNAH_UTAMA -> MaterialTheme.colorScheme.secondary
        FastingType.SUNNAH_RUTIN -> MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
        FastingType.DIHARAMKAN -> MaterialTheme.colorScheme.tertiary
        null -> Color.Transparent
    }

    val isRamadhanDay = primaryFasting?.type == FastingType.WAJIB
    val targetBgColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        cell.isToday -> MaterialTheme.colorScheme.primaryContainer
        isRamadhanDay ->
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (cell.isCurrentMonth) 0.65f else 0.25f)
        primaryFasting?.type == FastingType.SUNNAH_UTAMA && cell.isCurrentMonth ->
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        primaryFasting?.type == FastingType.DIHARAMKAN && cell.isCurrentMonth ->
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
        else -> Color.Transparent
    }
    val bgColor by animateColorAsState(
        targetValue = targetBgColor,
        animationSpec = tween(durationMillis = 180),
        label = "calDayBg"
    )

    val targetTextColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        !cell.isCurrentMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
        cell.isToday || isRamadhanDay -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val textColor by animateColorAsState(
        targetValue = targetTextColor,
        animationSpec = tween(durationMillis = 180),
        label = "calDayText"
    )

    val targetHijriColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
        !cell.isCurrentMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
        isRamadhanDay -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val hijriTextColor by animateColorAsState(
        targetValue = targetHijriColor,
        animationSpec = tween(durationMillis = 180),
        label = "calDayHijri"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val pressScale by rememberPressScale(interactionSource, pressedScale = 0.91f, label = "calDayPress")
    val selectionScale by animateFloatAsState(
        targetValue = if (isSelected) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 460f),
        label = "calDaySelectScale"
    )
    val totalScale = pressScale * selectionScale

    Box(
        modifier = modifier
            .aspectRatio(0.92f)
            .graphicsLayer {
                scaleX = totalScale
                scaleY = totalScale
            }
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .then(
                when {
                    cell.isToday && !isSelected -> Modifier.border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(12.dp)
                    )
                    isRamadhanDay && !isSelected && cell.isCurrentMonth -> Modifier.border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    else -> Modifier
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .testTag("cal_day_${cell.date.year}_${cell.date.month}_${cell.date.day}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = cell.date.day.toString(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (isSelected || cell.isToday || isRamadhanDay) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = 14.sp
                ),
                color = textColor
            )
            Text(
                text = cell.hijriDate.day.toString(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = hijriTextColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected && primaryFasting != null) MaterialTheme.colorScheme.onPrimary
                        else if (cell.isCurrentMonth) dotColor
                        else dotColor.copy(alpha = 0.3f)
                    )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarLegendCard() {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LegendItem(
                color = MaterialTheme.colorScheme.primary,
                label = "Ramadhan (Wajib)"
            )
            LegendItem(
                color = MaterialTheme.colorScheme.secondary,
                label = "Sunnah Utama / Ayyamul Bidh"
            )
            LegendItem(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                label = "Senin & Kamis"
            )
            LegendItem(
                color = MaterialTheme.colorScheme.tertiary,
                label = "Haram Puasa"
            )
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SelectedDateDetailPanel(
    state: MainUiState,
    onOpenFastingDetail: (FastingInfo) -> Unit
) {
    val schedule = state.selectedCalendarSchedule

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = 380f))
            .testTag("calendar_selected_detail")
    ) {
        AnimatedContent(
            targetState = state.selectedCalendarDate,
            transitionSpec = {
                (fadeIn(tween(MotionSpec.CONTENT_FADE_MS)) +
                    slideInVertically(tween(MotionSpec.CONTENT_FADE_MS)) { it / 28 }) togetherWith
                    fadeOut(tween(140))
            },
            label = "selectedDatePanelContent"
        ) { _ ->
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = state.selectedCalendarDate.formatIndonesianFull(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${state.selectedCalendarHijri.formatShort()}  •  ${state.selectedCalendarHijri.monthNameArabic}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (state.selectedCalendarFastings.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Outlined.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Tidak ada jadwal puasa khusus pada tanggal ini.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.selectedCalendarFastings.forEach { fasting ->
                            val bg = when (fasting.type) {
                                FastingType.WAJIB -> MaterialTheme.colorScheme.primaryContainer
                                FastingType.SUNNAH_UTAMA -> MaterialTheme.colorScheme.secondaryContainer
                                FastingType.SUNNAH_RUTIN -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                FastingType.DIHARAMKAN -> MaterialTheme.colorScheme.tertiaryContainer
                            }
                            val cardInteraction = remember { MutableInteractionSource() }
                            val cardScale by rememberPressScale(cardInteraction, pressedScale = 0.975f)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = bg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        scaleX = cardScale
                                        scaleY = cardScale
                                    }
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(
                                        interactionSource = cardInteraction,
                                        indication = LocalIndication.current
                                    ) { onOpenFastingDetail(fasting) }
                                    .testTag("calendar_fasting_detail_${fasting.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = fasting.title,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "${fasting.subtitle} • Ketuk untuk niat",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (fasting.type == FastingType.WAJIB) {
                                            val imsakTime = schedule?.entryFor(PrayerType.IMSAK)?.formattedTime ?: "--:--"
                                            val maghribTime = schedule?.entryFor(PrayerType.MAGHRIB)?.formattedTime ?: "--:--"
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "Imsak $imsakTime  •  Buka $maghribTime",
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Icon(
                                        Icons.Outlined.AutoStories,
                                        contentDescription = "Lihat niat",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Jadwal Sholat • ${state.preferences.location.name}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (schedule != null) {
                    val pairs = schedule.entries.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        pairs.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { entry ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = entry.type.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = entry.formattedTime,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = JetBrainsMonoFamily
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

