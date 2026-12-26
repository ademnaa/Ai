package com.example.ui.screens

import android.content.Context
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/**
 * Real Qibla compass powered by Android SensorManager (Rotation Vector with Accel+Mag fallback)
 * and unified DisplayManager display rotation remapping (API 24-37+).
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
    val ringColor = if (isAligned) primary else MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(if (isAligned) 2.dp else 1.dp, ringColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Explore,
                    contentDescription = null,
                    tint = primary
                )
                Text(
                    text = "اتجاه القبلة • $cityName",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            Box(
                modifier = Modifier.size(230.dp),
                contentAlignment = Alignment.Center
            ) {
                val trackColor = MaterialTheme.colorScheme.outlineVariant
                val bgCircle = MaterialTheme.colorScheme.surfaceContainer
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val radius = size.minDimension / 2f - 10.dp.toPx()

                    drawCircle(color = bgCircle, radius = radius)
                    drawCircle(
                        color = if (isAligned) primary else trackColor,
                        radius = radius,
                        style = Stroke(width = if (isAligned) 4.dp.toPx() else 2.dp.toPx())
                    )

                    // Compass tick marks
                    for (deg in 0 until 360 step 30) {
                        rotate(deg.toFloat(), pivot = Offset(cx, cy)) {
                            val isMajor = deg % 90 == 0
                            val startY = cy - radius + if (isMajor) 4.dp.toPx() else 8.dp.toPx()
                            val endY = cy - radius + if (isMajor) 18.dp.toPx() else 14.dp.toPx()
                            drawLine(
                                color = if (deg == 0) gold else trackColor,
                                start = Offset(cx, startY),
                                end = Offset(cx, endY),
                                strokeWidth = if (isMajor) 3.dp.toPx() else 1.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // Needle pointing toward Kaaba
                    rotate(animatedAngle, pivot = Offset(cx, cy)) {
                        val needle = Path().apply {
                            moveTo(cx, cy - radius + 24.dp.toPx())
                            lineTo(cx - 12.dp.toPx(), cy)
                            lineTo(cx + 12.dp.toPx(), cy)
                            close()
                        }
                        drawPath(needle, color = if (isAligned) primary else gold)
                        drawCircle(color = primary, radius = 9.dp.toPx(), center = Offset(cx, cy))
                        drawCircle(color = Color.White, radius = 3.5.dp.toPx(), center = Offset(cx, cy))
                    }
                }

                // North label at top
                Text(
                    text = "ش",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = gold,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 24.dp)
                )
            }

            Surface(
                shape = CircleShape,
                color = if (isAligned) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NearMe,
                        contentDescription = null,
                        tint = if (isAligned) primary else gold,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when {
                            !hasSensor -> "زاوية القبلة من الشمال: ${qiblaBearingDegrees.toInt()}° (جهازك بدون بوصلة)"
                            isAligned -> "أنت باتجاه القبلة تماماً (${qiblaBearingDegrees.toInt()}°)"
                            else -> "الزاوية نحو الكعبة: ${qiblaBearingDegrees.toInt()}° من الشمال"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isAligned) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (hasSensor) {
                    "ضع الهاتف أفقياً وأدره حتى يشير السهم إلى الأعلى ويتلوّن الإطار بالأخضر."
                } else {
                    "تم حساب الزاوية الجغرافية الدقيقة نحو مكة المكرمة من إحداثيات موقعك."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
