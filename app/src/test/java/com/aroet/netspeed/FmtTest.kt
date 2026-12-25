package com.aroet.netspeed

import com.aroet.netspeed.data.SpeedUnit
import com.aroet.netspeed.util.Fmt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FmtTest {

    @Test
    fun byteSpeedsScaleThroughUnits() {
        assertEquals("0" to "B/s", Fmt.speed(0, SpeedUnit.Bytes))
        assertEquals("512" to "B/s", Fmt.speed(512, SpeedUnit.Bytes))
        assertEquals("2" to "KB/s", Fmt.speed(1536, SpeedUnit.Bytes))
        assertEquals("1.4" to "MB/s", Fmt.speed(1_500_000, SpeedUnit.Bytes))
    }

    @Test
    fun bitSpeedsUseDecimalUnits() {
        assertEquals("1.0" to "Mbps", Fmt.speed(125_000, SpeedUnit.Bits))
        assertEquals("8" to "bps", Fmt.speed(1, SpeedUnit.Bits))
    }

    @Test
    fun testSpeedIsAlwaysInBits() {
        assertEquals("100" to "Mbps", Fmt.testSpeed(12_500_000))
        assertEquals("10.0" to "Mbps", Fmt.testSpeed(1_250_000))
        assertEquals("1.0" to "Gbps", Fmt.testSpeed(125_000_000))
        assertEquals("0" to "bps", Fmt.testSpeed(0))
        assertEquals("0" to "bps", Fmt.testSpeed(-5))
        assertEquals("93.6 Mbps", Fmt.testSpeedText(11_700_000))
    }

    @Test
    fun dataSizesStartAtMegabytes() {
        assertEquals("0" to "MB", Fmt.bytes(0))
        assertEquals("1.00" to "MB", Fmt.bytes(1_048_576))
        assertEquals("150" to "MB", Fmt.bytes(150L * 1_048_576))
        assertEquals("2.00" to "GB", Fmt.bytes(2048L * 1_048_576))
    }

    @Test
    fun fineSizesGoDownToBytes() {
        assertEquals("0" to "B", Fmt.bytesFine(0))
        assertEquals("512" to "B", Fmt.bytesFine(512))
        assertEquals("2.00" to "KB", Fmt.bytesFine(2048))
        assertEquals("5.00" to "MB", Fmt.bytesFine(5L * 1_048_576))
    }

    @Test
    fun meterLevelIsMonotonicAndClamped() {
        assertEquals(0f, Fmt.level(0, SpeedUnit.Bytes), 0.0001f)
        assertEquals(1f, Fmt.level(1000L * 1_048_576, SpeedUnit.Bytes), 0.0001f)
        assertTrue(Fmt.level(1_000_000, SpeedUnit.Bytes) > Fmt.level(10_000, SpeedUnit.Bytes))
        assertTrue(Fmt.level(1_000_000, SpeedUnit.Bits) > Fmt.level(10_000, SpeedUnit.Bits))
    }
}
