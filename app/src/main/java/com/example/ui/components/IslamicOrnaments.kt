package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws a serene atmospheric Islamic geometric mandala lattice watermark
 * in the top corner (matching the Deep Emerald Sanctuary mockups).
 */
fun Modifier.islamicMandalaBackground(
    accentColor: Color,
    goldAccent: Color,
    isDark: Boolean
): Modifier = drawBehind {
    val topGlow = Brush.radialGradient(
        colors = listOf(
            accentColor.copy(alpha = if (isDark) 0.14f else 0.08f),
            Color.Transparent
        ),
        center = Offset(size.width * 0.25f, 0f),
        radius = size.width * 0.95f
    )
    drawRect(brush = topGlow)

    val centerTopStart = Offset(size.width * 0.06f, size.height * 0.07f)
    drawIslamicMandalaRosette(
        center = centerTopStart,
        outerRadius = size.width * 0.44f,
        color = accentColor.copy(alpha = if (isDark) 0.09f else 0.06f),
        strokePx = 1.dp.toPx()
    )

    val centerBottomEnd = Offset(size.width * 0.94f, size.height * 0.88f)
    drawIslamicMandalaRosette(
        center = centerBottomEnd,
        outerRadius = size.width * 0.34f,
        color = goldAccent.copy(alpha = if (isDark) 0.06f else 0.05f),
        strokePx = 0.9.dp.toPx()
    )
}

/**
 * Draws a subtle circular Islamic star watermark in the upper-left/end corner of Bento cards.
 */
fun Modifier.tileCornerMandala(
    color: Color
): Modifier = drawBehind {
    val center = Offset(size.width * 0.12f, size.height * 0.16f)
    drawIslamicMandalaRosette(
        center = center,
        outerRadius = size.minDimension * 0.48f,
        color = color.copy(alpha = 0.08f),
        strokePx = 0.9.dp.toPx()
    )
}

/**
 * Draws the double-line golden Mushaf border with ornate geometric corner brackets.
 */
fun Modifier.mushafDoubleGoldFrame(
    goldColor: Color
): Modifier = drawBehind {
    val outerInset = 2.dp.toPx()
    val innerInset = 7.dp.toPx()
    val cornerSize = 18.dp.toPx()

    // Outer and inner fine golden borders
    drawRoundRect(
        color = goldColor.copy(alpha = 0.65f),
        topLeft = Offset(outerInset, outerInset),
        size = Size(size.width - outerInset * 2f, size.height - outerInset * 2f),
        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
        style = Stroke(width = 1.3.dp.toPx())
    )
    drawRoundRect(
        color = goldColor.copy(alpha = 0.35f),
        topLeft = Offset(innerInset, innerInset),
        size = Size(size.width - innerInset * 2f, size.height - innerInset * 2f),
        cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx()),
        style = Stroke(width = 0.85.dp.toPx())
    )

    // Four geometric corner ornaments
    val stroke = Stroke(width = 1.1.dp.toPx())
    val bracketColor = goldColor.copy(alpha = 0.72f)
    val corners = listOf(
        Offset(outerInset + 2.dp.toPx(), outerInset + 2.dp.toPx()) to Pair(1f, 1f),
        Offset(size.width - outerInset - 2.dp.toPx(), outerInset + 2.dp.toPx()) to Pair(-1f, 1f),
        Offset(outerInset + 2.dp.toPx(), size.height - outerInset - 2.dp.toPx()) to Pair(1f, -1f),
        Offset(size.width - outerInset - 2.dp.toPx(), size.height - outerInset - 2.dp.toPx()) to Pair(-1f, -1f)
    )
    for ((origin, dirs) in corners) {
        val dx = dirs.first
        val dy = dirs.second
        val step = cornerSize * 0.42f
        val p = Path().apply {
            moveTo(origin.x, origin.y + dy * cornerSize)
            lineTo(origin.x + dx * step, origin.y + dy * cornerSize)
            lineTo(origin.x + dx * step, origin.y + dy * step)
            lineTo(origin.x + dx * cornerSize, origin.y + dy * step)
            lineTo(origin.x + dx * cornerSize, origin.y)
        }
        drawPath(p, color = bracketColor, style = stroke)
        drawCircle(
            color = bracketColor,
            radius = 2.dp.toPx(),
            center = Offset(origin.x + dx * (step * 0.48f), origin.y + dy * (step * 0.48f))
        )
    }
}

fun DrawScope.drawIslamicMandalaRosette(
    center: Offset,
    outerRadius: Float,
    color: Color,
    strokePx: Float
) {
    val stroke = Stroke(width = strokePx)
    drawCircle(color = color, radius = outerRadius, center = center, style = stroke)
    drawCircle(color = color, radius = outerRadius * 0.72f, center = center, style = stroke)
    drawCircle(color = color, radius = outerRadius * 0.40f, center = center, style = stroke)

    val points = 12
    for (i in 0 until points) {
        val angle1 = (2.0 * PI * i) / points
        val angle2 = (2.0 * PI * ((i + 5) % points)) / points
        val x1 = center.x + (outerRadius * 0.96f) * cos(angle1).toFloat()
        val y1 = center.y + (outerRadius * 0.96f) * sin(angle1).toFloat()
        val x2 = center.x + (outerRadius * 0.96f) * cos(angle2).toFloat()
        val y2 = center.y + (outerRadius * 0.96f) * sin(angle2).toFloat()
        drawLine(color = color, start = Offset(x1, y1), end = Offset(x2, y2), strokeWidth = strokePx)

        val midAngle = angle1 + PI / points
        val petalTip = Offset(
            center.x + outerRadius * 0.68f * cos(midAngle).toFloat(),
            center.y + outerRadius * 0.68f * sin(midAngle).toFloat()
        )
        val innerLeft = Offset(
            center.x + outerRadius * 0.36f * cos(angle1).toFloat(),
            center.y + outerRadius * 0.36f * sin(angle1).toFloat()
        )
        val innerRight = Offset(
            center.x + outerRadius * 0.36f * cos(angle1 + 2.0 * PI / points).toFloat(),
            center.y + outerRadius * 0.36f * sin(angle1 + 2.0 * PI / points).toFloat()
        )
        val petal = Path().apply {
            moveTo(innerLeft.x, innerLeft.y)
            lineTo(petalTip.x, petalTip.y)
            lineTo(innerRight.x, innerRight.y)
        }
        drawPath(petal, color = color, style = stroke)
    }
}

@Composable
fun IslamicStarRosetteIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val side = size.minDimension * 0.56f
        val stroke = Stroke(width = 1.4.dp.toPx())
        rotate(0f, pivot = Offset(cx, cy)) {
            drawRect(
                color = color,
                topLeft = Offset(cx - side / 2f, cy - side / 2f),
                size = Size(side, side),
                style = stroke
            )
        }
        rotate(45f, pivot = Offset(cx, cy)) {
            drawRect(
                color = color,
                topLeft = Offset(cx - side / 2f, cy - side / 2f),
                size = Size(side, side),
                style = stroke
            )
        }
        drawCircle(color = color, radius = side * 0.24f, center = Offset(cx, cy), style = stroke)
    }
}

@Composable
fun ArabesqueSideOrnament(
    color: Color,
    flipHorizontal: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
        val dir = if (flipHorizontal) -1f else 1f
        val originX = if (flipHorizontal) w else 0f

        drawRect(
            color = color.copy(alpha = 0.22f),
            topLeft = Offset(0f, 0f),
            size = size
        )
        drawRect(
            color = color.copy(alpha = 0.55f),
            topLeft = Offset(0f, 0f),
            size = size,
            style = Stroke(width = 0.9.dp.toPx())
        )

        // Delicate symmetric scrollwork loops
        val cy = h / 2f
        val loop1 = Path().apply {
            moveTo(originX + dir * w * 0.14f, cy)
            cubicTo(
                originX + dir * w * 0.28f, h * 0.15f,
                originX + dir * w * 0.72f, h * 0.18f,
                originX + dir * w * 0.86f, cy
            )
            cubicTo(
                originX + dir * w * 0.72f, h * 0.82f,
                originX + dir * w * 0.28f, h * 0.85f,
                originX + dir * w * 0.14f, cy
            )
        }
        drawPath(loop1, color = color.copy(alpha = 0.8f), style = stroke)

        val loop2 = Path().apply {
            moveTo(originX + dir * w * 0.32f, cy)
            cubicTo(
                originX + dir * w * 0.42f, h * 0.32f,
                originX + dir * w * 0.65f, h * 0.32f,
                originX + dir * w * 0.76f, cy
            )
            cubicTo(
                originX + dir * w * 0.65f, h * 0.68f,
                originX + dir * w * 0.42f, h * 0.68f,
                originX + dir * w * 0.32f, cy
            )
        }
        drawPath(loop2, color = color.copy(alpha = 0.65f), style = stroke)
        drawCircle(
            color = color,
            radius = 2.dp.toPx(),
            center = Offset(originX + dir * w * 0.54f, cy)
        )
    }
}

@Composable
fun TasbihLatticeRing(
    sweepFraction: Float,
    goldColor: Color,
    emeraldColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension / 2f - 4.dp.toPx()
        val midR = outerR - 18.dp.toPx()
        val arcR = outerR - 26.dp.toPx()

        // Outer soft emerald halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(emeraldColor.copy(alpha = 0.28f), Color.Transparent),
                center = Offset(cx, cy),
                radius = outerR
            ),
            radius = outerR,
            center = Offset(cx, cy)
        )

        // Concentric fine lattice rings
        drawCircle(color = goldColor.copy(alpha = 0.28f), radius = outerR, center = Offset(cx, cy), style = Stroke(1.2.dp.toPx()))
        drawCircle(color = goldColor.copy(alpha = 0.22f), radius = midR, center = Offset(cx, cy), style = Stroke(1.dp.toPx()))

        // Geometric diamond zig-zag pattern between outerR and midR
        val segments = 32
        val latticePath = Path()
        for (i in 0..segments) {
            val angle = (2.0 * PI * i) / segments
            val r = if (i % 2 == 0) outerR - 3.dp.toPx() else midR + 3.dp.toPx()
            val px = cx + r * cos(angle).toFloat()
            val py = cy + r * sin(angle).toFloat()
            if (i == 0) latticePath.moveTo(px, py) else latticePath.lineTo(px, py)
        }
        drawPath(latticePath, color = goldColor.copy(alpha = 0.34f), style = Stroke(width = 1.dp.toPx()))

        // Progress track & sweeping glowing gold arc
        drawCircle(
            color = trackColor.copy(alpha = 0.4f),
            radius = arcR,
            center = Offset(cx, cy),
            style = Stroke(width = 6.dp.toPx())
        )
        if (sweepFraction > 0.001f) {
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(goldColor.copy(alpha = 0.65f), goldColor, goldColor.copy(alpha = 0.9f))
                ),
                startAngle = -90f,
                sweepAngle = 360f * sweepFraction.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(cx - arcR, cy - arcR),
                size = Size(arcR * 2f, arcR * 2f),
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}
