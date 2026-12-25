package com.aroet.netspeed.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aroet.netspeed.MainViewModel
import com.aroet.netspeed.R
import com.aroet.netspeed.ads.BannerAdView
import com.aroet.netspeed.data.AppSettings
import com.aroet.netspeed.data.BillingCycle
import com.aroet.netspeed.data.DayUsage
import com.aroet.netspeed.data.LiveState
import com.aroet.netspeed.ui.components.AppIcon
import com.aroet.netspeed.ui.components.LegendDot
import com.aroet.netspeed.ui.components.Panel
import com.aroet.netspeed.ui.components.ProgressBar
import com.aroet.netspeed.ui.components.Segmented
import com.aroet.netspeed.ui.components.SplitBar
import com.aroet.netspeed.ui.components.UsageBars
import com.aroet.netspeed.ui.components.ValueUnit
import com.aroet.netspeed.ui.theme.AppType
import com.aroet.netspeed.ui.theme.Ink
import com.aroet.netspeed.util.AppUsageProvider
import com.aroet.netspeed.util.Days
import com.aroet.netspeed.util.Fmt
import com.aroet.netspeed.util.buildSeries
import kotlin.math.max

@Composable
fun UsageScreen(
    viewModel: MainViewModel,
    live: LiveState,
    settings: AppSettings,
    history: Map<Long, DayUsage>,
    listState: LazyListState,
) {
    val c = Ink.colors
    val today = Days.today()
    val monthStart = BillingCycle.start(settings, today)
    val testHistory by viewModel.testHistory.collectAsStateWithLifecycle()

    var range by rememberSaveable { mutableIntStateOf(0) }
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    var showPermissionExplainDialog by rememberSaveable { mutableStateOf(false) }
    var showAllApps by rememberSaveable { mutableStateOf(false) }

    // Everything is derived from one 62-day series so the ledger and the chart always agree.
    val all = buildSeries(history, today - 61, today, live)
    val start = when (range) {
        0 -> today - 6
        1 -> today - 29
        else -> monthStart
    }
    val days = all.filter { it.day >= start }
    val wifiTotal = days.sumOf { it.wifi }
    val mobileTotal = days.sumOf { it.mobile }
    val picked = days.getOrNull(selected)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Text(
                "Usage",
                style = AppType.title,
                color = c.text,
                modifier = Modifier.statusBarsPadding().padding(top = 12.dp),
            )
        }

        item {
            Segmented(
                options = listOf("7 days", "30 days", "This month"),
                selected = range,
                onSelect = {
                    range = it
                    selected = -1
                },
            )
        }

        item {
            Column {
                val (v, u) = Fmt.bytes(wifiTotal + mobileTotal)
                ValueUnit(v, u)
                Spacer(Modifier.height(12.dp))
                SplitBar(wifiTotal, mobileTotal, c.down, c.up)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        LegendDot("Wi-Fi", c.down)
                        Text(Fmt.bytesText(wifiTotal), style = AppType.value, color = c.text)
                    }
                    Column(Modifier.weight(1f)) {
                        LegendDot("Mobile data", c.up)
                        Text(Fmt.bytesText(mobileTotal), style = AppType.value, color = c.text)
                    }
                }
            }
        }

        item {
            Panel {
                Text(
                    text = if (picked != null) {
                        "${Days.label(picked.day, today, "Today", "Yesterday")}  \u00B7  ${Fmt.bytesText(picked.total)}"
                    } else {
                        "Tap a bar for that day"
                    },
                    style = AppType.section,
                    color = if (picked != null) c.text else c.muted,
                )
                Spacer(Modifier.height(14.dp))
                UsageBars(
                    days = days,
                    height = 150.dp,
                    selected = selected,
                    onSelect = { index -> selected = if (selected == index) -1 else index },
                )
                Spacer(Modifier.height(8.dp))
                if (days.size > 1) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(Days.format(days.first().day, "MMM d"), style = AppType.caption, color = c.muted, modifier = Modifier.weight(1f))
                        Text(Days.format(days.last().day, "MMM d"), style = AppType.caption, color = c.muted, textAlign = TextAlign.End)
                    }
                }
            }
        }

        item {
            BannerAdView()
        }

        item {
            val appUsage by viewModel.appUsageList.collectAsStateWithLifecycle()
            val isAppUsageLoading by viewModel.isAppUsageLoading.collectAsStateWithLifecycle()
            val context = LocalContext.current
            var hasPermission by remember { mutableStateOf(AppUsageProvider.hasUsagePermission(context)) }
            val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

            DisposableEffect(lifecycleOwner) {
                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                        hasPermission = AppUsageProvider.hasUsagePermission(context)
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            androidx.compose.runtime.LaunchedEffect(range, hasPermission) {
                if (hasPermission) {
                    val periodDays = when (range) {
                        0 -> 7
                        1 -> 30
                        else -> 30
                    }
                    viewModel.loadAppUsage(periodDays)
                }
            }

            Panel {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("App Data Usage", style = AppType.section, color = c.text)
                    if (!hasPermission) {
                        Button(
                            onClick = { showPermissionExplainDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.down,
                                contentColor = c.onAccent
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Grant Access", style = AppType.caption)
                        }
                    }
                }

                if (!hasPermission) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Grant usage access permission to see which apps are consuming your Wi-Fi and mobile data.",
                        style = AppType.caption,
                        color = c.muted
                    )
                } else if (isAppUsageLoading) {
                    Spacer(Modifier.height(8.dp))
                    Text("Loading per-app data usage...", style = AppType.caption, color = c.muted)
                } else if (appUsage.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("No per-app data recorded for this period.", style = AppType.caption, color = c.muted)
                } else {
                    Spacer(Modifier.height(14.dp))
                    val maxAppBytes = appUsage.maxOfOrNull { it.total } ?: 1L
                    val displayApps = if (showAllApps) appUsage else appUsage.take(8)
                    displayApps.forEachIndexed { idx, app ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(app.appName.ifEmpty { "Other apps" }, style = AppType.bodyMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "Wi-Fi ${Fmt.bytesText(app.wifiBytes)}  ·  Mobile ${Fmt.bytesText(app.mobileBytes)}",
                                    style = AppType.caption,
                                    color = c.muted
                                )
                                Spacer(Modifier.height(4.dp))
                                val fraction = (app.total.toFloat() / maxAppBytes.toFloat()).coerceIn(0.05f, 1f)
                                ProgressBar(fraction = fraction, color = c.down, height = 4.dp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(Fmt.bytesText(app.total), style = AppType.valueSmall, color = c.text)
                        }
                        if (idx < displayApps.lastIndex) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(c.cardHigh))
                        }
                    }
                    if (appUsage.size > 8) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            TextButton(onClick = { showAllApps = !showAllApps }) {
                                Text(
                                    if (showAllApps) "Show Less" else "Show All (${appUsage.size} apps)",
                                    style = AppType.caption,
                                    color = c.down
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Ledger(all, today, monthStart) }

        item {
            val maxTotal = max(days.maxOfOrNull { it.total } ?: 0L, 1L)
            Panel(padding = 8.dp) {
                days.asReversed().forEachIndexed { index, d ->
                    val isPicked = picked?.day == d.day
                    DayRow(
                        day = d,
                        today = today,
                        maxTotal = maxTotal,
                        highlighted = isPicked,
                        onClick = {
                            val i = days.indexOfFirst { it.day == d.day }
                            selected = if (selected == i) -1 else i
                        },
                    )
                    if (index != days.lastIndex) {
                        Spacer(Modifier.height(2.dp))
                    }
                }
            }
        }

        if (testHistory.isNotEmpty()) {
            item {
                Panel {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Speed Test History", style = AppType.section, color = c.text)
                        val bestBps = testHistory.maxOfOrNull { it.downloadBps } ?: 0L
                        val (bestVal, bestUnit) = Fmt.testSpeed(bestBps)
                        Text("Best: $bestVal $bestUnit", style = AppType.caption, color = c.down)
                    }
                    Spacer(Modifier.height(12.dp))
                    testHistory.take(10).forEachIndexed { idx, res ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                val title = res.ispName.ifEmpty { "Network Test" }
                                val server = if (res.server.isNotEmpty()) " · ${res.server}" else ""
                                Text("$title$server", style = AppType.bodyMedium, color = c.text)
                                val linkLabel = when (res.link) {
                                    com.aroet.netspeed.data.LinkType.Wifi -> "Wi-Fi"
                                    com.aroet.netspeed.data.LinkType.Mobile -> "Mobile Data"
                                    com.aroet.netspeed.data.LinkType.Ethernet -> "Ethernet"
                                    else -> "Network"
                                }
                                val capLabel = if (res.dataCapped) " · Metered data cap" else ""
                                val latencyLabel = if (res.lossPercent >= 0 && res.pingMs > 0L) {
                                    "${res.pingMs}ms"
                                } else {
                                    "—"
                                }
                                val qualityLabel = if (res.lossPercent >= 0 && res.pingMs > 0L) {
                                    "Jitter ${res.jitterMs}ms · Loss ${res.lossPercent}%"
                                } else {
                                    "Jitter — · Loss —"
                                }
                                Text(
                                    "$linkLabel · TCP latency $latencyLabel · $qualityLabel$capLabel",
                                    style = AppType.caption,
                                    color = c.muted,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            val (dVal, dUnit) = Fmt.testSpeed(res.downloadBps)
                            val (uVal, uUnit) = Fmt.testSpeed(res.uploadBps)
                            Column(horizontalAlignment = Alignment.End) {
                                Text("↓ $dVal $dUnit", style = AppType.valueSmall, color = c.down)
                                Text("↑ $uVal $uUnit", style = AppType.caption, color = c.up)
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { viewModel.deleteSpeedTest(res.id) }
                                    .padding(8.dp)
                            ) {
                                AppIcon(R.drawable.ic_delete, tint = c.muted, size = 16.dp)
                            }
                        }
                        if (idx < testHistory.take(10).lastIndex) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(c.cardHigh))
                        }
                    }
                }
            }
        }
    }

    if (showPermissionExplainDialog) {
        val context = LocalContext.current
        AlertDialog(
            onDismissRequest = { showPermissionExplainDialog = false },
            containerColor = c.card,
            titleContentColor = c.text,
            textContentColor = c.muted,
            title = { Text("Usage Access Permission Needed") },
            text = { Text("NetSpeed requires Usage Access permission to display per-app Wi-Fi and mobile data consumption. Your usage data remains strictly on your device and is never uploaded.") },
            confirmButton = {
                TextButton(onClick = {
                    showPermissionExplainDialog = false
                    context.startActivity(AppUsageProvider.usageAccessIntent(context))
                }) { Text("Open Settings", color = c.down) }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionExplainDialog = false }) {
                    Text("Cancel", color = c.text)
                }
            },
        )
    }
}

/** Totals table, the same four rows the old meter showed but with room to breathe. */
@Composable
private fun Ledger(all: List<DayUsage>, today: Long, monthStart: Long) {
    val c = Ink.colors
    val rows = listOf(
        "Today" to all.filter { it.day == today },
        "Last 7 days" to all.filter { it.day >= today - 6 },
        "Last 30 days" to all.filter { it.day >= today - 29 },
        "This month" to all.filter { it.day >= monthStart },
    )
    Panel {
        Row(Modifier.fillMaxWidth()) {
            Text("Totals", style = AppType.section, color = c.text, modifier = Modifier.weight(1.4f))
            Text("Wi-Fi", style = AppType.caption, color = c.muted, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text("Mobile", style = AppType.caption, color = c.muted, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text("Total", style = AppType.caption, color = c.muted, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
        rows.forEach { (label, list) ->
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = AppType.body, color = c.text, modifier = Modifier.weight(1.4f))
                Text(Fmt.bytesText(list.sumOf { it.wifi }), style = AppType.valueSmall, color = c.text, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text(Fmt.bytesText(list.sumOf { it.mobile }), style = AppType.valueSmall, color = c.text, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text(Fmt.bytesText(list.sumOf { it.total }), style = AppType.valueSmall, color = c.down, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            }
        }
    }
}

@Composable
private fun DayRow(
    day: DayUsage,
    today: Long,
    maxTotal: Long,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val c = Ink.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (highlighted) c.cardHigh else Color.Transparent, RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Days.label(day.day, today, "Today", "Yesterday"), style = AppType.bodyMedium, color = c.text)
                Text(
                    "Wi-Fi ${Fmt.bytesText(day.wifi)}  \u00B7  Mobile ${Fmt.bytesText(day.mobile)}",
                    style = AppType.caption,
                    color = c.muted,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(Fmt.bytesText(day.total), style = AppType.value, color = c.text)
        }
        Spacer(Modifier.height(10.dp))
        // Bar length is relative to the heaviest day in the current range.
        val share = day.total.toFloat() / maxTotal.toFloat()
        Row(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(c.cardHigh.copy(alpha = if (highlighted) 1f else 0.7f), CircleShape)
        ) {
            if (day.total > 0L) {
                Box(
                    Modifier
                        .fillMaxWidth(share.coerceIn(0.02f, 1f))
                        .height(4.dp)
                        .background(c.down, CircleShape)
                )
            }
        }
    }
}
