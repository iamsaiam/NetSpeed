package com.aroet.netspeed.data

enum class ThemeMode { System, Light, Dark }

enum class SpeedUnit { Bytes, Bits }

/** How the data-limit cycle is counted. */
enum class CycleMode {
    /** Resets on a fixed day of every month. */
    Monthly,

    /** Repeats every N days from the day the pack was started (7 / 15 / 30 day packs). */
    Pack,
}

data class AppSettings(
    val monitoring: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.System,
    val pureBlack: Boolean = false,
    val accent: Accent = Accent.Ultramarine,
    val dynamicColor: Boolean = false,
    val speedUnit: SpeedUnit = SpeedUnit.Bytes,
    val showUpDown: Boolean = true,
    val hideOnLockScreen: Boolean = false,
    /** Mobile data limit for one billing cycle. 0 = off. */
    val monthlyLimitBytes: Long = 0L,
    /** Mobile data limit for one day. 0 = off. */
    val dailyLimitBytes: Long = 0L,
    val cycleMode: CycleMode = CycleMode.Monthly,
    /** Day of month (1..28) the monthly cycle restarts on. */
    val cycleResetDay: Int = 1,
    val cyclePackDays: Int = 30,
    /** Local epoch day the current pack started on. 0 = not set. */
    val cyclePackStartDay: Long = 0L,
    val startOnBoot: Boolean = true,
    val askedNotificationPermission: Boolean = false,
    val hidePublicIp: Boolean = false,
    /** Usage before this moment is ignored when back-filling from system statistics (set by "Clear history"). */
    val usageBaselineMillis: Long = 0L,
)
