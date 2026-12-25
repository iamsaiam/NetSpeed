package com.aroet.netspeed.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Everything the UI needs from the running meter. Updated by [com.aroet.netspeed.service.SpeedService]. */
data class LiveState(
    val running: Boolean = false,
    val conn: LinkType = LinkType.None,
    val downBps: Long = 0L,
    val upBps: Long = 0L,
    val peakDownBps: Long = 0L,
    val downHistory: List<Long> = emptyList(),
    val upHistory: List<Long> = emptyList(),
    val day: Long = 0L,
    val todayMobile: Long = 0L,
    val todayWifi: Long = 0L,
    /** Mobile bytes used in the current billing cycle. */
    val cycleMobile: Long = 0L,
    val cycleStart: Long = 0L,
)

/** Process-wide holder shared between the foreground service and the UI. */
object SpeedRepository {
    private val _state = MutableStateFlow(LiveState())
    val state: StateFlow<LiveState> = _state.asStateFlow()

    fun update(transform: (LiveState) -> LiveState): LiveState {
        _state.update(transform)
        return _state.value
    }
}
