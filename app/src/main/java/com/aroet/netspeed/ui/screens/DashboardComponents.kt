package com.aroet.netspeed.ui.screens

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.foundation.background
import com.aroet.netspeed.ads.AdManager
import com.aroet.netspeed.ads.BannerAdView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aroet.netspeed.MainViewModel
import com.aroet.netspeed.R
import com.aroet.netspeed.data.AppSettings
import com.aroet.netspeed.data.BillingCycle
import com.aroet.netspeed.data.DayUsage
import com.aroet.netspeed.data.LinkType
import com.aroet.netspeed.data.LiveState
import com.aroet.netspeed.data.SpeedTestError
import com.aroet.netspeed.data.SpeedTestStage
import com.aroet.netspeed.ui.components.AppIcon
import com.aroet.netspeed.ui.components.Dot
import com.aroet.netspeed.ui.components.LegendDot
import com.aroet.netspeed.ui.components.Panel
import com.aroet.netspeed.ui.components.ProgressBar
import com.aroet.netspeed.ui.components.Sparkline
import com.aroet.netspeed.ui.components.SpeedMeter
import com.aroet.netspeed.ui.components.SplitBar
import com.aroet.netspeed.ui.components.UsageBars
import com.aroet.netspeed.ui.components.ValueUnit
import com.aroet.netspeed.ui.theme.AppType
import com.aroet.netspeed.ui.theme.Ink
import com.aroet.netspeed.util.Days
import com.aroet.netspeed.util.Fmt
import com.aroet.netspeed.util.buildSeries

internal fun isMeteredNetwork(context: Context): Boolean {
    val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val active = connectivity.activeNetwork
    val capabilities = active?.let { connectivity.getNetworkCapabilities(it) }
    return connectivity.isActiveNetworkMetered ||
        capabilities?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) == true
}

@Composable
internal fun ConnectionLine(live: LiveState, monitoring: Boolean) {
    val c = Ink.colors
    val (label, color) = when {
        !monitoring -> "Paused" to c.muted
        !live.running -> "Starting" to c.muted
        live.conn == LinkType.Wifi -> "Wi-Fi" to c.down
        live.conn == LinkType.Mobile -> "Mobile data" to c.up
        live.conn == LinkType.Ethernet || live.conn == LinkType.Other -> "Connected" to c.down
        else -> "No connection" to c.danger
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(color, size = 7.dp)
        Spacer(Modifier.width(7.dp))
        Text(label, style = AppType.caption, color = c.muted)
    }
}

@Composable
internal fun NotificationBanner(onAllow: () -> Unit) {
    val c = Ink.colors
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.warn.copy(alpha = 0.12f))
            .padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(R.drawable.ic_bell, c.warn)
        Spacer(Modifier.width(12.dp))
        Text(
            "Notifications are off, so the meter can't show in your status bar.",
            style = AppType.caption,
            color = c.text,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onAllow) {
            Text("Allow", style = AppType.bodyMedium, color = c.warn)
        }
    }
}

@Composable
internal fun StatCell(
    icon: Int,
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
) {
    val c = Ink.colors
    Column(modifier.padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(icon, c.muted, size = 14.dp)
            Spacer(Modifier.width(4.dp))
            Text(label, style = AppType.caption, color = c.muted)
        }
        Spacer(Modifier.height(4.dp))
        ValueUnit(value, unit, large = false)
    }
}

@Composable
internal fun UsageLine(icon: Int, label: String, bytes: Long, color: Color) {
    val c = Ink.colors
    val (v, u) = Fmt.bytes(bytes)
    Row(verticalAlignment = Alignment.CenterVertically) {
        AppIcon(icon, color, size = 18.dp)
        Spacer(Modifier.width(10.dp))
        Text(label, style = AppType.body, color = c.text, modifier = Modifier.weight(1f))
        Text("$v $u", style = AppType.valueSmall, color = c.text)
    }
}

@Composable
internal fun LimitPanel(monthMobile: Long, limit: Long, settings: AppSettings, today: Long) {
    val c = Ink.colors
    val fraction = (monthMobile.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
    val color = when {
        fraction >= 1f -> c.danger
        fraction >= 0.8f -> c.warn
        else -> c.up
    }
    val percent = (monthMobile * 100L / limit).toInt()
    val remaining = (limit - monthMobile).coerceAtLeast(0L)
    val daysLeft = BillingCycle.daysLeft(settings, today)
    val dailyBudget = remaining / daysLeft

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mobile data limit", style = AppType.section, color = c.text, modifier = Modifier.weight(1f))
            Text("$percent%", style = AppType.value, color = color)
        }
        Spacer(Modifier.height(14.dp))
        ProgressBar(fraction, color)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "${Fmt.bytesText(monthMobile)} of ${Fmt.bytesText(limit)}",
                style = AppType.caption,
                color = c.muted,
            )
            Text(
                "${Fmt.bytesText(dailyBudget)}/day ($daysLeft days left)",
                style = AppType.caption,
                color = color,
            )
        }
    }
}
