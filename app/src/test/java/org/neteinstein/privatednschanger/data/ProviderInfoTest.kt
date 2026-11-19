package org.neteinstein.privatednschanger.data

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderInfoTest {
    @Test
    fun `every built-in preset has provider information`() {
        DnsPresetsRepository.BUILT_IN.forEach { preset ->
            assertNotNull("No info for ${preset.host}", ProviderInfo.forHost(preset.host))
        }
    }

    @Test
    fun `a custom hostname has none`() {
        assertNull(ProviderInfo.forHost("home.example.org"))
    }

    @Test
    fun `every provider links to https pages`() {
        DnsProvider.entries.forEach {
            assertTrue(it.website.startsWith("https://"))
            assertTrue(it.privacyPolicy.startsWith("https://"))
        }
    }
}
