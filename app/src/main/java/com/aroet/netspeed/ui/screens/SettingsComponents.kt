package com.aroet.netspeed.ui.screens

import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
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

// region building blocks

@Composable
internal fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(
            title,
            style = AppType.section,
            color = Ink.colors.muted,
            modifier = Modifier.padding(start = 8.dp, bottom = 10.dp),
        )
        Panel(padding = 0.dp, content = content)
    }
}

@Composable
internal fun RowDivider() {
    Box(
        Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(Ink.colors.line)
    )
}

@Composable
internal fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Ink.colors
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AppType.bodyMedium, color = c.text)
            if (subtitle != null) Text(subtitle, style = AppType.caption, color = c.muted)
        }
        Spacer(Modifier.width(16.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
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

@Composable
internal fun ValueRow(
    title: String,
    subtitle: String?,
    value: String,
    onClick: (() -> Unit)?,
    titleColor: Color = Ink.colors.text,
) {
    val c = Ink.colors
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AppType.bodyMedium, color = titleColor)
            if (subtitle != null) Text(subtitle, style = AppType.caption, color = c.muted)
        }
        if (value.isNotEmpty()) {
            Spacer(Modifier.width(16.dp))
            Text(value, style = AppType.valueSmall, color = c.down)
        }
    }
}

@Composable
internal fun AccentPicker(settings: AppSettings, onAccent: (Accent) -> Unit, onDynamic: () -> Unit) {
    val c = Ink.colors
    val dynamicAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val selectedLabel = if (settings.dynamicColor && dynamicAvailable) "Material You" else settings.accent.label

    Column(Modifier.padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Accent", style = AppType.bodyMedium, color = c.text, modifier = Modifier.weight(1f))
            Text(selectedLabel, style = AppType.caption, color = c.muted)
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Accent.entries.forEach { accent ->
                val isSelected = !(settings.dynamicColor && dynamicAvailable) && settings.accent == accent
                Swatch(selected = isSelected, onClick = { onAccent(accent) }) {
                    Canvas(Modifier.fillMaxSize()) {
                        val a = Color(if (c.isDark) accent.downDark else accent.downLight)
                        val b = Color(if (c.isDark) accent.upDark else accent.upLight)
                        drawArc(a, startAngle = 90f, sweepAngle = 180f, useCenter = true)
                        drawArc(b, startAngle = 270f, sweepAngle = 180f, useCenter = true)
                    }
                }
            }
            if (dynamicAvailable) {
                Swatch(selected = settings.dynamicColor, onClick = onDynamic) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(
                            Brush.sweepGradient(
                                listOf(
                                    Color(0xFFFF6B6B), Color(0xFFFFB84D), Color(0xFF4ADE9C),
                                    Color(0xFF7C9BFF), Color(0xFFC792FF), Color(0xFFFF6B6B),
                                )
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Swatch(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val c = Ink.colors
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .then(if (selected) Modifier.border(2.dp, c.text, CircleShape) else Modifier)
            .padding(5.dp)
            .clip(CircleShape),
    ) { content() }
}

@Composable
internal fun LimitDialog(title: String, currentBytes: Long, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    val c = Ink.colors
    val mb = 1_048_576.0
    val gb = 1_073_741_824.0
    var unitIndex by remember { mutableIntStateOf(if (currentBytes == 0L || currentBytes >= gb) 1 else 0) }
    var text by remember {
        mutableStateOf(
            if (currentBytes <= 0L) {
                ""
            } else {
                val v = currentBytes / (if (unitIndex == 1) gb else mb)
                if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.card,
        titleContentColor = c.text,
        textContentColor = c.muted,
        title = { Text(title) },
        text = {
            Column {
                Text("Leave empty to turn the limit off.")
                Spacer(Modifier.height(16.dp))
                val parsedValue = text.trim().toDoubleOrNull()
                val isInvalid = text.isNotBlank() && parsedValue == null

                OutlinedTextField(
                    value = text,
                    onValueChange = { input -> text = input.replace(',', '.').filter { ch -> ch.isDigit() || ch == '.' }.take(7) },
                    singleLine = true,
                    isError = isInvalid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    placeholder = { Text("5") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (isInvalid) c.danger else c.down,
                        unfocusedBorderColor = if (isInvalid) c.danger else c.line,
                        cursorColor = c.down,
                        focusedTextColor = c.text,
                        unfocusedTextColor = c.text,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isInvalid) {
                    Spacer(Modifier.height(4.dp))
                    Text("Please enter a valid number", style = AppType.caption, color = c.danger)
                }
                Spacer(Modifier.height(12.dp))
                Segmented(listOf("MB", "GB"), unitIndex, { unitIndex = it })
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val value = text.trim().toDoubleOrNull() ?: 0.0
                    onSave((value * (if (unitIndex == 1) gb else mb)).toLong())
                },
                enabled = text.isBlank() || text.trim().toDoubleOrNull() != null,
            ) { Text("Save", color = c.down) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.text) }
        },
    )
}

// endregion

internal fun openBatterySettings(context: Context) {
    val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(android.net.Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

@Suppress("DEPRECATION")
internal fun versionName(context: Context): String = try {
    "v" + (context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "")
} catch (_: Exception) {
    ""
}

@Composable
internal fun CycleDialog(
    settings: AppSettings,
    onDismiss: () -> Unit,
    onMonthly: (Int) -> Unit,
    onPack: (Int) -> Unit,
) {
    val c = Ink.colors
    val packs = listOf(7, 15, 28, 30)
    var mode by remember { mutableIntStateOf(settings.cycleMode.ordinal) }
    var day by remember { mutableStateOf(settings.cycleResetDay.toString()) }
    var pack by remember { mutableIntStateOf(packs.indexOf(settings.cyclePackDays).let { if (it < 0) 3 else it }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.card,
        titleContentColor = c.text,
        textContentColor = c.muted,
        title = { Text("Data cycle") },
        text = {
            Column {
                Segmented(listOf("Monthly", "Data pack"), mode, { mode = it })
                Spacer(Modifier.height(16.dp))
                if (mode == 0) {
                    OutlinedTextField(
                        value = day,
                        onValueChange = { input -> day = input.filter { it.isDigit() }.take(2) },
                        singleLine = true,
                        label = { Text("Reset day (1–28)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text("Pack length. A new pack length starts counting today.")
                    Spacer(Modifier.height(12.dp))
                    Segmented(packs.map { "$it d" }, pack, { pack = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = mode == 1 || (day.toIntOrNull() ?: 0) in 1..28,
                onClick = { if (mode == 0) onMonthly(day.toInt()) else onPack(packs[pack]) },
            ) { Text("Save", color = c.down) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.text) } },
    )
}

internal fun shareCsv(context: Context, file: java.io.File?) {
    try {
        requireNotNull(file)
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Export usage"))
    } catch (_: Exception) {
        android.widget.Toast.makeText(context, "Couldn't export usage", android.widget.Toast.LENGTH_SHORT).show()
    }
}

internal fun openStoreListing(context: Context) {
    val id = context.packageName
    fun view(url: String) = context.startActivity(
        Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    try {
        view("market://details?id=$id")
    } catch (_: Exception) {
        runCatching { view("https://play.google.com/store/apps/details?id=$id") }
    }
}
