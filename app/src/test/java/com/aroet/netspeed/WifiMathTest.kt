package com.aroet.netspeed

import com.aroet.netspeed.util.WifiMath
import org.junit.Assert.assertEquals
import org.junit.Test

class WifiMathTest {

    @Test
    fun signalPercentMapsDbmRange() {
        assertEquals(100, WifiMath.signalPercent(-50))
        assertEquals(50, WifiMath.signalPercent(-75))
        assertEquals(0, WifiMath.signalPercent(-100))
        assertEquals(100, WifiMath.signalPercent(-30))
        assertEquals(0, WifiMath.signalPercent(-120))
    }

    @Test
    fun bandsAndChannels() {
        assertEquals("2.4 GHz", WifiMath.band(2437))
        assertEquals("5 GHz", WifiMath.band(5180))
        assertEquals("6 GHz", WifiMath.band(5955))
        assertEquals("", WifiMath.band(0))
        assertEquals(1, WifiMath.channel(2412))
        assertEquals(6, WifiMath.channel(2437))
        assertEquals(14, WifiMath.channel(2484))
        assertEquals(36, WifiMath.channel(5180))
        assertEquals(1, WifiMath.channel(5955))
        assertEquals(0, WifiMath.channel(0))
    }
}
