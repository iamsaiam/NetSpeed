package com.aroet.netspeed

import com.aroet.netspeed.util.PublicIpLookup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PublicIpLookupTest {

    @Test
    fun parsesIpinfo() {
        val json = """{"ip":"103.145.100.123","hostname":"x","city":"Dhaka","region":"Dhaka Division","country":"BD","loc":"23.7,90.4","org":"AS24389 Grameenphone Ltd.","timezone":"Asia/Dhaka"}"""
        val info = PublicIpLookup.parse(json)
        assertNotNull(info)
        assertEquals("103.145.100.123", info!!.ip)
        assertEquals("Grameenphone Ltd.", info.org)
        assertEquals("Dhaka", info.city)
        assertEquals("BD", info.country)
    }

    @Test
    fun parsesCloudflareMetaWithFullIpv6() {
        val json = """{"hostname":"speed.cloudflare.com","clientIp":"2a00:1450:4001:81b::200e","httpProtocol":"HTTP/2","asn":24389,"asOrganization":"Grameenphone Ltd.","colo":"DAC","country":"BD","city":"Dhaka"}"""
        val info = PublicIpLookup.parse(json)
        assertNotNull(info)
        assertEquals("2a00:1450:4001:81b::200e", info!!.ip)
        assertEquals("Grameenphone Ltd.", info.org)
    }

    @Test
    fun parsesIpifyWithoutOrganisation() {
        val info = PublicIpLookup.parse("""{"ip":"1.2.3.4"}""")
        assertNotNull(info)
        assertEquals("1.2.3.4", info!!.ip)
        assertEquals("", info.org)
    }

    @Test
    fun rejectsGarbage() {
        assertNull(PublicIpLookup.parse("""{"ip":"not an ip"}"""))
        assertNull(PublicIpLookup.parse("{}"))
        assertNull(PublicIpLookup.parse("<html></html>"))
    }

    @Test
    fun decodesEscapes() {
        val info = PublicIpLookup.parse("""{"ip":"1.2.3.4","org":"Caf\u00e9 \"Net\""}""")
        assertEquals("Caf\u00e9 \"Net\"", info!!.org)
    }

    @Test
    fun cleansOrganisationPrefix() {
        assertEquals("Robi Axiata", PublicIpLookup.cleanOrg("AS45245 Robi Axiata"))
        assertEquals("Plain Name", PublicIpLookup.cleanOrg("  Plain Name "))
    }

    @Test
    fun ipShapeCheck() {
        assertTrue(PublicIpLookup.looksLikeIp("192.168.0.1"))
        assertTrue(PublicIpLookup.looksLikeIp("fe80::1"))
        assertFalse(PublicIpLookup.looksLikeIp("hello"))
        assertFalse(PublicIpLookup.looksLikeIp(""))
    }
}
