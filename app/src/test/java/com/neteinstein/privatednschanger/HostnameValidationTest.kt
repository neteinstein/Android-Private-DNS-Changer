package com.neteinstein.privatednschanger

import com.neteinstein.privatednschanger.data.PrivateDnsManager.Companion.isValidHostname
import com.neteinstein.privatednschanger.data.PrivateDnsMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostnameValidationTest {
    @Test
    fun validHostnames() {
        listOf("dns.google", "one.one.one.one", "dns.adguard-dns.com", "abc123.dns.nextdns.io.")
            .forEach { assertTrue(it, isValidHostname(it)) }
    }

    @Test
    fun invalidHostnames() {
        listOf("", "localhost", "-bad.com", "bad-.com", "a..b", "has space.com", "https://dns.google", "a".repeat(254) + ".com")
            .forEach { assertFalse(it, isValidHostname(it)) }
    }

    @Test
    fun modeParsing() {
        assertEquals(PrivateDnsMode.OFF, PrivateDnsMode.fromValue("off"))
        assertEquals(PrivateDnsMode.HOSTNAME, PrivateDnsMode.fromValue("hostname"))
        assertEquals(PrivateDnsMode.AUTOMATIC, PrivateDnsMode.fromValue("opportunistic"))
        assertEquals(PrivateDnsMode.AUTOMATIC, PrivateDnsMode.fromValue(null))
    }
}
