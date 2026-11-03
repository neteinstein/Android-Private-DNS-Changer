package org.neteinstein.privatednschanger.data

import org.junit.Assert.assertEquals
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

class VerifyRevertTest {
    @Test
    fun `validated on Automatic means DNS was the problem`() =
        assertEquals(RevertVerdict.KEEP_AUTOMATIC, verifyRevert(PrivateDnsMode.AUTOMATIC, validated = true))

    @Test
    fun `still unvalidated on Automatic means restore the provider`() =
        assertEquals(RevertVerdict.RESTORE_HOSTNAME, verifyRevert(PrivateDnsMode.AUTOMATIC, validated = false))

    @Test
    fun `a mode the user changed meanwhile is left alone`() {
        assertEquals(RevertVerdict.LEAVE_ALONE, verifyRevert(PrivateDnsMode.OFF, validated = false))
        assertEquals(RevertVerdict.LEAVE_ALONE, verifyRevert(PrivateDnsMode.HOSTNAME, validated = true))
    }
}
