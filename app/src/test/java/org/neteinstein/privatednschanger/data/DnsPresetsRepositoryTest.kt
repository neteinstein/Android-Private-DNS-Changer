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
}
