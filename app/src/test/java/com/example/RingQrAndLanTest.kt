package com.example

import com.example.sync.LanSyncProtocol
import com.example.sync.RingQrPayload
import com.example.sync.SyncTransport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RingQrAndLanTest {

    @Test
    fun encodeAndParseLanQrRoundTrip() {
        val qr = RingQrPayload.encodeLan(ringCode = "k7m2p9", hostIp = "192.168.43.1", port = 49217)
        val parsed = RingQrPayload.parse(qr)
        assertNotNull(parsed)
        assertEquals(SyncTransport.LAN, parsed?.transport)
        assertEquals("K7M2P9", parsed?.ringCode)
        assertEquals("192.168.43.1", parsed?.hostIp)
        assertEquals(49217, parsed?.port)
    }

    @Test
    fun encodeAndParseCloudQrRoundTrip() {
        val qr = RingQrPayload.encodeCloud("ab3x9z")
        val parsed = RingQrPayload.parse(qr)
        assertNotNull(parsed)
        assertEquals(SyncTransport.CLOUD, parsed?.transport)
        assertEquals("AB3X9Z", parsed?.ringCode)
        assertNull(parsed?.hostIp)
        assertNull(parsed?.port)
    }

    @Test
    fun parsePlainSixCharRingCodeSucceeds() {
        val parsed = RingQrPayload.parse("  q4w8e2  ")
        assertNotNull(parsed)
        assertNull(parsed?.transport)
        assertEquals("Q4W8E2", parsed?.ringCode)
    }

    @Test
    fun parseInvalidQrReturnsNull() {
        assertNull(RingQrPayload.parse(""))
        assertNull(RingQrPayload.parse("https://example.com"))
        assertNull(RingQrPayload.parse("tkdscore://lan?code=12"))
        assertNull(RingQrPayload.parse("1234567"))
    }

    @Test
    fun parseLanQrDropsInvalidIpAndPort() {
        val parsed = RingQrPayload.parse("tkdscore://lan?code=K7M2P9&ip=999.1.2.3&port=99999")
        assertNotNull(parsed)
        assertEquals("K7M2P9", parsed?.ringCode)
        assertNull(parsed?.hostIp)
        assertNull(parsed?.port)
    }

    @Test
    fun nsdServiceNameExtractionAndGeneratedCodeValidity() {
        assertEquals("K7M2P9", LanSyncProtocol.extractRingCodeFromServiceName("TKDRING-K7M2P9"))
        assertEquals("AB3X9Z", LanSyncProtocol.extractRingCodeFromServiceName("tkdring-ab3x9z (2)"))
        assertNull(LanSyncProtocol.extractRingCodeFromServiceName("OTHER-SERVICE"))

        val generated = LanSyncProtocol.generateRingCode()
        assertEquals(6, generated.length)
        assertTrue(LanSyncProtocol.isValidRingCode(generated))
    }

    @Test
    fun nsdServiceTypeMatchingHandlesAndroidDotVariants() {
        assertTrue(LanSyncProtocol.isMatchingServiceType("_tkdscore._tcp."))
        assertTrue(LanSyncProtocol.isMatchingServiceType("_tkdscore._tcp"))
        assertTrue(LanSyncProtocol.isMatchingServiceType("._tkdscore._tcp."))
        assertTrue(LanSyncProtocol.isMatchingServiceType("_TKDSCORE._TCP."))
        assertFalse(LanSyncProtocol.isMatchingServiceType("_http._tcp."))
        assertFalse(LanSyncProtocol.isMatchingServiceType(null))
    }

    @Test
    fun beaconEncodeAndParseUsesAdvertisedOrSenderIp() {
        val withIp = LanSyncProtocol.encodeBeacon("k7m2p9", 49217, "192.168.43.1")
        val parsedWithIp = LanSyncProtocol.parseBeacon(withIp, "192.168.43.99")
        assertNotNull(parsedWithIp)
        assertEquals("K7M2P9", parsedWithIp?.ringCode)
        assertEquals("192.168.43.1", parsedWithIp?.hostIp)
        assertEquals(49217, parsedWithIp?.port)

        val withoutIp = LanSyncProtocol.encodeBeacon("ab3x9z", 49217, null)
        val parsedFallback = LanSyncProtocol.parseBeacon(withoutIp, "192.168.1.50")
        assertNotNull(parsedFallback)
        assertEquals("AB3X9Z", parsedFallback?.ringCode)
        assertEquals("192.168.1.50", parsedFallback?.hostIp)

        assertNull(LanSyncProtocol.parseBeacon("""{"type":"OTHER","ringCode":"AB3X9Z","port":49217}""", "192.168.1.50"))
        assertNull(LanSyncProtocol.parseBeacon("""{"type":"TKDRING_BEACON","ringCode":"12","port":49217}""", "192.168.1.50"))
        assertNull(LanSyncProtocol.parseBeacon("""{"type":"TKDRING_BEACON","ringCode":"AB3X9Z","port":99999}""", "192.168.1.50"))
        assertNull(LanSyncProtocol.parseBeacon(withoutIp, "fe80::1%wlan0"))
    }

    @Test
    fun interfaceFilterExcludesCellularAndVpn() {
        assertTrue(LanSyncProtocol.isExcludedInterfaceName("rmnet_data0"))
        assertTrue(LanSyncProtocol.isExcludedInterfaceName("ccmni0"))
        assertTrue(LanSyncProtocol.isExcludedInterfaceName("tun0"))
        assertTrue(LanSyncProtocol.isExcludedInterfaceName("lo"))
        assertTrue(LanSyncProtocol.isExcludedInterfaceName("dummy0"))
        assertTrue(LanSyncProtocol.isExcludedInterfaceName("v4-rmnet_data1"))

        assertFalse(LanSyncProtocol.isExcludedInterfaceName("wlan0"))
        assertFalse(LanSyncProtocol.isExcludedInterfaceName("ap0"))
        assertFalse(LanSyncProtocol.isExcludedInterfaceName("swlan0"))
        assertFalse(LanSyncProtocol.isExcludedInterfaceName("eth0"))
    }
}
