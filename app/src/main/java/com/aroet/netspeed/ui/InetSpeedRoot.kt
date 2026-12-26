package com.aroet.netspeed.ui

import com.aroet.netspeed.ads.BannerHolder
import com.aroet.netspeed.ads.LocalBanners
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.selection.selectable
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

        val banners = remember { mutableMapOf<String, BannerHolder>() }
        LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { banners.values.forEach { it.view?.pause() } }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { banners.values.forEach { it.view?.resume() } }
        DisposableEffect(Unit) { onDispose { banners.values.forEach { it.view?.destroy() } } }

        CompositionLocalProvider(LocalBanners provides banners) {
        Scaffold(
            containerColor = c.bg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = { BottomBar(selectedIndex = tab, onSelect = { tab = it }) },
        ) { inner ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(bottom = inner.calculateBottomPadding())
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                contentAlignment = Alignment.TopCenter,
            ) {
                Crossfade(targetState = tab, label = "tabs", modifier = Modifier.widthIn(max = 640.dp)) { current ->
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
                // Keeps scrolled content from colliding with the status bar icons.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsTopHeight(WindowInsets.statusBars)
                        .background(c.bg.copy(alpha = 0.96f)),
                )
            }
        }
        }
    }
}

private data class NavItem(val label: String, val icon: Int)

@Composable
private fun BottomBar(selectedIndex: Int, onSelect: (Int) -> Unit) {
    val c = Ink.colors
    val items = listOf(
        NavItem("Live", R.drawable.ic_nav_live),
        NavItem("Usage", R.drawable.ic_nav_usage),
        NavItem("Settings", R.drawable.ic_nav_settings),
    )
    Column(Modifier.fillMaxWidth().background(c.card)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 8.dp)) {
            items.forEachIndexed { index, item ->
                val isSelected = index == selectedIndex
                val bg by animateColorAsState(
                    if (isSelected) c.down.copy(alpha = 0.16f) else Color.Transparent,
                    label = "navBg",
                )
                Column(
                    Modifier
                        .weight(1f)
                        .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(index) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.clip(RoundedCornerShape(16.dp)).background(bg).padding(horizontal = 20.dp, vertical = 5.dp),
                    ) {
                        AppIcon(item.icon, if (isSelected) c.down else c.muted, size = 22.dp)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(item.label, style = AppType.caption, color = if (isSelected) c.text else c.muted)
                }
            }
        }
    }
}
