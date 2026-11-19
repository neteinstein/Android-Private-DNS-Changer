package org.neteinstein.privatednschanger.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NetworkStatusTest {
    private val hostname = PrivateDnsState(PrivateDnsMode.HOSTNAME, "dns.google")
    private val working = NetworkStatus(connected = true, validated = true, privateDnsActive = true, privateDnsServer = "dns.google")

    @Test
    fun `health is only reported for a provider hostname`() {
        assertNull(healthOf(working, PrivateDnsState(PrivateDnsMode.OFF, null)))
        assertNull(healthOf(null, hostname))
        assertEquals(DnsHealthStatus.WORKING, healthOf(working, hostname))
        assertEquals(DnsHealthStatus.NOT_WORKING, healthOf(working.copy(validated = false), hostname))
        assertEquals(DnsHealthStatus.OFFLINE, healthOf(working.copy(connected = false), hostname))
    }

    @Test
    fun `a verification succeeds only once Android validated the new provider`() {
        assertEquals(VerifyResult.WORKING, verifyVerdict(working, "DNS.google"))
        assertNull(verifyVerdict(working, "dns.quad9.net"))
        assertNull(verifyVerdict(working.copy(validated = false), "dns.google"))
        assertNull(verifyVerdict(working.copy(privateDnsActive = false), "dns.google"))
    }
}
