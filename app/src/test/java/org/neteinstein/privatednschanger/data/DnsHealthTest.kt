package org.neteinstein.privatednschanger.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsHealthTest {
    private fun failing(
        mode: PrivateDnsMode = PrivateDnsMode.HOSTNAME,
        internet: Boolean = true,
        validated: Boolean = false,
        portal: Boolean = false,
    ) = isPrivateDnsFailing(mode, internet, validated, portal)

    @Test
    fun `connected but unvalidated in hostname mode is a DNS failure`() = assertTrue(failing())

    @Test
    fun `a validated network is healthy`() = assertFalse(failing(validated = true))

    @Test
    fun `no connectivity is not blamed on DNS`() = assertFalse(failing(internet = false))

    @Test
    fun `captive portals are not blamed on DNS`() = assertFalse(failing(portal = true))

    @Test
    fun `only hostname mode can fail`() {
        assertFalse(failing(mode = PrivateDnsMode.AUTOMATIC))
        assertFalse(failing(mode = PrivateDnsMode.OFF))
    }
}
