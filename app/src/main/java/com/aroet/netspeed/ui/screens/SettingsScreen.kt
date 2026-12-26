package com.aroet.netspeed.ui.screens

import com.aroet.netspeed.data.CycleMode
import com.aroet.netspeed.ads.AdManager
import com.aroet.netspeed.ads.Consent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aroet.netspeed.MainViewModel
import com.aroet.netspeed.ads.BannerAdView
import com.aroet.netspeed.data.AppSettings
import com.aroet.netspeed.data.SpeedUnit
import com.aroet.netspeed.data.ThemeMode
import com.aroet.netspeed.ui.components.Panel
import com.aroet.netspeed.ui.components.Segmented
import com.aroet.netspeed.data.Accent
import com.aroet.netspeed.ui.theme.AppType
import com.aroet.netspeed.ui.theme.Ink
import com.aroet.netspeed.util.Fmt
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: AppSettings,
    viewModel: MainViewModel,
    listState: LazyListState,
) {
    val c = Ink.colors
    val context = LocalContext.current
    var showLimitDialog by remember { mutableStateOf(false) }
    var showDailyDialog by remember { mutableStateOf(false) }
    var showCycleDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item {
            Text(
                "Settings",
                style = AppType.title,
                color = c.text,
                modifier = Modifier.statusBarsPadding().padding(top = 12.dp),
            )
        }

        item {
            Group("Appearance") {
                Column(Modifier.padding(20.dp)) {
                    Text("Theme", style = AppType.bodyMedium, color = c.text)
                    Spacer(Modifier.height(12.dp))
                    Segmented(
                        options = listOf("System", "Light", "Dark"),
                        selected = settings.themeMode.ordinal,
                        onSelect = { viewModel.setThemeMode(ThemeMode.entries[it]) },
                    )
                }
                RowDivider()
                SwitchRow(
                    title = "Pure black",
                    subtitle = "Darkest background in dark theme. Saves battery on OLED screens.",
                    checked = settings.pureBlack,
                    onChange = viewModel::setPureBlack,
                )
                RowDivider()
                AccentPicker(
                    settings = settings,
                    onAccent = viewModel::setAccent,
                    onDynamic = { viewModel.setDynamicColor(true) },
                )
            }
        }

        item {
            Group("Notification") {
                SwitchRow(
                    title = "Show download and upload",
                    subtitle = "List both speeds in the notification title.",
                    checked = settings.showUpDown,
                    onChange = viewModel::setShowUpDown,
                )
                RowDivider()
                SwitchRow(
                    title = "Hide on lock screen",
                    subtitle = "Keep the notification out of sight while the phone is locked.",
                    checked = settings.hideOnLockScreen,
                    onChange = viewModel::setHideOnLockScreen,
                )
            }
        }

        item {
            Group("Units & Formatting") {
                Column(Modifier.padding(20.dp)) {
                    Text("Speed units", style = AppType.bodyMedium, color = c.text)
                    Spacer(Modifier.height(12.dp))
                    Segmented(
                        options = listOf("Bytes  (KB/s)", "Bits  (Kbps)"),
                        selected = settings.speedUnit.ordinal,
                        onSelect = { viewModel.setSpeedUnit(SpeedUnit.entries[it]) },
                    )
                }
            }
        }

        item {
            Group("Privacy") {
                SwitchRow(
                    title = "Hide public IP",
                    subtitle = "Keep your IP address off the dashboard.",
                    checked = settings.hidePublicIp,
                    onChange = viewModel::setHidePublicIp,
                )
                val activity = context as? android.app.Activity
                if (activity != null && AdManager.isReady && Consent.privacyOptionsRequired(activity)) {
                    RowDivider()
                    ValueRow(
                        title = "Ad privacy choices",
                        subtitle = "Review or change your consent.",
                        value = "",
                        onClick = { Consent.showPrivacyOptions(activity) },
                    )
                }
            }
        }

        item {
            Group("Data") {
                ValueRow(
                    title = "Monthly mobile limit",
                    subtitle = "Show progress and get an alert when you reach it.",
                    value = if (settings.monthlyLimitBytes > 0L) Fmt.bytesText(settings.monthlyLimitBytes) else "Off",
                    onClick = { showLimitDialog = true },
                )
                RowDivider()
                ValueRow(
                    title = "Daily mobile limit",
                    subtitle = "Alert at 80%, 90% and 100% while the meter runs.",
                    value = if (settings.dailyLimitBytes > 0L) Fmt.bytesText(settings.dailyLimitBytes) else "Off",
                    onClick = { showDailyDialog = true },
                )
                RowDivider()
                ValueRow(
                    title = "Data cycle",
                    subtitle = "When your mobile data allowance starts again.",
                    value = if (settings.cycleMode == CycleMode.Pack) "${settings.cyclePackDays} days" else "Day ${settings.cycleResetDay}",
                    onClick = { showCycleDialog = true },
                )
                RowDivider()
                ValueRow(
                    title = "Export usage (CSV)",
                    subtitle = "Share your daily totals as a spreadsheet.",
                    value = "",
                    onClick = { viewModel.exportUsage { shareCsv(context, it) } },
                )
                RowDivider()
                ValueRow(
                    title = "Clear usage history",
                    subtitle = "Delete all saved daily totals.",
                    value = "",
                    titleColor = c.danger,
                    onClick = { showClearDialog = true },
                )
            }
        }

        item {
            Group("Background") {
                SwitchRow(
                    title = "Start on boot",
                    subtitle = "Resume the meter when the phone restarts.",
                    checked = settings.startOnBoot,
                    onChange = viewModel::setStartOnBoot,
                )
                RowDivider()
                ValueRow(
                    title = "Keep running in background",
                    subtitle = "If the meter stops by itself, allow NetSpeed to ignore battery optimisation.",
                    value = "",
                    onClick = { openBatterySettings(context) },
                )
            }
        }

        item {
            BannerAdView("settings")
        }

        item {
            Group("About") {
                ValueRow(
                    title = "NetSpeed",
                    subtitle = "Live speed in your status bar, daily Wi-Fi and mobile usage.",
                    value = versionName(context),
                    onClick = null,
                )
                RowDivider()
                ValueRow(
                    title = "Rate NetSpeed",
                    subtitle = "Leave a review on Google Play.",
                    value = "",
                    onClick = { openStoreListing(context) },
                )
            }
        }
    }

    if (showLimitDialog) {
        LimitDialog(
            title = "Monthly mobile limit",
            currentBytes = settings.monthlyLimitBytes,
            onDismiss = { showLimitDialog = false },
            onSave = {
                viewModel.setMonthlyLimit(it)
                showLimitDialog = false
            },
        )
    }

    if (showDailyDialog) {
        LimitDialog(
            title = "Daily mobile limit",
            currentBytes = settings.dailyLimitBytes,
            onDismiss = { showDailyDialog = false },
            onSave = {
                viewModel.setDailyLimit(it)
                showDailyDialog = false
            },
        )
    }

    if (showCycleDialog) {
        CycleDialog(
            settings = settings,
            onDismiss = { showCycleDialog = false },
            onMonthly = {
                viewModel.setMonthlyCycle(it)
                showCycleDialog = false
            },
            onPack = {
                viewModel.setPackCycle(it)
                showCycleDialog = false
            },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = c.card,
            titleContentColor = c.text,
            textContentColor = c.muted,
            title = { Text("Clear usage history?") },
            text = { Text("All saved daily totals will be deleted. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearHistory()
                    showClearDialog = false
                }) { Text("Clear", color = c.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel", color = c.text) }
            },
        )
    }
}
