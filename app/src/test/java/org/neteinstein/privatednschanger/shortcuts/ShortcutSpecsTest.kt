package org.neteinstein.privatednschanger.shortcuts

import org.junit.Assert.assertEquals
import org.junit.Test
import org.neteinstein.privatednschanger.automation.DnsCommand
import org.neteinstein.privatednschanger.data.DnsPreset

class ShortcutSpecsTest {
    private val google = DnsPreset("Google", "dns.google", builtIn = true)
    private val quad9 = DnsPreset("Quad9", "dns.quad9.net", builtIn = true)
    private val adguard = DnsPreset("AdGuard", "dns.adguard-dns.com", builtIn = true)

    @Test
    fun `off and pause come first, then the widget's provider`() {
        val specs = shortcutSpecs(emptyList(), google)
        assertEquals(listOf(DnsCommand.ACTION_TURN_OFF, DnsCommand.ACTION_PAUSE, DnsCommand.ACTION_TURN_ON), specs.map { it.action })
        assertEquals("dns.google", specs.last().host)
        assertEquals("Google", specs.last().label)
    }

    @Test
    fun `favourites replace the widget's provider, up to the limit`() {
        val specs = shortcutSpecs(listOf(quad9, adguard, google), google, max = 4)
        assertEquals(listOf("off", "pause", "use:dns.quad9.net", "use:dns.adguard-dns.com"), specs.map { it.id })
    }
}
