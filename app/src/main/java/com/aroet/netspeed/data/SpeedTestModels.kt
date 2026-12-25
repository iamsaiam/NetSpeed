package com.aroet.netspeed.data

enum class SpeedTestStage { Idle, CheckingServers, TestingPing, TestingDownload, TestingUpload, Completed }

enum class SpeedTestError {
    /** No usable internet connection. */
    Offline,

    /** Connected, but no test server could be reached. */
    NoServer,

    /** Something else went wrong during the test. */
    Failed,
}

class SpeedTestException(
    val error: SpeedTestError,
    message: String? = null,
    cause: Throwable? = null,
) : Exception(message ?: error.name, cause)

/** Live values while a test runs. [fraction] is progress inside the current stage, 0..1. */
data class SpeedTestProgress(
    val stage: SpeedTestStage = SpeedTestStage.Idle,
    val currentBps: Long = 0L,
    val fraction: Float = 0f,
    val pingMs: Long = 0L,
    val downloadBps: Long = 0L,
    val dataCapped: Boolean = false,
    val tryingAlternateServer: Boolean = false,
)

/** What the engine measures. ISP and link type are added by the caller. */
data class RawSpeedTest(
    val pingMs: Long,
    val jitterMs: Long,
    val lossPercent: Int,
    val downloadBps: Long,
    /** 0 when the upload could not be measured. */
    val uploadBps: Long,
    val server: String,
    val dataCapped: Boolean = false,
)

data class SpeedTestResult(
    val id: Long = 0L,
    val pingMs: Long,
    val jitterMs: Long,
    val lossPercent: Int,
    val downloadBps: Long,
    val uploadBps: Long,
    val ispName: String,
    val link: LinkType,
    val server: String,
    val timestamp: Long = System.currentTimeMillis(),
    val dataCapped: Boolean = false,
)

sealed interface SpeedTestUiState {
    data object Idle : SpeedTestUiState
    data class Running(val progress: SpeedTestProgress) : SpeedTestUiState
    data class Done(val result: SpeedTestResult) : SpeedTestUiState
    data class Failed(val error: SpeedTestError) : SpeedTestUiState
}
