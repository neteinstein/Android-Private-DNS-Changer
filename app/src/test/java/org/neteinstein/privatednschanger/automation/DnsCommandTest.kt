package org.neteinstein.privatednschanger.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsCommandTest {
    @Test
    fun `actions parse into commands`() {
        assertEquals(DnsCommand.TurnOn(), DnsCommand.parse(DnsCommand.ACTION_TURN_ON, null, null))
        assertEquals(DnsCommand.TurnOn("dns.google"), DnsCommand.parse(DnsCommand.ACTION_TURN_ON, " dns.google ", null))
        assertEquals(DnsCommand.TurnOff, DnsCommand.parse(DnsCommand.ACTION_TURN_OFF, null, null))
        assertEquals(DnsCommand.Automatic, DnsCommand.parse(DnsCommand.ACTION_SET_AUTOMATIC, null, null))
        assertEquals(DnsCommand.Toggle, DnsCommand.parse(DnsCommand.ACTION_TOGGLE, null, null))
        assertEquals(DnsCommand.Resume, DnsCommand.parse(DnsCommand.ACTION_RESUME, null, null))
    }

    @Test
    fun `pause defaults to 15 minutes and is clamped`() {
        assertEquals(DnsCommand.Pause(15), DnsCommand.parse(DnsCommand.ACTION_PAUSE, null, null))
        assertEquals(DnsCommand.Pause(5), DnsCommand.parse(DnsCommand.ACTION_PAUSE, null, 5))
        assertEquals(DnsCommand.Pause(1), DnsCommand.parse(DnsCommand.ACTION_PAUSE, null, -3))
        assertEquals(DnsCommand.Pause(DnsCommand.MAX_PAUSE_MINUTES), DnsCommand.parse(DnsCommand.ACTION_PAUSE, null, 100_000))
    }

    @Test
    fun `unknown actions and invalid hosts are rejected`() {
        assertNull(DnsCommand.parse("com.example.SOMETHING", null, null))
        assertNull(DnsCommand.parse(null, null, null))
        assertNull(DnsCommand.parse(DnsCommand.ACTION_TURN_ON, "not a host", null))
    }

    @Test
    fun `tokens must match exactly`() {
        assertTrue(ControlSettings.matches("abc", "abc"))
        assertFalse(ControlSettings.matches("abc", "abd"))
        assertFalse(ControlSettings.matches("abc", null))
        assertFalse(ControlSettings.matches(null, "abc"))
        assertFalse(ControlSettings.matches("", ""))
    }
}
