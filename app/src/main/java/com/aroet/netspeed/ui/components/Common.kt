package com.aroet.netspeed.ui.components

import androidx.compose.foundation.border
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aroet.netspeed.ui.theme.AppType
import com.aroet.netspeed.ui.theme.Ink

@Composable
fun AppIcon(@DrawableRes id: Int, tint: Color, modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Icon(
        painter = painterResource(id),
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(size),
    )
}

/** Clean professional surface used to group related content without harsh borders or bubbly corners. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    shape: RoundedCornerShape = RoundedCornerShape(20.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Ink.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.card)
            .border(1.dp, c.line, shape)
            .padding(padding),
        content = content,
    )
}

/** A number followed by its smaller unit, aligned on the text baseline. */
@Composable
fun ValueUnit(
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
    large: Boolean = true,
    color: Color = Ink.colors.text,
) {
    val c = Ink.colors
    Row(modifier) {
        Text(
            text = value,
            style = if (large) AppType.bigValue else AppType.value,
            color = color,
            modifier = Modifier.alignByBaseline(),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = unit,
            style = if (large) AppType.bigUnit else AppType.caption,
            color = c.muted,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

@Composable
fun Dot(color: Color, size: Dp = 8.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(color)
        Spacer(Modifier.width(6.dp))
        Text(label, style = AppType.caption, color = Ink.colors.muted)
    }
}

/** Two-part horizontal bar, for example Wi-Fi versus mobile share. */
@Composable
fun SplitBar(a: Long, b: Long, colorA: Color, colorB: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(CircleShape)
            .background(Ink.colors.cardHigh),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (a > 0L) Box(Modifier.weight(a.toFloat()).fillMaxHeight().background(colorA))
        if (b > 0L) Box(Modifier.weight(b.toFloat()).fillMaxHeight().background(colorB))
    }
}

@Composable
fun ProgressBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), label = "progress")
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(Ink.colors.cardHigh)
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun Segmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Ink.colors
    val containerShape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(c.cardHigh)
            .padding(3.dp)
    ) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selected
            val bg by animateColorAsState(if (isSelected) c.card else Color.Transparent, label = "segment")
            val segmentShape = RoundedCornerShape(8.dp)
            Box(
                Modifier
                    .weight(1f)
                    .clip(segmentShape)
                    .background(bg)
                    .clickable { onSelect(index) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = AppType.bodyMedium, color = if (isSelected) c.text else c.muted)
            }
        }
    }
}

@Composable
fun RowScope.Divider1() {
    Box(
        Modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(Ink.colors.line)
    )
}
