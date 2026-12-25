package com.aroet.netspeed.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aroet.netspeed.data.DayUsage
import com.aroet.netspeed.ui.theme.Ink
import kotlin.math.max
import kotlin.math.min

/** Last-minute speed trace. Newest sample sits on the right edge. */
@Composable
fun Sparkline(
    down: List<Long>,
    up: List<Long>,
    modifier: Modifier = Modifier,
    samples: Int = 60,
) {
    val c = Ink.colors
    val peak = max(max(down.maxOrNull() ?: 0L, up.maxOrNull() ?: 0L), 10L * 1024L).toFloat()

    Canvas(modifier.fillMaxWidth().height(112.dp)) {
        val w = size.width
        val h = size.height
        val pad = 6.dp.toPx()
        val step = w / (samples - 1)

        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 10f))
        for (k in 0..2) {
            val y = pad + (h - pad * 2) * k / 2f
            drawLine(c.line, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx(), pathEffect = dash)
        }

        fun yOf(v: Long): Float = h - pad - (v / peak) * (h - pad * 2)

        fun trace(data: List<Long>, color: Color, fill: Boolean) {
            if (data.size < 2) return
            val offset = samples - data.size
            val line = Path()
            data.forEachIndexed { i, v ->
                val x = (offset + i) * step
                val y = yOf(v)
                if (i == 0) {
                    line.moveTo(x, y)
                } else {
                    val px = (offset + i - 1) * step
                    val py = yOf(data[i - 1])
                    val mx = (px + x) / 2f
                    line.cubicTo(mx, py, mx, y, x, y)
                }
            }
            if (fill) {
                val area = Path()
                area.addPath(line)
                area.lineTo(w, h)
                area.lineTo(offset * step, h)
                area.close()
                drawPath(
                    area,
                    Brush.verticalGradient(listOf(color.copy(alpha = 0.30f), color.copy(alpha = 0f)), startY = 0f, endY = h),
                )
            }
            drawPath(line, color, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        trace(down, c.down, fill = true)
        trace(up, c.up, fill = false)
    }
}

/**
 * Stacked daily bars: Wi-Fi at the bottom, mobile on top. When [onSelect] is given,
 * tapping a bar selects it and dims the others.
 */
@Composable
fun UsageBars(
    days: List<DayUsage>,
    modifier: Modifier = Modifier,
    height: Dp = 140.dp,
    selected: Int = -1,
    onSelect: ((Int) -> Unit)? = null,
) {
    val c = Ink.colors
    val tapModifier = if (onSelect != null && days.isNotEmpty()) {
        Modifier.pointerInput(days.size) {
            detectTapGestures { offset ->
                val slot = size.width / days.size
                onSelect((offset.x / slot).toInt().coerceIn(0, days.lastIndex))
            }
        }
    } else {
        Modifier
    }

    Canvas(modifier.fillMaxWidth().height(height).then(tapModifier)) {
        if (days.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height
        val top = 4.dp.toPx()
        val usable = h - top
        val maxTotal = max(days.maxOf { it.total }, 1L).toFloat()
        val slot = w / days.size
        val barW = min(slot * 0.64f, 26.dp.toPx())
        val gap = 2.dp.toPx()
        val minSeg = 3.dp.toPx()

        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 10f))
        drawLine(c.line, Offset(0f, top), Offset(w, top), strokeWidth = 1.dp.toPx(), pathEffect = dash)
        drawLine(c.line, Offset(0f, top + usable / 2f), Offset(w, top + usable / 2f), strokeWidth = 1.dp.toPx(), pathEffect = dash)

        days.forEachIndexed { i, day ->
            val dim = if (selected >= 0 && selected != i) 0.35f else 1f
            val x = i * slot + (slot - barW) / 2f
            val corner = CornerRadius(min(5.dp.toPx(), barW / 2f))

            var wifiH = day.wifi / maxTotal * usable
            var mobH = day.mobile / maxTotal * usable
            if (day.wifi > 0L) wifiH = max(wifiH, minSeg)
            if (day.mobile > 0L) mobH = max(mobH, minSeg)
            val between = if (wifiH > 0f && mobH > 0f) gap else 0f

            if (wifiH > 0f) {
                drawRoundRect(
                    color = c.down.copy(alpha = dim),
                    topLeft = Offset(x, h - wifiH),
                    size = Size(barW, wifiH),
                    cornerRadius = corner,
                )
            }
            if (mobH > 0f) {
                drawRoundRect(
                    color = c.up.copy(alpha = dim),
                    topLeft = Offset(x, h - wifiH - between - mobH),
                    size = Size(barW, mobH),
                    cornerRadius = corner,
                )
            }
            if (day.total == 0L) {
                drawRoundRect(
                    color = c.tickOff.copy(alpha = dim),
                    topLeft = Offset(x, h - minSeg),
                    size = Size(barW, minSeg),
                    cornerRadius = CornerRadius(minSeg / 2f),
                )
            }
        }
    }
}
