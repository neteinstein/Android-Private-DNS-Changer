package org.neteinstein.privatednschanger.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class NetworkRulesTest {
    private val rules =
        NetworkRules(
            enabled = true,
            wifi = RuleAction.OFF,
            cellular = RuleAction.NONE,
            vpn = RuleAction.AUTOMATIC,
        )

    @Test
    fun `the network type picks the rule`() {
        assertEquals(RuleAction.OFF, ruleFor(rules, NetworkSnapshot(NetworkKind.WIFI)))
        assertEquals(RuleAction.NONE, ruleFor(rules, NetworkSnapshot(NetworkKind.CELLULAR)))
        assertEquals(RuleAction.NONE, ruleFor(rules, NetworkSnapshot(NetworkKind.ETHERNET)))
    }

    @Test
    fun `a VPN rule wins over the network underneath`() {
        assertEquals(RuleAction.AUTOMATIC, ruleFor(rules, NetworkSnapshot(NetworkKind.WIFI, vpn = true)))
        assertEquals(RuleAction.OFF, ruleFor(rules.copy(vpn = RuleAction.NONE), NetworkSnapshot(NetworkKind.WIFI, vpn = true)))
    }

    @Test
    fun `nothing applies while rules are off or there is no network`() {
        assertEquals(RuleAction.NONE, ruleFor(rules.copy(enabled = false), NetworkSnapshot(NetworkKind.WIFI)))
        assertEquals(RuleAction.NONE, ruleFor(rules, NetworkSnapshot(NetworkKind.NONE)))
    }

    @Test
    fun `the key tells networks apart`() {
        assertEquals("WIFI", NetworkSnapshot(NetworkKind.WIFI).key)
        assertEquals("WIFI:vpn", NetworkSnapshot(NetworkKind.WIFI, vpn = true).key)
        assertNotEquals(NetworkSnapshot(NetworkKind.WIFI).key, NetworkSnapshot(NetworkKind.CELLULAR).key)
    }
}
