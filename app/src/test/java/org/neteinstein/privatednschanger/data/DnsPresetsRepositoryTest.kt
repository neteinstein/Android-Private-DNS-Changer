package org.neteinstein.privatednschanger.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DnsPresetsRepositoryTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val repository = DnsPresetsRepository(app)

    @Test
    fun `built-in presets come first`() =
        runBlocking {
            val presets = repository.presets.first()
            assertEquals(DnsPresetsRepository.BUILT_IN, presets.take(DnsPresetsRepository.BUILT_IN.size))
            assertTrue(presets.take(DnsPresetsRepository.BUILT_IN.size).all { it.builtIn })
        }

    @Test
    fun `toggle host is stored`() =
        runBlocking {
            repository.setToggleHost("dns.quad9.net")
            assertEquals("dns.quad9.net", repository.toggleHost())
            repository.setToggleHost(DnsPresetsRepository.DEFAULT_HOST)
            assertEquals(DnsPresetsRepository.DEFAULT_HOST, repository.toggleHostFlow.first())
        }

    @Test
    fun `custom hosts are added once and removed`() =
        runBlocking {
            val host = "custom-${System.nanoTime()}.dns.nextdns.io"
            repository.addCustom(host)
            repository.addCustom(host)

            val customs = repository.presets.first().filter { it.host == host }
            assertEquals(listOf(DnsPreset(host, host, builtIn = false)), customs)

            repository.removeCustom(host)
            assertFalse(repository.presets.first().any { it.host == host })
        }

    @Test
    fun `built-in hosts are never added as custom`() =
        runBlocking {
            repository.addCustom("dns.google")
            assertEquals(1, repository.presets.first().count { it.host == "dns.google" })
        }

    @Test
    fun `custom providers can be named and renamed`() =
        runBlocking {
            val host = "named-${System.nanoTime()}.example.org"
            repository.addCustom(host, "Home")
            assertEquals("Home", repository.nameOf(host))

            repository.renameCustom(host, "  Office ")
            assertEquals("Office", repository.nameOf(host))

            repository.renameCustom(host, "")
            assertEquals(host, repository.nameOf(host))

            // Built-ins can't be renamed.
            repository.renameCustom("dns.google", "Mine")
            assertEquals("Google", repository.nameOf("dns.google"))
            repository.removeCustom(host)
        }

    @Test
    fun `favourites follow the list order and go with removed providers`() =
        runBlocking {
            val host = "fav-${System.nanoTime()}.example.org"
            repository.addCustom(host)
            repository.setFavorite(host, true)
            repository.setFavorite("dns.quad9.net", true)
            repository.setFavorite("dns.google", true)
            assertEquals(listOf("dns.google", "dns.quad9.net", host), repository.favorites().map { it.host })

            repository.removeCustom(host)
            repository.setFavorite("dns.google", false)
            assertEquals(listOf("dns.quad9.net"), repository.favorites().map { it.host })

            repository.setCycleFavorites(true)
            assertTrue(repository.cycleFavorites())
        }

    @Test
    fun `presets are grouped and NextDNS ids become hostnames`() {
        assertEquals(PresetCategory.STANDARD, DnsPresetsRepository.BUILT_IN.first().category)
        assertTrue(DnsPresetsRepository.BUILT_IN.any { it.category == PresetCategory.FAMILY })
        assertTrue(DnsPresetsRepository.BUILT_IN.all { PrivateDnsManager.isValidHostname(it.host) })
        assertEquals(
            DnsPresetsRepository.BUILT_IN.size,
            DnsPresetsRepository.BUILT_IN
                .map { it.host }
                .toSet()
                .size,
        )
        assertEquals("abc123.dns.nextdns.io", DnsPresetsRepository.nextDnsHost(" ABC123 "))
        assertTrue(DnsPresetsRepository.isValidNextDnsId("abc123"))
        assertFalse(DnsPresetsRepository.isValidNextDnsId("abc.123"))
        assertFalse(DnsPresetsRepository.isValidNextDnsId(""))
    }
}
