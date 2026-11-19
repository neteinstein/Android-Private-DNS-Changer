package org.neteinstein.privatednschanger.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NextToggleTargetTest {
    private val off = PrivateDnsState(PrivateDnsMode.OFF, null)

    private fun on(host: String) = PrivateDnsState(PrivateDnsMode.HOSTNAME, host)

    @Test
    fun `without a cycle it switches between off and the toggle host`() {
        assertEquals("dns.google", nextToggleTarget(off, "dns.google", emptyList()))
        assertNull(nextToggleTarget(on("dns.google"), "dns.google", emptyList()))
        // One favourite is not a cycle.
        assertEquals("dns.google", nextToggleTarget(off, "dns.google", listOf("dns.quad9.net")))
    }

    @Test
    fun `automatic counts as off`() {
        assertEquals("dns.google", nextToggleTarget(PrivateDnsState(PrivateDnsMode.AUTOMATIC, null), "dns.google", emptyList()))
    }

    @Test
    fun `a cycle steps through favourites and then off`() {
        val cycle = listOf("a.example", "b.example", "c.example")
        assertEquals("a.example", nextToggleTarget(off, "x.example", cycle))
        assertEquals("b.example", nextToggleTarget(on("a.example"), "x.example", cycle))
        assertEquals("c.example", nextToggleTarget(on("b.example"), "x.example", cycle))
        assertNull(nextToggleTarget(on("c.example"), "x.example", cycle))
        // A provider outside the cycle goes to off.
        assertNull(nextToggleTarget(on("other.example"), "x.example", cycle))
    }
}
