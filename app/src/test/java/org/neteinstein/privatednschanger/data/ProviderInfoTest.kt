package org.neteinstein.privatednschanger.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderInfoTest {
    private fun blocks(preset: DnsPreset) = requireNotNull(ProviderInfo.forHost(preset.host)).blocks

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

    @Test
    fun `what a preset blocks agrees with its category`() {
        DnsPresetsRepository.BUILT_IN.forEach { preset ->
            val blocks = blocks(preset)
            when (preset.category) {
                PresetCategory.STANDARD -> {
                    assertTrue("${preset.host} blocks $blocks", BlockTopic.ADS !in blocks && BlockTopic.ADULT !in blocks)
                }

                PresetCategory.BLOCKING -> {
                    assertTrue("${preset.host} blocks $blocks", BlockTopic.ADS in blocks || BlockTopic.MALWARE in blocks)
                }

                PresetCategory.FAMILY -> {
                    assertTrue("${preset.host} blocks $blocks", BlockTopic.ADULT in blocks)
                }

                PresetCategory.CUSTOM -> {
                    error("${preset.host} is built in")
                }
            }
        }
    }

    @Test
    fun `no topics matches every provider, yours included`() {
        assertTrue(ProviderInfo.blocksAll("dns.google", emptySet()))
        assertTrue(ProviderInfo.blocksAll("home.example.org", emptySet()))
    }

    @Test
    fun `a provider you added never matches a topic`() {
        BlockTopic.entries.forEach { assertFalse(ProviderInfo.blocksAll("home.example.org", setOf(it))) }
    }

    @Test
    fun `only providers that block every selected topic match`() {
        val matching =
            DnsPresetsRepository.BUILT_IN
                .filter { ProviderInfo.blocksAll(it.host, setOf(BlockTopic.ADS, BlockTopic.ADULT)) }
                .map { it.host }
                .toSet()

        assertEquals(
            setOf(
                "family.dns.mullvad.net",
                "family.freedns.controld.com",
                "family.adguard-dns.com",
                "child-noads.joindns4.eu",
            ),
            matching,
        )
    }

    @Test
    fun `every combination of topics leaves at least one provider`() {
        val combinations =
            BlockTopic.entries.fold(listOf(emptySet<BlockTopic>())) { acc, topic -> acc + acc.map { it + topic } }
        combinations.forEach { topics ->
            assertTrue("Nothing blocks $topics", DnsPresetsRepository.BUILT_IN.any { ProviderInfo.blocksAll(it.host, topics) })
        }
    }
}
