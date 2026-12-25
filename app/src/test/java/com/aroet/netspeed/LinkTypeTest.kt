package com.aroet.netspeed

import com.aroet.netspeed.data.LinkType
import org.junit.Assert.assertEquals
import org.junit.Test

class LinkTypeTest {

    @Test
    fun readsOldAndNewStoredValues() {
        assertEquals(LinkType.Wifi, LinkType.fromStored("Wi-Fi"))
        assertEquals(LinkType.Wifi, LinkType.fromStored("Wifi"))
        assertEquals(LinkType.Mobile, LinkType.fromStored("5G/4G Mobile"))
        assertEquals(LinkType.Mobile, LinkType.fromStored("Mobile Data"))
        assertEquals(LinkType.Mobile, LinkType.fromStored("Mobile"))
        assertEquals(LinkType.Ethernet, LinkType.fromStored("Ethernet"))
        assertEquals(LinkType.None, LinkType.fromStored("None"))
        assertEquals(LinkType.Other, LinkType.fromStored("Network"))
        assertEquals(LinkType.Other, LinkType.fromStored("Other"))
        assertEquals(LinkType.Other, LinkType.fromStored(null))
    }
}
