package com.aroet.netspeed.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.aroet.netspeed.data.SpeedUnit
import com.aroet.netspeed.ui.theme.AppType
import com.aroet.netspeed.ui.theme.Ink
import com.aroet.netspeed.util.Fmt
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * The signature element: a 270 degree ring of 61 ticks. Download lights the ticks,
 * upload fills the thin inner arc. The scale is logarithmic, from 1 KB/s to 100 MB/s.
 */
@Composable
fun SpeedMeter(
    downBps: Long,
    upBps: Long,
    unit: SpeedUnit,
    active: Boolean,
    isUploadActive: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val c = Ink.colors
    val peakBps = maxOf(downBps, upBps)
    val down by animateFloatAsState(
        targetValue = if (active) Fmt.level(downBps, unit, peakBps) else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "meterDown",
    )
    val up by animateFloatAsState(
        targetValue = if (active) Fmt.level(upBps, unit, peakBps) else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "meterUp",
    )
    val measurer = rememberTextMeasurer()
    val labelStyle = AppType.caption.copy(color = c.muted)
    val startLabel = Fmt.scaleStart(unit)
    val endLabel = Fmt.scaleEnd(unit, peakBps)
    val showUpload = isUploadActive || (upBps > downBps && downBps == 0L)
    val displaySpeed = if (showUpload) upBps else downBps
    val (value, unitLabel) = Fmt.speed(displaySpeed, unit)

    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outer = size.minDimension / 2f - 8.dp.toPx()
            val tickCount = 61
            val sweep = 270f
            val startAngle = 135f

            for (i in 0 until tickCount) {
                val f = i / (tickCount - 1).toFloat()
                val rad = Math.toRadians((startAngle + sweep * f).toDouble())
                val major = i % 10 == 0
                val len = if (major) 22.dp.toPx() else 13.dp.toPx()
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                val from = Offset(center.x + outer * cosA, center.y + outer * sinA)
                val to = Offset(center.x + (outer - len) * cosA, center.y + (outer - len) * sinA)
                val lit = down > 0f && f <= down
                val color = if (lit) {
                    lerp(c.down.copy(alpha = 0.5f), c.down, (f / max(down, 0.001f)).coerceIn(0f, 1f))
                } else {
                    c.tickOff
                }
                drawLine(
                    color = color,
                    start = from,
                    end = to,
                    strokeWidth = if (major) 3.5.dp.toPx() else 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Upload arc
            val inner = outer - 46.dp.toPx()
            val arcTopLeft = Offset(center.x - inner, center.y - inner)
            val arcSize = Size(inner * 2f, inner * 2f)
            val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = c.tickOff,
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = stroke,
            )
            if (up > 0.004f) {
                drawArc(
                    color = c.up,
                    startAngle = startAngle,
                    sweepAngle = sweep * up,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = stroke,
                )
            }

            // Scale labels sit in the open gap at the bottom of the ring.
            val gapY = center.y + outer * 0.7071f + 22.dp.toPx()
            val gapDx = outer * 0.7071f
            val startLayout = measurer.measure(startLabel, labelStyle)
            val endLayout = measurer.measure(endLabel, labelStyle)
            drawText(
                startLayout,
                topLeft = Offset(center.x - gapDx - startLayout.size.width / 2f, gapY - startLayout.size.height / 2f),
            )
            drawText(
                endLayout,
                topLeft = Offset(center.x + gapDx - endLayout.size.width / 2f, gapY - endLayout.size.height / 2f),
            )
        }

        val title = if (showUpload) "Upload" else "Download"
        val unitColor = if (showUpload) c.up else c.down

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = AppType.caption, color = c.muted)
            Text(value, style = AppType.heroNumber, color = c.text)
            Text(unitLabel, style = AppType.heroUnit, color = unitColor)
        }
    }
}
