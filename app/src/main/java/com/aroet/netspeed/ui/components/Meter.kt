package com.aroet.netspeed.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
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
import androidx.compose.ui.graphics.Color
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

    Box(modifier.aspectRatio(1.12f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val thick = 14.dp.toPx()
            val thin = 5.dp.toPx()
            val radius = minOf(size.width / 2f, size.height / 1.82f) - thick
            val center = Offset(size.width / 2f, radius + thick)
            val startAngle = 135f
            val sweep = 270f

            fun arc(r: Float, fraction: Float, color: Color, width: Float) {
                drawArc(
                    color = color,
                    startAngle = startAngle,
                    sweepAngle = sweep * fraction,
                    useCenter = false,
                    topLeft = Offset(center.x - r, center.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = width, cap = StrokeCap.Round),
                )
            }

            // Outer arc: download. Inner arc: upload.
            arc(radius, 1f, c.tickOff, thick)
            if (down > 0.004f) arc(radius, down.coerceAtMost(1f), c.down, thick)
            val inner = radius - 22.dp.toPx()
            arc(inner, 1f, c.tickOff, thin)
            if (up > 0.004f) arc(inner, up.coerceAtMost(1f), c.up, thin)

            val labelY = center.y + radius * 0.7071f + 20.dp.toPx()
            val dx = radius * 0.7071f
            listOf(startLabel to -dx, endLabel to dx).forEach { (label, offset) ->
                val layout = measurer.measure(label, labelStyle)
                drawText(
                    layout,
                    topLeft = Offset(center.x + offset - layout.size.width / 2f, labelY - layout.size.height / 2f),
                )
            }
        }

        val title = if (showUpload) "Upload" else "Download"
        val unitColor = if (showUpload) c.up else c.down

        // The number sits inside a fixed ring, so very large system font sizes are capped here.
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = AppType.caption, color = c.muted)
            Text(value, style = AppType.heroNumber, color = c.text)
            Text(unitLabel, style = AppType.heroUnit, color = unitColor)
        }
        }
    }
}
