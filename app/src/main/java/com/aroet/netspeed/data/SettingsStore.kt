package com.aroet.netspeed.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small SharedPreferences-backed settings holder that exposes a [StateFlow]. */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    init {
        // One-time move to the Clay theme for people upgrading from 2.x, who have the old accent stored.
        if (prefs.getInt(KEY_THEME_VERSION, 0) < THEME_VERSION) {
            prefs.edit()
                .putString("accent", Accent.Clay.name)
                .putBoolean("dynamicColor", false)
                .putInt(KEY_THEME_VERSION, THEME_VERSION)
                .apply()
        }
    }

    private val _state = MutableStateFlow(read())
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    @Synchronized
    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_state.value)
        write(next)
        _state.value = next
    }

    // ---- limit alert bookkeeping: which threshold was already announced for which cycle / day ----

    fun cycleAlertKey(): Long = prefs.getLong(KEY_CYCLE_KEY, NO_KEY)
    fun cycleAlertPercent(): Int = prefs.getInt(KEY_CYCLE_PCT, 0)

    fun setCycleAlert(key: Long, percent: Int) {
        prefs.edit().putLong(KEY_CYCLE_KEY, key).putInt(KEY_CYCLE_PCT, percent).apply()
    }

    fun dailyAlertKey(): Long = prefs.getLong(KEY_DAILY_KEY, NO_KEY)
    fun dailyAlertPercent(): Int = prefs.getInt(KEY_DAILY_PCT, 0)

    fun setDailyAlert(key: Long, percent: Int) {
        prefs.edit().putLong(KEY_DAILY_KEY, key).putInt(KEY_DAILY_PCT, percent).apply()
    }

    /** Forget announced thresholds, for example after the limit was changed or history was cleared. */
    fun resetLimitAlerts() {
        prefs.edit()
            .remove(KEY_CYCLE_KEY).remove(KEY_CYCLE_PCT)
            .remove(KEY_DAILY_KEY).remove(KEY_DAILY_PCT)
            .apply()
    }

    fun lastUsageSync(): Long = prefs.getLong(KEY_LAST_SYNC, 0L)

    fun setLastUsageSync(millis: Long) {
        prefs.edit().putLong(KEY_LAST_SYNC, millis).apply()
    }

    private fun read(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            monitoring = prefs.getBoolean("monitoring", d.monitoring),
            themeMode = enumOf(prefs.getString("themeMode", null), d.themeMode),
            pureBlack = prefs.getBoolean("pureBlack", d.pureBlack),
            accent = enumOf(prefs.getString("accent", null), d.accent),
            dynamicColor = prefs.getBoolean("dynamicColor", d.dynamicColor),
            speedUnit = enumOf(prefs.getString("speedUnit", null), d.speedUnit),
            showUpDown = prefs.getBoolean("showUpDown", d.showUpDown),
            hideOnLockScreen = prefs.getBoolean("hideOnLockScreen", d.hideOnLockScreen),
            monthlyLimitBytes = prefs.getLong("monthlyLimitBytes", d.monthlyLimitBytes),
            dailyLimitBytes = prefs.getLong("dailyLimitBytes", d.dailyLimitBytes),
            cycleMode = enumOf(prefs.getString("cycleMode", null), d.cycleMode),
            cycleResetDay = prefs.getInt("cycleResetDay", d.cycleResetDay).coerceIn(1, 28),
            cyclePackDays = prefs.getInt("cyclePackDays", d.cyclePackDays).coerceIn(1, 365),
            cyclePackStartDay = prefs.getLong("cyclePackStartDay", d.cyclePackStartDay),
            startOnBoot = prefs.getBoolean("startOnBoot", d.startOnBoot),
            askedNotificationPermission = prefs.getBoolean("askedNotif", d.askedNotificationPermission),
            hidePublicIp = prefs.getBoolean("hidePublicIp", d.hidePublicIp),
            usageBaselineMillis = prefs.getLong("usageBaselineMillis", d.usageBaselineMillis),
        )
    }

    private fun write(s: AppSettings) {
        prefs.edit()
            .putBoolean("monitoring", s.monitoring)
            .putString("themeMode", s.themeMode.name)
            .putBoolean("pureBlack", s.pureBlack)
            .putString("accent", s.accent.name)
            .putBoolean("dynamicColor", s.dynamicColor)
            .putString("speedUnit", s.speedUnit.name)
            .putBoolean("showUpDown", s.showUpDown)
            .putBoolean("hideOnLockScreen", s.hideOnLockScreen)
            .putLong("monthlyLimitBytes", s.monthlyLimitBytes)
            .putLong("dailyLimitBytes", s.dailyLimitBytes)
            .putString("cycleMode", s.cycleMode.name)
            .putInt("cycleResetDay", s.cycleResetDay.coerceIn(1, 28))
            .putInt("cyclePackDays", s.cyclePackDays.coerceIn(1, 365))
            .putLong("cyclePackStartDay", s.cyclePackStartDay)
            .putBoolean("startOnBoot", s.startOnBoot)
            .putBoolean("askedNotif", s.askedNotificationPermission)
            .putBoolean("hidePublicIp", s.hidePublicIp)
            .putLong("usageBaselineMillis", s.usageBaselineMillis)
            .apply()
    }

    private inline fun <reified E : Enum<E>> enumOf(name: String?, fallback: E): E =
        name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: fallback

    private companion object {
        const val KEY_THEME_VERSION = "themeVersion"
        const val THEME_VERSION = 2
        const val NO_KEY = Long.MIN_VALUE
        const val KEY_CYCLE_KEY = "cycleAlertKey"
        const val KEY_CYCLE_PCT = "cycleAlertPercent"
        const val KEY_DAILY_KEY = "dailyAlertKey"
        const val KEY_DAILY_PCT = "dailyAlertPercent"
        const val KEY_LAST_SYNC = "lastUsageSync"
    }
}
