package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.SensorManager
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LocationHelper
import com.example.domain.AstronomicalPrayerCalculator
import com.example.sensors.CompassReading
import com.example.sensors.QiblaCompassManager
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldLight
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldMintBright
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PlusJakartaSansFamily
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun QiblaCompassScreen(
    state: MainUiState,
    onDetectGps: () -> Unit,
    onOpenLocationPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current

    val compassManager = remember { QiblaCompassManager(context.applicationContext) }
    val reading by compassManager.reading.collectAsStateWithLifecycle()

    val loc = state.preferences.location
    val qiblaBearing = remember(loc.latitude, loc.longitude) {
        AstronomicalPrayerCalculator.calculateQiblaBearing(loc.latitude, loc.longitude)
    }
    val distanceKm = remember(loc.latitude, loc.longitude) {
        AstronomicalPrayerCalculator.calculateDistanceToKaabaKm(loc.latitude, loc.longitude)
    }
    val cardinalLabel = remember(qiblaBearing) {
        AstronomicalPrayerCalculator.cardinalDirectionIndonesian(qiblaBearing)
    }

    LaunchedEffect(loc.latitude, loc.longitude) {
        compassManager.updateLocationCoordinates(loc.latitude, loc.longitude)
    }

    DisposableEffect(lifecycleOwner) {
        compassManager.start()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> compassManager.start()
                Lifecycle.Event.ON_PAUSE -> compassManager.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            compassManager.stop()
        }
    }

    val angleDiff = AstronomicalPrayerCalculator.shortestAngleDiff(
        currentHeadingDeg = reading.azimuthDeg.toDouble(),
        targetBearingDeg = qiblaBearing
    )
    val isAligned = reading.hasCompassSensor && abs(angleDiff) <= 3.0

    var wasAligned by remember { mutableStateOf(false) }
    LaunchedEffect(isAligned) {
        if (isAligned && !wasAligned) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        wasAligned = isAligned
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.any { it }) {
            onDetectGps()
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 680.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    QiblaDialSection(
                        reading = reading,
                        qiblaBearing = qiblaBearing,
                        angleDiff = angleDiff,
                        isAligned = isAligned
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QiblaInfoCards(
                        state = state,
                        qiblaBearing = qiblaBearing,
                        cardinalLabel = cardinalLabel,
                        distanceKm = distanceKm,
                        reading = reading,
                        angleDiff = angleDiff,
                        isAligned = isAligned,
                        onDetectGpsClick = {
                            val hasFine = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_FINE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            val hasCoarse = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasFine || hasCoarse) {
                                onDetectGps()
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        onOpenLocationPicker = onOpenLocationPicker
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                QiblaDialSection(
                    reading = reading,
                    qiblaBearing = qiblaBearing,
                    angleDiff = angleDiff,
                    isAligned = isAligned
                )
                QiblaInfoCards(
                    state = state,
                    qiblaBearing = qiblaBearing,
                    cardinalLabel = cardinalLabel,
                    distanceKm = distanceKm,
                    reading = reading,
                    angleDiff = angleDiff,
                    isAligned = isAligned,
                    onDetectGpsClick = {
                        val hasFine = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        val hasCoarse = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasFine || hasCoarse) {
                            onDetectGps()
                        } else {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    onOpenLocationPicker = onOpenLocationPicker
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun QiblaDialSection(
    reading: CompassReading,
    qiblaBearing: Double,
    angleDiff: Double,
    isAligned: Boolean
) {
    val statusContainerColor by animateColorAsState(
        targetValue = when {
            !reading.hasCompassSensor -> MaterialTheme.colorScheme.surfaceVariant
            isAligned -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.secondaryContainer
        },
        animationSpec = spring(),
        label = "qiblaStatusColor"
    )
    val statusTextColor = when {
        !reading.hasCompassSensor -> MaterialTheme.colorScheme.onSurfaceVariant
        isAligned -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    val guidanceText = when {
        !reading.hasCompassSensor -> "Sensor kompas tidak tersedia"
        isAligned -> "Menghadap Arah Kiblat"
        angleDiff > 0 -> "Putar ${abs(angleDiff).roundToInt()}° ke kanan"
        else -> "Putar ${abs(angleDiff).roundToInt()}° ke kiri"
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        val pillBorderColor by animateColorAsState(
            targetValue = if (isAligned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
            label = "qiblaPillBorder"
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = statusContainerColor,
            border = BorderStroke(
                width = 1.dp,
                color = pillBorderColor
            ),
            modifier = Modifier
                .animateContentSize(spring(dampingRatio = 0.8f, stiffness = 400f))
                .testTag("qibla_alignment_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedContent(
                    targetState = isAligned,
                    transitionSpec = {
                        (scaleIn(
                            initialScale = 0.7f,
                            animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f)
                        ) + fadeIn(tween(180))) togetherWith
                            (scaleOut(targetScale = 0.7f, animationSpec = tween(120)) + fadeOut(tween(120)))
                    },
                    label = "qiblaPillIcon"
                ) { aligned ->
                    Icon(
                        imageVector = if (aligned) Icons.Filled.CheckCircle else Icons.Outlined.Explore,
                        contentDescription = null,
                        tint = statusTextColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = guidanceText,
                    style = MaterialTheme.typography.titleMedium,
                    color = statusTextColor
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        QiblaCompassDial(
            azimuthDeg = reading.azimuthDeg,
            qiblaBearingDeg = qiblaBearing.toFloat(),
            isAligned = isAligned,
            hasSensor = reading.hasCompassSensor,
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .widthIn(max = 310.dp)
                .aspectRatio(1f)
                .testTag("qibla_compass_dial")
        )
    }
}

@Composable
private fun QiblaCompassDial(
    azimuthDeg: Float,
    qiblaBearingDeg: Float,
    isAligned: Boolean,
    hasSensor: Boolean,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val dialRotation by animateFloatAsState(
        targetValue = if (hasSensor) -azimuthDeg else 0f,
        animationSpec = spring(stiffness = 220f, dampingRatio = 0.85f),
        label = "dialRotation"
    )

    val surfaceColor = MaterialTheme.colorScheme.surface
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceMuted = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outlineVariant

    val ringGlowColor by animateColorAsState(
        targetValue = if (isAligned) EmeraldMintBright else secondaryColor.copy(alpha = 0.45f),
        animationSpec = tween(260),
        label = "ringGlow"
    )
    val alignmentFactor by animateFloatAsState(
        targetValue = if (isAligned) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "qiblaAlignmentFactor"
    )
    val haloPulse = if (isAligned) {
        val infiniteTransition = rememberInfiniteTransition(label = "qiblaHaloPulse")
        val pulse by infiniteTransition.animateFloat(
            initialValue = 0.95f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200),
                repeatMode = RepeatMode.Reverse
            ),
            label = "qiblaHaloPulseScale"
        )
        pulse
    } else {
        0.96f
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Outer breathing ambient halo when aligned
            if (alignmentFactor > 0.01f) {
                drawCircle(
                    color = primaryColor.copy(alpha = 0.14f * alignmentFactor),
                    radius = radius * haloPulse,
                    center = center
                )
            }

            // Outer bezel
            drawCircle(
                color = surfaceColor,
                radius = radius * 0.92f,
                center = center
            )
            drawCircle(
                color = ringGlowColor,
                radius = radius * 0.92f,
                center = center,
                style = Stroke(width = if (isAligned) 6.dp.toPx() else 2.5.dp.toPx())
            )

            // Fixed top lubber triangle (phone heading marker)
            val lubberTip = Offset(center.x, center.y - radius * 0.95f)
            val lubberPath = Path().apply {
                moveTo(lubberTip.x, lubberTip.y)
                lineTo(lubberTip.x - 9.dp.toPx(), lubberTip.y - 12.dp.toPx())
                lineTo(lubberTip.x + 9.dp.toPx(), lubberTip.y - 12.dp.toPx())
                close()
            }
            drawPath(
                path = lubberPath,
                color = if (isAligned) primaryColor else secondaryColor
            )

            // Rotating compass rose (True North aligned)
            rotate(degrees = dialRotation, pivot = center) {
                // Degree ticks every 5 deg
                for (deg in 0 until 360 step 5) {
                    val isMajor = deg % 30 == 0
                    val isCardinal = deg % 90 == 0
                    val rad = Math.toRadians((deg - 90).toDouble())
                    val outerR = radius * 0.87f
                    val innerR = when {
                        isCardinal -> radius * 0.74f
                        isMajor -> radius * 0.78f
                        else -> radius * 0.82f
                    }
                    val start = Offset(
                        x = center.x + (innerR * cos(rad)).toFloat(),
                        y = center.y + (innerR * sin(rad)).toFloat()
                    )
                    val end = Offset(
                        x = center.x + (outerR * cos(rad)).toFloat(),
                        y = center.y + (outerR * sin(rad)).toFloat()
                    )
                    drawLine(
                        color = when {
                            deg == 0 -> Color(0xFFD6453A) // North red
                            isMajor -> onSurface.copy(alpha = 0.75f)
                            else -> outlineColor
                        },
                        start = start,
                        end = end,
                        strokeWidth = if (isCardinal) 3.dp.toPx() else if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Cardinal letters (U, T, S, B)
                drawCardinalText(textMeasurer, "U", 0, center, radius * 0.62f, Color(0xFFD6453A))
                drawCardinalText(textMeasurer, "T", 90, center, radius * 0.62f, onSurfaceMuted)
                drawCardinalText(textMeasurer, "S", 180, center, radius * 0.62f, onSurfaceMuted)
                drawCardinalText(textMeasurer, "B", 270, center, radius * 0.62f, onSurfaceMuted)

                // Inner subtle ring
                drawCircle(
                    color = surfaceVariant.copy(alpha = 0.6f),
                    radius = radius * 0.50f,
                    center = center
                )

                // Qibla directional needle pointing to qiblaBearingDeg
                rotate(degrees = qiblaBearingDeg, pivot = center) {
                    val needleTip = Offset(center.x, center.y - radius * 0.82f)
                    val needlePath = Path().apply {
                        moveTo(needleTip.x, needleTip.y)
                        lineTo(center.x - 12.dp.toPx(), center.y)
                        lineTo(center.x, center.y + radius * 0.24f)
                        lineTo(center.x + 12.dp.toPx(), center.y)
                        close()
                    }
                    drawPath(
                        path = needlePath,
                        color = if (isAligned) primaryColor else secondaryColor
                    )

                    // Kaaba stylized gold square marker near tip
                    val kaabaSize = 18.dp.toPx()
                    val kaabaTopLeft = Offset(
                        x = center.x - kaabaSize / 2f,
                        y = center.y - radius * 0.74f - kaabaSize / 2f
                    )
                    drawRect(
                        color = Color(0xFF1A1A1A),
                        topLeft = kaabaTopLeft,
                        size = androidx.compose.ui.geometry.Size(kaabaSize, kaabaSize)
                    )
                    drawRect(
                        color = BrassGoldLight,
                        topLeft = kaabaTopLeft,
                        size = androidx.compose.ui.geometry.Size(kaabaSize, kaabaSize),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                    drawLine(
                        color = BrassGoldLight,
                        start = Offset(kaabaTopLeft.x, kaabaTopLeft.y + kaabaSize * 0.3f),
                        end = Offset(kaabaTopLeft.x + kaabaSize, kaabaTopLeft.y + kaabaSize * 0.3f),
                        strokeWidth = 2.5.dp.toPx()
                    )
                }
            }

            // Center pivot cap
            drawCircle(
                color = surfaceColor,
                radius = 10.dp.toPx(),
                center = center
            )
            drawCircle(
                color = primaryColor,
                radius = 6.dp.toPx(),
                center = center
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCardinalText(
    textMeasurer: TextMeasurer,
    label: String,
    angleDeg: Int,
    center: Offset,
    distance: Float,
    color: Color
) {
    val rad = Math.toRadians((angleDeg - 90).toDouble())
    val measured = textMeasurer.measure(
        text = label,
        style = TextStyle(
            fontFamily = PlusJakartaSansFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = color
        )
    )
    val x = center.x + (distance * cos(rad)).toFloat() - measured.size.width / 2f
    val y = center.y + (distance * sin(rad)).toFloat() - measured.size.height / 2f
    drawText(measured, topLeft = Offset(x, y))
}

@Composable
private fun QiblaInfoCards(
    state: MainUiState,
    qiblaBearing: Double,
    cardinalLabel: String,
    distanceKm: Double,
    reading: CompassReading,
    angleDiff: Double,
    isAligned: Boolean,
    onDetectGpsClick: () -> Unit,
    onOpenLocationPicker: () -> Unit
) {
    val distanceFormatted = remember(distanceKm) {
        NumberFormat.getNumberInstance(Locale("id", "ID")).apply {
            maximumFractionDigits = 0
        }.format(distanceKm.roundToInt())
    }

    // Bearing & Heading Summary Row
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.weight(1f)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Sudut Kiblat",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = String.format(Locale.US, "%.1f°", qiblaBearing),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "$cardinalLabel • $distanceFormatted km ke Ka'bah",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
            }
        }

        val deviceCardBorderColor by animateColorAsState(
            targetValue = if (isAligned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
            label = "deviceCardBorder"
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, deviceCardBorderColor),
            modifier = Modifier.weight(1f)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Arah Perangkat",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (reading.hasCompassSensor) "${reading.azimuthDeg.roundToInt()}°" else "--°",
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isAligned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (!reading.hasCompassSensor) {
                        "Sensor orientasi tidak ada"
                    } else if (isAligned) {
                        "Presisi (±3°)"
                    } else {
                        "Selisih ${abs(angleDiff).roundToInt()}°"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    // Location & GPS Sync Card
    val loc = state.preferences.location
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (loc.isGps) Icons.Filled.MyLocation else Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${loc.name} (${if (loc.isGps) "GPS Otomatis" else "Kota Manual"})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val accText = if (loc.isGps && loc.accuracyMeters != null) {
                        " • ±${loc.accuracyMeters.roundToInt()} m"
                    } else {
                        ""
                    }
                    Text(
                        text = "${LocationHelper.formatCoordinates(loc.latitude, loc.longitude)}$accText",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onDetectGpsClick,
                    enabled = !state.isDetectingGps,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("qibla_refresh_gps_btn")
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
                        Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Perbarui GPS")
                    }
                }
                OutlinedButton(
                    onClick = onOpenLocationPicker,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Pilih Kota")
                }
            }
        }
    }

    // Sensor Calibration / Status Notice
    val accuracyLabel = when (reading.accuracy) {
        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "Akurasi sensor tinggi"
        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "Akurasi sensor sedang"
        else -> "Akurasi sensor rendah — gerakkan ponsel membentuk angka 8 untuk kalibrasi"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (!reading.hasCompassSensor || reading.needsCalibration) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (!reading.hasCompassSensor || reading.needsCalibration) {
                    Icons.Outlined.WarningAmber
                } else {
                    Icons.Outlined.Info
                },
                contentDescription = null,
                tint = if (!reading.hasCompassSensor || reading.needsCalibration) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = if (!reading.hasCompassSensor) {
                    "Perangkat ini tidak memiliki sensor magnetometer/orientasi untuk kompas langsung. Anda tetap dapat mengacu pada sudut Kiblat ${String.format(Locale.US, "%.1f°", qiblaBearing)} ($cardinalLabel) dari arah Utara sejati."
                } else {
                    "$accuracyLabel. Letakkan ponsel secara datar dan jauhkan dari benda logam atau magnet agar penunjuk arah kiblat lebih presisi."
                },
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Start,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
