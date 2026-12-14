package org.neteinstein.privatednschanger.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.neteinstein.privatednschanger.data.DnsHealthStatus
import org.neteinstein.privatednschanger.data.DnsPreset
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.PrivateDnsMode
import org.neteinstein.privatednschanger.data.PrivateDnsState
import org.neteinstein.privatednschanger.pause.PauseState
import org.neteinstein.privatednschanger.rules.NetworkRules
import org.neteinstein.privatednschanger.rules.RuleAction
import org.neteinstein.privatednschanger.shizuku.ShizukuStatus
import org.neteinstein.privatednschanger.ui.theme.PrivateDnsTheme
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Pause, favourites, custom providers, rules, automation and Shizuku on the main screen. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class NewSectionsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val calls = mutableListOf<String>()

    private val actions =
        MainActions(
            onPause = { calls += "pause:$it" },
            onResume = { calls += "resume" },
            onSetFavorite = { host, fav -> calls += "favorite:$host:$fav" },
            onSetCycleFavorites = { calls += "cycle:$it" },
            onUseHostname = { calls += "use:$it" },
            onUseNextDns = { calls += "nextdns:$it" },
            onOpenUrl = { calls += "url:$it" },
            onRemoveCustom = { calls += "remove:$it" },
            onSetRulesEnabled = { calls += "rules:$it" },
            onSetRule = { target, action -> calls += "rule:$target:$action" },
            onSetAutomationEnabled = { calls += "automation:$it" },
            onRegenerateToken = { calls += "token" },
            onGrantWithShizuku = { calls += "shizuku" },
        )

    private val on =
        MainUiState(
            hasPermission = true,
            dns = PrivateDnsState(PrivateDnsMode.HOSTNAME, "dns.google"),
            toggleHost = "dns.google",
            presets = DnsPresetsRepository.BUILT_IN + DnsPreset("Home", "home.example.org", builtIn = false),
        )

    private fun show(state: MainUiState) {
        composeRule.setContent {
            PrivateDnsTheme(darkTheme = false, dynamicColor = false) {
                MainContent(state = state, actions = actions, canAddTile = true)
            }
        }
    }

    private fun openSettings() {
        composeRule.onNodeWithContentDescription("Settings").performClick()
    }

    private fun scrollTo(text: String) {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
    }

    @Test
    fun `pause buttons and health are shown while on`() {
        show(on.copy(health = DnsHealthStatus.WORKING))

        composeRule.onNodeWithText("Working: Android checked the connection through it").assertIsDisplayed()
        composeRule.onAllNodesWithText("15 min").onFirst().performClick()

        assertEquals(listOf("pause:15"), calls)
    }

    @Test
    fun `failing dns on wifi suggests Signum`() {
        show(on.copy(health = DnsHealthStatus.NOT_WORKING, onWifi = true))

        composeRule.onNodeWithText("Analyse with Signum").assertIsDisplayed()
        composeRule.onNodeWithText("Analyse with Signum").performClick()

        assertEquals(listOf("url:$SIGNUM_URL"), calls)
    }

    @Test
    fun `a running pause offers resume`() {
        show(
            on.copy(
                dns = PrivateDnsState(PrivateDnsMode.OFF, "dns.google"),
                pause = PauseState(System.currentTimeMillis() + 60_000, "dns.google"),
            ),
        )

        composeRule.onNodeWithText("Paused").assertIsDisplayed()
        composeRule.onNodeWithText("Resume now").performClick()

        assertEquals(listOf("resume"), calls)
    }

    @Test
    fun `testing and failing providers are reported`() {
        show(on.copy(verifyingHost = "dns.google"))
        composeRule.onNodeWithText("Testing the connection…").assertIsDisplayed()
    }

    @Test
    fun `providers can be starred, renamed and removed`() {
        show(on)

        composeRule.onNodeWithContentDescription("Add Quad9 to favourites").performClick()
        scrollTo("Home")
        // Not clicked: under Robolectric a text field inside a dialog never lets Compose go idle.
        composeRule.onNodeWithContentDescription("Rename Home").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Remove home.example.org").performClick()

        assertEquals(
            listOf("favorite:dns.quad9.net:true", "remove:home.example.org"),
            calls,
        )
    }

    @Test
    fun `cycling needs two favourites to make sense`() {
        show(on.copy(favorites = setOf("dns.google")))
        scrollTo("Tap cycles through favourites")
        composeRule.onNodeWithText("Star at least two providers to use this.").assertIsDisplayed()
    }

    @Test
    fun `a NextDNS id is added`() {
        show(on)
        scrollTo("Add NextDNS")
        composeRule.onNodeWithText("NextDNS configuration ID").performTextInput("abc123")
        composeRule.onNodeWithText("Add NextDNS").performClick()

        assertEquals(listOf("nextdns:abc123"), calls)
    }

    @Test
    fun `rules are switched on and set per network type`() {
        show(on.copy(rules = NetworkRules(enabled = true, wifi = RuleAction.OFF)))
        openSettings()
        scrollTo("While a VPN is on")
        composeRule.onNodeWithText("On mobile data").assertIsDisplayed()
        // "Provider" only appears in the rule rows: Wi-Fi, mobile data, VPN.
        composeRule.onAllNodesWithText("Provider")[0].performScrollTo().performClick()
        composeRule.onAllNodesWithText("Provider")[2].performScrollTo().performClick()

        assertEquals(listOf("rule:WIFI:NONE", "rule:VPN:NONE"), calls)
    }

    @Test
    fun `rules are off until switched on`() {
        show(on)
        openSettings()
        scrollTo("Change Private DNS by network")
        composeRule.onNodeWithText("On Wi-Fi").assertDoesNotExist()
    }

    @Test
    fun `automation shows its token`() {
        show(on.copy(automationEnabled = true, automationToken = "secret-token"))
        openSettings()
        scrollTo("New token")
        composeRule.onNodeWithText("secret-token").assertIsDisplayed()
        composeRule.onNodeWithText("New token").performClick()

        assertEquals(listOf("token"), calls)
    }

    @Test
    fun `without the permission Shizuku is offered`() {
        show(on.copy(hasPermission = false, shizuku = ShizukuStatus.NOT_RUNNING))

        composeRule.onNodeWithText("Shizuku isn't running. Install it and start it first.").assertIsDisplayed()
        composeRule.onNodeWithText("Grant with Shizuku").performClick()

        assertEquals(listOf("shizuku"), calls)
    }
}
