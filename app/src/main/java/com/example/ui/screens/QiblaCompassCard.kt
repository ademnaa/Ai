package com.example.ui.screens

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.drawIslamicMandalaRosette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Luxury Islamic Mandala Qibla compass powered by Android SensorManager
 * (Rotation Vector with Accel+Mag fallback) and DisplayManager rotation remapping.
 */
@Composable
fun QiblaCompassCard(
    cityName: String,
    qiblaBearingDegrees: Double,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var azimuthDegrees by remember { mutableFloatStateOf(0f) }
    var hasSensor by remember { mutableStateOf(true) }
    var wasAligned by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(SensorManager::class.java)
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val rotationVector = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnet = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (sensorManager == null || (rotationVector == null && (accel == null || magnet == null))) {
            hasSensor = false
            return@DisposableEffect onDispose {}
        }

        val rMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasGravity = false
        var hasMag = false

        fun updateFromMatrix() {
            val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
            val (axisX, axisY) = when (rotation) {
                Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            SensorManager.remapCoordinateSystem(rMatrix, axisX, axisY, remappedMatrix)
            SensorManager.getOrientation(remappedMatrix, orientation)
            val deg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
            azimuthDegrees = azimuthDegrees + ((deg - azimuthDegrees + 540f) % 360f - 180f) * 0.22f
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rMatrix, event.values)
                        updateFromMatrix()
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, 3)
                        hasGravity = true
                        if (hasMag && SensorManager.getRotationMatrix(rMatrix, null, gravity, geomagnetic)) {
                            updateFromMatrix()
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                        hasMag = true
                        if (hasGravity && SensorManager.getRotationMatrix(rMatrix, null, gravity, geomagnetic)) {
                            updateFromMatrix()
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (rotationVector != null) {
            sensorManager.registerListener(listener, rotationVector, SensorManager.SENSOR_DELAY_UI)
        } else {
            sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(listener, magnet, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose { sensorManager.unregisterListener(listener) }
    }

    val normalizedQibla = ((qiblaBearingDegrees - azimuthDegrees) + 360.0) % 360.0
    val deltaFromNorth = abs(((normalizedQibla + 180.0) % 360.0) - 180.0)
    val isAligned = hasSensor && deltaFromNorth <= 6.0

    LaunchedEffect(isAligned) {
        if (isAligned && !wasAligned) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        wasAligned = isAligned
    }

    val animatedAngle by animateFloatAsState(
        targetValue = normalizedQibla.toFloat(),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 200f),
        label = "qibla_needle"
    )
    val primary = MaterialTheme.colorScheme.primary
    val gold = MaterialTheme.colorScheme.secondary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val bgCircle = MaterialTheme.colorScheme.surfaceContainer
    val ringColor = if (isAligned) primary else MaterialTheme.colorScheme.outlineVariant
    val textMeasurer = rememberTextMeasurer()

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.94f),
        border = BorderStroke(if (isAligned) 2.dp else 1.dp, ringColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Pill Location Header
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Explore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "اتجاه القبلة • $cityName",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = onSurface
                    )
                }
            }

            // Full Islamic Mandala Degree Dial
            Box(
                modifier = Modifier.size(264.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val radius = size.minDimension / 2f - 10.dp.toPx()

                    // Soft radial emerald glow around bezel
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                (if (isAligned) primary else gold).copy(alpha = 0.18f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = radius + 10.dp.toPx()
                        ),
                        radius = radius + 10.dp.toPx(),
                        center = Offset(cx, cy)
                    )

                    // Dial disc & bezel ring
                    drawCircle(color = bgCircle.copy(alpha = 0.9f), radius = radius, center = Offset(cx, cy))
                    drawCircle(
                        color = if (isAligned) primary else primary.copy(alpha = 0.52f),
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = if (isAligned) 3.5.dp.toPx() else 2.dp.toPx())
                    )
                    drawCircle(
                        color = gold.copy(alpha = 0.35f),
                        radius = radius - 14.dp.toPx(),
                        center = Offset(cx, cy),
                        style = Stroke(width = 0.9.dp.toPx())
                    )

                    // Central Islamic mandala rosette watermark
                    drawIslamicMandalaRosette(
                        center = Offset(cx, cy),
                        outerRadius = radius * 0.50f,
                        color = gold.copy(alpha = 0.28f),
                        strokePx = 1.dp.toPx()
                    )

                    // 360° degree ticks (every 3° fine, every 15° medium, every 30° labeled)
                    for (deg in 0 until 360 step 3) {
                        rotate(deg.toFloat(), pivot = Offset(cx, cy)) {
                            val isCardinal = deg % 90 == 0
                            val is30 = deg % 30 == 0
                            val startY = cy - radius + 3.dp.toPx()
                            val endY = when {
                                isCardinal -> startY + 12.dp.toPx()
                                is30 -> startY + 10.dp.toPx()
                                deg % 15 == 0 -> startY + 7.dp.toPx()
                                else -> startY + 4.dp.toPx()
                            }
                            drawLine(
                                color = when {
                                    deg == 0 -> gold
                                    isCardinal -> gold.copy(alpha = 0.85f)
                                    is30 -> onSurfaceVariant.copy(alpha = 0.75f)
                                    else -> trackColor.copy(alpha = 0.65f)
                                },
                                start = Offset(cx, startY),
                                end = Offset(cx, endY),
                                strokeWidth = if (isCardinal) 2.4.dp.toPx() else if (is30) 1.5.dp.toPx() else 0.9.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // Cardinal & 30-degree labels around the dial
                    val labelRadius = radius - 26.dp.toPx()
                    val cardinalLabels = mapOf(0 to "ش", 90 to "ق", 180 to "ج", 270 to "غ")
                    for (deg in 0 until 360 step 30) {
                        val label = cardinalLabels[deg] ?: "$deg°"
                        val isCardinal = deg in cardinalLabels
                        val rad = (deg - 90) * PI / 180.0
                        val tx = cx + labelRadius * cos(rad).toFloat()
                        val ty = cy + labelRadius * sin(rad).toFloat()
                        val measured = textMeasurer.measure(
                            text = label,
                            style = TextStyle(
                                fontSize = if (isCardinal) 14.sp else 10.sp,
                                fontWeight = if (isCardinal) FontWeight.Bold else FontWeight.Medium,
                                color = if (isCardinal) gold else onSurfaceVariant
                            )
                        )
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(tx - measured.size.width / 2f, ty - measured.size.height / 2f)
                        )
                    }

                    // Gold-to-Mint Qibla Needle pointing toward Kaaba
                    rotate(animatedAngle, pivot = Offset(cx, cy)) {
                        val tipY = cy - radius - 2.dp.toPx()
                        val shaft = Path().apply {
                            moveTo(cx, tipY)
                            lineTo(cx - 8.dp.toPx(), cy)
                            lineTo(cx + 8.dp.toPx(), cy)
                            close()
                        }
                        drawPath(
                            path = shaft,
                            brush = Brush.verticalGradient(
                                colors = listOf(gold, if (isAligned) primary else gold.copy(alpha = 0.85f)),
                                startY = tipY,
                                endY = cy
                            )
                        )
                        // Subtle glowing tail
                        val tail = Path().apply {
                            moveTo(cx, cy + 28.dp.toPx())
                            lineTo(cx - 5.dp.toPx(), cy)
                            lineTo(cx + 5.dp.toPx(), cy)
                            close()
                        }
                        drawPath(tail, color = primary.copy(alpha = 0.45f))
                    }
                }

                // Center Kaaba Emerald Badge
                Surface(
                    shape = CircleShape,
                    color = primary,
                    border = BorderStroke(2.dp, gold),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Mosque,
                            contentDescription = "القبلة",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Gold-tinted Bearing Pill
            Surface(
                shape = CircleShape,
                color = if (isAligned) primary.copy(alpha = 0.18f) else gold.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, if (isAligned) primary.copy(alpha = 0.65f) else gold.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NearMe,
                        contentDescription = null,
                        tint = if (isAligned) primary else gold,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = when {
                            !hasSensor -> "زاوية القبلة من الشمال: ${qiblaBearingDegrees.toInt()}° (بدون بوصلة)"
                            isAligned -> "أنت باتجاه القبلة تماماً (${qiblaBearingDegrees.toInt()}°)"
                            else -> "الزاوية نحو الكعبة: ${qiblaBearingDegrees.toInt()}° من الشمال"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (isAligned) primary else gold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Text(
                text = if (hasSensor) {
                    "ضع الهاتف أفقياً وأدره حتى يشير السهم إلى الأعلى ويتلوّن الإطار بالأخضر"
                } else {
                    "تم حساب الزاوية الجغرافية الدقيقة نحو مكة المكرمة من إحداثيات موقعك."
                },
                style = MaterialTheme.typography.bodySmall,
                color = onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
