package com.aroet.netspeed.ui.screens

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.foundation.background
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

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    live: LiveState,
    settings: AppSettings,
    history: Map<Long, DayUsage>,
    notificationsOn: Boolean,
    onAllowNotifications: () -> Unit,
    onMonitoring: (Boolean) -> Unit,
    listState: LazyListState,
) {
    val c = Ink.colors
    val context = LocalContext.current
    val today = Days.today()
    val week = buildSeries(history, today - 6, today, live)
    val todayRow = week.last()
    val monthStart = BillingCycle.start(settings, today)
    val monthMobile = buildSeries(history, monthStart, today, live).sumOf { it.mobile }
    val unit = settings.speedUnit

    val testProgress by viewModel.speedTestProgress.collectAsStateWithLifecycle()
    val testResult by viewModel.speedTestResult.collectAsStateWithLifecycle()
    val speedError by viewModel.speedTestError.collectAsStateWithLifecycle()
    val detectedInfo by viewModel.networkDetails.collectAsStateWithLifecycle()
    val startSpeedTest: (Boolean) -> Unit = { full -> viewModel.runSpeedTest(full) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.detectNetworkDetails()
    }
    val isTesting = testProgress?.stage in listOf(
        SpeedTestStage.CheckingServers,
        SpeedTestStage.TestingPing,
        SpeedTestStage.TestingDownload,
        SpeedTestStage.TestingUpload
    )

    val displayDown = when {
        isTesting && testProgress?.stage == SpeedTestStage.TestingDownload -> testProgress?.currentBps ?: 0L
        isTesting -> 0L
        else -> live.downBps
    }
    val displayUp = when {
        isTesting && testProgress?.stage == SpeedTestStage.TestingUpload -> testProgress?.currentBps ?: 0L
        isTesting -> 0L
        else -> live.upBps
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("NetSpeed", style = AppType.title, color = c.text)
                    ConnectionLine(live, settings.monitoring)
                }
                Switch(
                    checked = settings.monitoring,
                    onCheckedChange = onMonitoring,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = c.onAccent,
                        checkedTrackColor = c.down,
                        checkedBorderColor = c.down,
                        uncheckedThumbColor = c.muted,
                        uncheckedTrackColor = c.cardHigh,
                        uncheckedBorderColor = c.line,
                    ),
                )
            }
        }

        if (!notificationsOn) {
            item { NotificationBanner(onAllowNotifications) }
        }

        item {
            Panel(padding = 16.dp) {
              Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (isTesting) "Speed-test throughput" else "Live network speed",
                    style = AppType.caption,
                    color = c.muted,
                )
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    SpeedMeter(
                        downBps = displayDown,
                        upBps = displayUp,
                        unit = unit,
                        active = isTesting || (settings.monitoring && live.running),
                        isUploadActive = isTesting && testProgress?.stage == SpeedTestStage.TestingUpload,
                        modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth(),
                    )
                }
              }
            }
        }

        item {
            val (downValue, downUnit) = Fmt.speed(live.downBps, unit)
            val (upValue, upUnit) = Fmt.speed(live.upBps, unit)
            val (peakValue, peakUnit) = Fmt.speed(live.peakDownBps, unit)
            Panel(padding = 12.dp, shape = RoundedCornerShape(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    StatCell(
                        icon = R.drawable.ic_arrow_down,
                        label = "Download",
                        value = downValue,
                        unit = downUnit,
                        modifier = Modifier.weight(1f),
                    )
                    Box(Modifier.width(1.dp).height(34.dp).background(c.line))
                    StatCell(
                        icon = R.drawable.ic_arrow_up,
                        label = "Upload",
                        value = upValue,
                        unit = upUnit,
                        modifier = Modifier.weight(1f),
                    )
                    Box(Modifier.width(1.dp).height(34.dp).background(c.line))
                    StatCell(
                        icon = R.drawable.ic_peak,
                        label = "Peak session",
                        value = peakValue,
                        unit = peakUnit,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            SpeedTestSection(
                viewModel = viewModel,
                live = live,
                settings = settings,
                detectedInfo = detectedInfo,
                testProgress = testProgress,
                testResult = testResult,
                speedError = speedError,
                isTesting = isTesting,
                onStartSpeedTest = startSpeedTest,
            )
        }

        item {
            Panel {
                Text("Used today", style = AppType.section, color = c.muted)
                Spacer(Modifier.height(4.dp))
                val (v, u) = Fmt.bytes(todayRow.total)
                ValueUnit(v, u)
                Spacer(Modifier.height(16.dp))
                SplitBar(todayRow.wifi, todayRow.mobile, c.down, c.up)
                Spacer(Modifier.height(16.dp))
                UsageLine(R.drawable.ic_wifi, "Wi-Fi", todayRow.wifi, c.down)
                Spacer(Modifier.height(10.dp))
                UsageLine(R.drawable.ic_mobile, "Mobile data", todayRow.mobile, c.up)
            }
        }

        if (settings.monthlyLimitBytes > 0L) {
            item { LimitPanel(monthMobile, settings.monthlyLimitBytes, settings, today) }
        }

        item {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Last 7 days", style = AppType.section, color = c.text, modifier = Modifier.weight(1f))
                    Text(Fmt.bytesText(week.sumOf { it.total }), style = AppType.valueSmall, color = c.text)
                }
                Spacer(Modifier.height(16.dp))
                UsageBars(week, height = 120.dp)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { d ->
                        Text(
                            text = Days.format(d.day, "EEE").take(3),
                            style = AppType.caption,
                            color = if (d.day == today) c.text else c.muted,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        item {
            BannerAdView("live")
        }

        item {
            val diag by viewModel.diagnostics.collectAsStateWithLifecycle()
            val diagnosticsData = diag
            val context = LocalContext.current
            Panel {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Network Diagnostics", style = AppType.section, color = c.text)
                        if (diagnosticsData.vpn) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(c.down.copy(alpha = 0.2f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("VPN", style = AppType.caption, color = c.down)
                            }
                        }
                    }
                    TextButton(onClick = { viewModel.forceNetworkRefresh() }, enabled = !diagnosticsData.loading) {
                        Text(if (diagnosticsData.loading) "Refreshing…" else "Refresh", style = AppType.bodyMedium, color = c.down)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    if (diagnosticsData.wifi != null) {
                        StatCell(
                            icon = R.drawable.ic_wifi,
                            label = "Wi-Fi Signal",
                            value = "${diagnosticsData.wifi.signalPercent}",
                            unit = "%",
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        StatCell(
                            icon = R.drawable.ic_mobile,
                            label = "Carrier",
                            value = diagnosticsData.carrierName.ifEmpty { "Mobile" },
                            unit = "",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Box(Modifier.width(1.dp).height(32.dp).background(c.line))
                    StatCell(
                        icon = R.drawable.ic_dns,
                        label = "DNS Latency",
                        value = diagnosticsData.dnsLatencyMs?.toString() ?: "—",
                        unit = if (diagnosticsData.dnsLatencyMs != null) "ms" else "",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                val publicIp = diagnosticsData.publicIp?.ip
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.cardHigh)
                        .clickable(enabled = publicIp != null && !settings.hidePublicIp) {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                            clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Public IP", publicIp.orEmpty()))
                            android.widget.Toast.makeText(context, "Public IP copied", android.widget.Toast.LENGTH_SHORT).show()
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(R.drawable.ic_globe, c.muted, size = 16.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Public IP", style = AppType.caption, color = c.muted)
                    Text(
                        if (settings.hidePublicIp) "Hidden" else (publicIp ?: "—"),
                        style = AppType.bodyMedium,
                        color = c.text,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f).padding(start = 12.dp),
                    )
                }
                if (diagnosticsData.gatewayIp != null || diagnosticsData.wifi?.linkSpeedMbps != null || diagnosticsData.carrierName.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                    Spacer(Modifier.height(10.dp))
                    diagnosticsData.gatewayIp?.let {
                        Text("Gateway IP: $it", style = AppType.caption, color = c.muted)
                    }
                    diagnosticsData.wifi?.let { w ->
                        val bandInfo = if (w.band.isNotEmpty()) " · ${w.band} (Ch ${w.channel})" else ""
                        val speed = if (w.linkSpeedMbps > 0) "${w.linkSpeedMbps} Mbps" else "unknown"
                        Text("Link speed: $speed$bandInfo", style = AppType.caption, color = c.muted)
                    }
                    if (diagnosticsData.carrierName.isNotEmpty()) {
                        Text("Carrier: ${diagnosticsData.carrierName}", style = AppType.caption, color = c.muted)
                    }
                }
            }
        }

        item {
            val pingList by viewModel.pingResults.collectAsStateWithLifecycle()
            val isPingTesting by viewModel.isPingTesting.collectAsStateWithLifecycle()

            Panel {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Game & DNS Ping", style = AppType.section, color = c.text)
                    TextButton(onClick = { viewModel.runPingTest() }, enabled = !isPingTesting) {
                        Text(if (isPingTesting) "Testing…" else "Run test", style = AppType.bodyMedium, color = c.down)
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (pingList.isEmpty()) {
                    Text("Tap 'Run Test' to check live latency for PUBG, Free Fire, Valorant, Cloudflare & Google DNS.", style = AppType.caption, color = c.muted)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        pingList.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { item ->
                                    val itemShape = RoundedCornerShape(10.dp)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(itemShape)
                                            .background(c.cardHigh)
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(item.target.name, style = AppType.caption, color = c.text)
                                                Text(item.target.category, style = AppType.caption, color = c.muted)
                                            }
                                            val pingStr = if (item.isSuccess) "${item.latencyMs} ms" else "Failed"
                                            val pingColor = when {
                                                !item.isSuccess -> c.danger
                                                item.latencyMs < 60 -> c.down
                                                item.latencyMs < 120 -> c.up
                                                else -> c.danger
                                            }
                                            Text(pingStr, style = AppType.caption, color = pingColor)
                                        }
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Last minute", style = AppType.section, color = c.text, modifier = Modifier.weight(1f))
                    LegendDot("Download", c.down)
                    Spacer(Modifier.width(14.dp))
                    LegendDot("Upload", c.up)
                }
                Spacer(Modifier.height(10.dp))
                Sparkline(live.downHistory, live.upHistory)
            }
        }

    }


}
