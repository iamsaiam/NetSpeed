package com.aroet.netspeed.ui.screens

import com.aroet.netspeed.ads.AdManager
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aroet.netspeed.MainViewModel
import com.aroet.netspeed.R
import com.aroet.netspeed.data.AppSettings
import com.aroet.netspeed.data.LinkType
import com.aroet.netspeed.data.LiveState
import com.aroet.netspeed.data.NetworkSnapshot
import com.aroet.netspeed.data.SpeedTestError
import com.aroet.netspeed.data.SpeedTestProgress
import com.aroet.netspeed.data.SpeedTestResult
import com.aroet.netspeed.data.SpeedTestStage
import com.aroet.netspeed.ui.components.Panel
import com.aroet.netspeed.ui.theme.AppType
import com.aroet.netspeed.ui.theme.Ink
import com.aroet.netspeed.util.Fmt

@Composable
internal fun SpeedTestSection(
    viewModel: MainViewModel,
    live: LiveState,
    settings: AppSettings,
    detectedInfo: NetworkSnapshot?,
    testProgress: SpeedTestProgress?,
    testResult: SpeedTestResult?,
    speedError: SpeedTestError?,
    isTesting: Boolean,
    onStartSpeedTest: (Boolean) -> Unit,
) {
    val c = Ink.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showMeteredWarningDialog by remember { mutableStateOf(false) }

Panel(modifier = Modifier.fillMaxWidth()) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val currentLink = detectedInfo?.link?.takeIf { it != LinkType.None } ?: live.conn
        val ispTitle = detectedInfo?.ispName?.ifEmpty { null }
            ?: testResult?.ispName?.ifEmpty { null }
            ?: "Network Speed Test"
        val connType = when (currentLink) {
            LinkType.Wifi -> "Wi-Fi Connection"
            LinkType.Mobile -> "Mobile Data Connection"
            LinkType.Ethernet -> "Ethernet Connection"
            LinkType.Other -> "Connected"
            LinkType.None -> "Offline"
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ispTitle,
                    style = AppType.section,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = connType,
                    style = AppType.caption,
                    color = c.muted
                )
            }
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = {
                    if (isTesting) {
                        viewModel.resetSpeedTest()
                    } else if (currentLink == LinkType.Mobile || isMeteredNetwork(context)) {
                        showMeteredWarningDialog = true
                    } else {
                        onStartSpeedTest(false)
                    }
                },
                enabled = true,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isTesting) c.up else c.down,
                    contentColor = c.onAccent,
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = c.onAccent,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Cancel", style = AppType.caption)
                } else {
                    val label = when {
                        speedError != null -> "Retry Test"
                        testResult != null -> "Retest"
                        else -> "Start Test"
                    }
                    Text(label, style = AppType.bodyMedium)
                }
            }
        }

        if (isTesting) {
            Spacer(Modifier.height(12.dp))
            val stageText = when (testProgress?.stage) {
                SpeedTestStage.CheckingServers -> "Checking available test servers..."
                SpeedTestStage.TestingPing -> "Measuring TCP latency..."
                SpeedTestStage.TestingDownload -> if (testProgress?.tryingAlternateServer == true) {
                    "Trying another test server..."
                } else {
                    "Testing Download Speed..."
                }
                SpeedTestStage.TestingUpload -> "Testing Upload Speed..."
                else -> "Running Speed Test..."
            }
            Text(stageText, style = AppType.caption, color = c.down)
            if (testProgress?.dataCapped == true) {
                Spacer(Modifier.height(4.dp))
                Text("Metered-data cap: about 50 MiB", style = AppType.caption, color = c.muted)
            }
            Spacer(Modifier.height(6.dp))
            val progressModifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
            if (testProgress?.stage == SpeedTestStage.CheckingServers || testProgress?.tryingAlternateServer == true) {
                LinearProgressIndicator(
                    modifier = progressModifier,
                    color = c.down,
                    trackColor = c.cardHigh,
                )
            } else {
                val currentProgress = (testProgress?.fraction ?: 0f).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { currentProgress },
                    modifier = progressModifier,
                    color = c.down,
                    trackColor = c.cardHigh,
                )
            }
        }

        if (speedError != null && !isTesting) {
            Spacer(Modifier.height(10.dp))
            val errorMsg = when (speedError) {
                SpeedTestError.Offline -> "No internet connection. Please check your network."
                SpeedTestError.NoServer -> "Your network is connected, but the available speed-test servers didn't respond. Please try again shortly."
                else -> "Speed test failed. Please try again."
            }
            Text(errorMsg, style = AppType.caption, color = c.danger)
        }

        val result = testResult
        if (result != null && !isTesting) {
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
            Spacer(Modifier.height(12.dp))
            val serverText = result.server.ifEmpty { "Auto-selected" }
            Text(
                text = "Test server · $serverText",
                style = AppType.caption,
                color = c.muted,
            )
            Spacer(Modifier.height(10.dp))
            val latencyAvailable = result.lossPercent >= 0 && result.pingMs > 0L
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                val (dlVal, dlUnit) = Fmt.testSpeed(result.downloadBps)
                val (ulVal, ulUnit) = if (result.uploadBps > 0L) {
                    Fmt.testSpeed(result.uploadBps)
                } else {
                    "—" to ""
                }

                StatCell(
                    icon = R.drawable.ic_wifi,
                    label = "TCP latency",
                    value = if (latencyAvailable) "${result.pingMs}" else "—",
                    unit = if (latencyAvailable) "ms" else "",
                    modifier = Modifier.weight(1f)
                )
                Box(Modifier.width(1.dp).height(32.dp).background(c.line))
                StatCell(
                    icon = R.drawable.ic_arrow_down,
                    label = "Download",
                    value = dlVal,
                    unit = dlUnit,
                    modifier = Modifier.weight(1f)
                )
                Box(Modifier.width(1.dp).height(32.dp).background(c.line))
                StatCell(
                    icon = R.drawable.ic_arrow_up,
                    label = "Upload",
                    value = ulVal,
                    unit = ulUnit,
                    modifier = Modifier.weight(1f)
                )
            }
            if (result.dataCapped) {
                Spacer(Modifier.height(6.dp))
                Text("Metered test · about 50 MiB data cap", style = AppType.caption, color = c.muted)
            }
            if (result.uploadBps <= 0L) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Upload test was unavailable on this network.",
                    style = AppType.caption,
                    color = c.muted,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Text(
                    if (latencyAvailable) "Jitter: ${result.jitterMs} ms" else "Jitter: —",
                    style = AppType.caption,
                    color = c.muted,
                )
                Text(
                    if (latencyAvailable) "Loss: ${result.lossPercent}%" else "Loss: —",
                    style = AppType.caption,
                    color = c.muted,
                )
                var approxBytes = (result.downloadBps * 8L + result.uploadBps * 7L)
                if (result.dataCapped) approxBytes = approxBytes.coerceAtMost(50L * 1_048_576L)
                if (approxBytes > 0L) {
                    Text("Used: ~${Fmt.bytesText(approxBytes)}", style = AppType.caption, color = c.muted)
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { scope.launch { com.aroet.netspeed.util.ResultSharer.shareResult(context, result) } },
                colors = ButtonDefaults.buttonColors(
                    containerColor = c.cardHigh,
                    contentColor = c.text
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(38.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_share),
                    contentDescription = "Share Result",
                    modifier = Modifier.size(16.dp),
                    tint = c.text
                )
                Spacer(Modifier.width(8.dp))
                Text("Share Result", style = AppType.caption)
            }
            TextButton(onClick = {
                // A finished result is a natural break, so this is where an ad may appear.
                val activity = context as? android.app.Activity
                if (activity != null) {
                    AdManager.showInterstitialAd(activity, onAdDismissed = viewModel::dismissResult)
                } else {
                    viewModel.dismissResult()
                }
            }) { Text("Done", style = AppType.bodyMedium, color = c.down) }
        }
    }
}

    if (showMeteredWarningDialog) {
        AlertDialog(
            onDismissRequest = { showMeteredWarningDialog = false },
            containerColor = c.card,
            titleContentColor = c.text,
            textContentColor = c.muted,
            title = { Text("Metered data") },
            text = {
                Text(
                    "The capped test sends up to about 50 MiB of measured data, plus small connection overhead. " +
                        "Fast connections may reach the cap early. A full test can use substantially more data."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showMeteredWarningDialog = false
                    onStartSpeedTest(false)
                }) { Text("Use ~50 MiB cap", color = c.down) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showMeteredWarningDialog = false
                    onStartSpeedTest(true)
                }) {
                    Text("Run full test", color = c.text)
                }
            },
        )
    }
}
