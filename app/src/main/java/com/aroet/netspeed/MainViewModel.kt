package com.aroet.netspeed

import com.aroet.netspeed.data.CycleMode
import com.aroet.netspeed.data.UsageSync
import com.aroet.netspeed.util.CsvExport
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aroet.netspeed.data.Accent
import com.aroet.netspeed.data.AppSettings
import com.aroet.netspeed.data.DayUsage
import com.aroet.netspeed.data.LiveState
import com.aroet.netspeed.data.NetworkSnapshot
import com.aroet.netspeed.data.SpeedRepository
import com.aroet.netspeed.data.SpeedTestError
import com.aroet.netspeed.data.SpeedTestException
import com.aroet.netspeed.data.SpeedTestProgress
import com.aroet.netspeed.data.SpeedTestResult
import com.aroet.netspeed.data.SpeedTestStage
import com.aroet.netspeed.data.SpeedUnit
import com.aroet.netspeed.data.ThemeMode
import com.aroet.netspeed.service.ServiceController
import com.aroet.netspeed.util.AppUsageInfo
import com.aroet.netspeed.util.AppUsageProvider
import com.aroet.netspeed.util.Days
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application
    private val store = (application as InetSpeedApp).settings
    private val db = (application as InetSpeedApp).usageDb
    private val networkRepo = (application as InetSpeedApp).networkRepository

    val settings: StateFlow<AppSettings> = store.state
    val live: StateFlow<LiveState> = SpeedRepository.state
    val networkDetails: StateFlow<NetworkSnapshot> = networkRepo.state
    val diagnostics: StateFlow<NetworkSnapshot> = networkRepo.state

    private val _history = MutableStateFlow<Map<Long, DayUsage>>(emptyMap())
    /** Stored daily usage for the last [HISTORY_DAYS] days, keyed by day. */
    val history: StateFlow<Map<Long, DayUsage>> = _history.asStateFlow()

    private val _speedTestProgress = MutableStateFlow<SpeedTestProgress?>(null)
    val speedTestProgress: StateFlow<SpeedTestProgress?> = _speedTestProgress.asStateFlow()

    private val _speedTestResult = MutableStateFlow<SpeedTestResult?>(null)
    val speedTestResult: StateFlow<SpeedTestResult?> = _speedTestResult.asStateFlow()

    private val _speedTestError = MutableStateFlow<SpeedTestError?>(null)
    val speedTestError: StateFlow<SpeedTestError?> = _speedTestError.asStateFlow()

    private val _testHistory = MutableStateFlow<List<SpeedTestResult>>(emptyList())
    val testHistory: StateFlow<List<SpeedTestResult>> = _testHistory.asStateFlow()

    private val _appUsageList = MutableStateFlow<List<AppUsageInfo>>(emptyList())
    val appUsageList: StateFlow<List<AppUsageInfo>> = _appUsageList.asStateFlow()

    private val _isAppUsageLoading = MutableStateFlow(true)
    val isAppUsageLoading: StateFlow<Boolean> = _isAppUsageLoading.asStateFlow()

    private val _pingResults = MutableStateFlow<List<com.aroet.netspeed.util.PingTargetResult>>(emptyList())
    val pingResults: StateFlow<List<com.aroet.netspeed.util.PingTargetResult>> = _pingResults.asStateFlow()

    private val _isPingTesting = MutableStateFlow(false)
    val isPingTesting: StateFlow<Boolean> = _isPingTesting.asStateFlow()

    private var speedTestJob: Job? = null
    private var appUsageJob: Job? = null
    private var appUsageFromDay = Days.today() - 6

    init {
        detectNetworkDetails()
        loadTestHistory()
        observeUsageTracker()
    }

    private fun observeUsageTracker() {
        viewModelScope.launch {
            (appContext as? InetSpeedApp)?.usageTracker?.revision?.collect {
                loadHistory()
            }
        }
    }

    fun onAppVisible() {
        viewModelScope.launch {
            // Back-fill from system statistics, e.g. right after usage access was granted.
            val synced = withContext(Dispatchers.IO) {
                runCatching { UsageSync.sync(appContext, db, store) }.getOrDefault(false)
            }
            if (synced) (appContext as? InetSpeedApp)?.usageTracker?.notifyExternalChange()
            loadHistory()
        }
        detectNetworkDetails()
        loadAppUsage(appUsageFromDay)
    }

    fun detectNetworkDetails() {
        networkRepo.schedule()
    }

    fun forceNetworkRefresh() {
        networkRepo.refresh()
    }

    fun loadTestHistory() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { db.getSpeedTestHistory() }
            _testHistory.value = list
        }
    }

    fun deleteSpeedTest(id: Long) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { db.deleteSpeedTest(id) }
            loadTestHistory()
        }
    }

    fun runPingTest() {
        viewModelScope.launch {
            _isPingTesting.value = true
            try {
                val results = com.aroet.netspeed.util.PingTester.testAll()
                _pingResults.value = results
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            } finally {
                _isPingTesting.value = false
            }
        }
    }

    /** Per-app usage from the start of [fromDay] until now. */
    fun loadAppUsage(fromDay: Long) {
        appUsageFromDay = fromDay
        appUsageJob?.cancel()
        appUsageJob = viewModelScope.launch {
            _isAppUsageLoading.value = true
            try {
                val list = withContext(Dispatchers.IO) {
                    val start = maxOf(Days.startOfDayMillis(fromDay), store.state.value.usageBaselineMillis)
                    AppUsageProvider.load(appContext, start, System.currentTimeMillis())
                }
                _appUsageList.value = list
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            } finally {
                _isAppUsageLoading.value = false
            }
        }
    }

    fun runSpeedTest(allowFullTestOnMetered: Boolean = false) {
        if (_speedTestProgress.value?.stage in listOf(
                SpeedTestStage.CheckingServers,
                SpeedTestStage.TestingPing,
                SpeedTestStage.TestingDownload,
                SpeedTestStage.TestingUpload
            )
        ) return

        _speedTestError.value = null
        _speedTestResult.value = null
        speedTestJob?.cancel()
        speedTestJob = viewModelScope.launch {
            try {
                val raw = com.aroet.netspeed.data.SpeedTestEngine.run(
                    context = appContext,
                    onProgress = { progress -> _speedTestProgress.value = progress },
                    allowFullTestOnMetered = allowFullTestOnMetered,
                )
                val snap = networkRepo.state.value
                val res = SpeedTestResult(
                    pingMs = raw.pingMs,
                    jitterMs = raw.jitterMs,
                    lossPercent = raw.lossPercent,
                    downloadBps = raw.downloadBps,
                    uploadBps = raw.uploadBps,
                    ispName = snap.ispName,
                    link = snap.link,
                    server = raw.server,
                    dataCapped = raw.dataCapped,
                )
                _speedTestResult.value = res
                _speedTestProgress.value = _speedTestProgress.value?.copy(stage = SpeedTestStage.Completed)
                withContext(Dispatchers.IO) { db.saveSpeedTest(res) }
                loadTestHistory()
            } catch (e: CancellationException) {
                // resetSpeedTest() already cleared the state; writing here could overwrite a newer test.
                throw e
            } catch (e: SpeedTestException) {
                _speedTestError.value = e.error
                _speedTestProgress.value = SpeedTestProgress(stage = SpeedTestStage.Idle)
            } catch (e: Exception) {
                _speedTestError.value = SpeedTestError.Failed
                _speedTestProgress.value = SpeedTestProgress(stage = SpeedTestStage.Idle)
            }
        }
    }

    fun resetSpeedTest() {
        speedTestJob?.cancel()
        _speedTestProgress.value = null
        _speedTestError.value = null
    }

    /** Closes the result card. */
    fun dismissResult() {
        _speedTestResult.value = null
        _speedTestProgress.value = null
    }

    suspend fun loadHistory() {
        val today = Days.today()
        val rows = withContext(Dispatchers.IO) { db.range(today - HISTORY_DAYS + 1, today) }
        _history.value = rows.associateBy { it.day }
    }

    fun setMonitoring(on: Boolean) {
        store.update { it.copy(monitoring = on) }
        if (on) ServiceController.start(appContext) else ServiceController.stop(appContext)
    }

    fun setThemeMode(mode: ThemeMode) = store.update { it.copy(themeMode = mode) }
    fun setPureBlack(on: Boolean) = store.update { it.copy(pureBlack = on) }
    fun setAccent(accent: Accent) = store.update { it.copy(accent = accent, dynamicColor = false) }
    fun setDynamicColor(on: Boolean) = store.update { it.copy(dynamicColor = on) }
    fun setSpeedUnit(unit: SpeedUnit) = store.update { it.copy(speedUnit = unit) }
    fun setShowUpDown(on: Boolean) = store.update { it.copy(showUpDown = on) }
    fun setHideOnLockScreen(on: Boolean) = store.update { it.copy(hideOnLockScreen = on) }
    fun setMonthlyLimit(bytes: Long) {
        store.update { it.copy(monthlyLimitBytes = bytes.coerceAtLeast(0L)) }
        store.resetLimitAlerts()
    }
    fun setDailyLimit(bytes: Long) {
        store.update { it.copy(dailyLimitBytes = bytes.coerceAtLeast(0L)) }
        store.resetLimitAlerts()
    }
    fun setMonthlyCycle(resetDay: Int) {
        store.update { it.copy(cycleMode = CycleMode.Monthly, cycleResetDay = resetDay.coerceIn(1, 28)) }
        store.resetLimitAlerts()
    }
    fun setPackCycle(days: Int) {
        val today = Days.today()
        store.update {
            val keep = it.cycleMode == CycleMode.Pack && it.cyclePackDays == days && it.cyclePackStartDay > 0L
            it.copy(
                cycleMode = CycleMode.Pack,
                cyclePackDays = days,
                cyclePackStartDay = if (keep) it.cyclePackStartDay else today,
            )
        }
        store.resetLimitAlerts()
    }
    fun setHidePublicIp(on: Boolean) = store.update { it.copy(hidePublicIp = on) }

    fun exportUsage(onReady: (java.io.File?) -> Unit) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = java.io.File(appContext.cacheDir, "share").apply { mkdirs() }
                    java.io.File(dir, "netspeed_usage.csv").apply { writeText(CsvExport.usageCsv(db.all())) }
                }.getOrNull()
            }
            onReady(file)
        }
    }
    fun setStartOnBoot(on: Boolean) = store.update { it.copy(startOnBoot = on) }
    fun markNotificationPermissionAsked() = store.update { it.copy(askedNotificationPermission = true) }

    fun clearHistory() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { db.clearUsage() }
            store.update { it.copy(usageBaselineMillis = System.currentTimeMillis()) }
            store.resetLimitAlerts()
            (appContext as? InetSpeedApp)?.usageTracker?.clearAll()
            loadHistory()
        }
    }

    private companion object {
        const val HISTORY_DAYS = 400L
    }
}
