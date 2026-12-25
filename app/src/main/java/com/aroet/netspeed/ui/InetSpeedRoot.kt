package com.aroet.netspeed.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.aroet.netspeed.MainViewModel
import com.aroet.netspeed.R
import com.aroet.netspeed.ui.components.AppIcon
import com.aroet.netspeed.ui.screens.DashboardScreen
import com.aroet.netspeed.ui.screens.SettingsScreen
import com.aroet.netspeed.ui.screens.UsageScreen
import com.aroet.netspeed.ui.theme.AppType
import com.aroet.netspeed.ui.theme.InetSpeedTheme
import com.aroet.netspeed.ui.theme.Ink
import kotlinx.coroutines.delay

private fun notificationsEnabled(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled()

private fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.parse("package:${context.packageName}"))
    }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

@Composable
fun InetSpeedRoot(viewModel: MainViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    InetSpeedTheme(settings) {
        val c = Ink.colors
        val context = LocalContext.current
        val live by viewModel.live.collectAsStateWithLifecycle()
        val history by viewModel.history.collectAsStateWithLifecycle()

        var tab by rememberSaveable { mutableIntStateOf(0) }
        val dashboardState = rememberLazyListState()
        val usageState = rememberLazyListState()
        val settingsState = rememberLazyListState()

        androidx.activity.compose.BackHandler(enabled = tab != 0) { tab = 0 }

        // Refresh stored history when app is visible
        val lifecycleOwner = LocalLifecycleOwner.current
        LaunchedEffect(lifecycleOwner) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.loadHistory()
            }
        }

        // Notification permission (Android 13+). Ask once, then offer a banner on the dashboard.
        var notificationsOn by remember { mutableStateOf(notificationsEnabled(context)) }
        var denied by rememberSaveable { mutableStateOf(false) }
        val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            notificationsOn = notificationsEnabled(context)
            if (!granted) denied = true
        }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            notificationsOn = notificationsEnabled(context)
        }
        LaunchedEffect(Unit) {
            if (!notificationsOn &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !viewModel.settings.value.askedNotificationPermission
            ) {
                viewModel.markNotificationPermissionAsked()
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        val allowNotifications: () -> Unit = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !denied) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                openNotificationSettings(context)
            }
        }

        Box(Modifier.fillMaxSize().background(c.bg)) {
            Crossfade(targetState = tab, label = "tabs") { current ->
                when (current) {
                    0 -> DashboardScreen(
                        viewModel = viewModel,
                        live = live,
                        settings = settings,
                        history = history,
                        notificationsOn = notificationsOn,
                        onAllowNotifications = allowNotifications,
                        onMonitoring = viewModel::setMonitoring,
                        listState = dashboardState,
                    )

                    1 -> UsageScreen(
                        viewModel = viewModel,
                        live = live,
                        settings = settings,
                        history = history,
                        listState = usageState,
                    )

                    else -> SettingsScreen(
                        settings = settings,
                        viewModel = viewModel,
                        listState = settingsState,
                    )
                }
            }

            BottomBar(
                selectedIndex = tab,
                onSelect = { tab = it },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

private data class NavItem(val label: String, val icon: Int)

@Composable
private fun BottomBar(selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Ink.colors
    val items = listOf(
        NavItem("Live", R.drawable.ic_nav_live),
        NavItem("Usage", R.drawable.ic_nav_usage),
        NavItem("Settings", R.drawable.ic_nav_settings),
    )
    val shape = RoundedCornerShape(34.dp)
    Row(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 12.dp)
            .clip(shape)
            .background(c.card)
            .border(1.dp, c.line, shape)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEachIndexed { index, item ->
            val isSelected = index == selectedIndex
            val bg by animateColorAsState(if (isSelected) c.down else Color.Transparent, label = "navBg")
            val fg = if (isSelected) c.onAccent else c.muted
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(28.dp))
                    .background(bg)
                    .clickable { onSelect(index) }
                    .semantics {
                        role = Role.Tab
                        contentDescription = item.label
                        selected = isSelected
                    }
                    .padding(horizontal = 18.dp, vertical = 12.dp)
                    .animateContentSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(item.icon, fg, size = 22.dp)
                if (isSelected) {
                    Spacer(Modifier.width(8.dp))
                    Text(item.label, style = AppType.bodyMedium, color = fg)
                }
            }
        }
    }
}
