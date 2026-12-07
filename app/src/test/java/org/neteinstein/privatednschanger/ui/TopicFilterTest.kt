package org.neteinstein.privatednschanger.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.neteinstein.privatednschanger.data.DnsPreset
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.PrivateDnsMode
import org.neteinstein.privatednschanger.data.PrivateDnsState
import org.neteinstein.privatednschanger.ui.theme.PrivateDnsTheme
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The "No ads", "No malware" and "No adult content" chips above the provider list. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class TopicFilterTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(presets: List<DnsPreset> = DnsPresetsRepository.BUILT_IN) {
        composeRule.setContent {
            PrivateDnsTheme(darkTheme = false, dynamicColor = false) {
                MainContent(
                    state =
                        MainUiState(
                            hasPermission = true,
                            dns = PrivateDnsState(PrivateDnsMode.OFF, null),
                            presets = presets,
                        ),
                    actions = MainActions(),
                    canAddTile = true,
                )
            }
        }
    }

    private fun scrollTo(text: String) {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
    }

    @Test
    fun `a topic hides the providers that don't block it`() {
        show()
        scrollTo("dns.google")

        composeRule.onNodeWithText("No adult content").performClick()

        composeRule.onNodeWithText("No adult content").assertIsSelected()
        composeRule.onNodeWithText("dns.google").assertDoesNotExist()
        composeRule.onNodeWithText("dns.adguard-dns.com").assertDoesNotExist()
        scrollTo("family.cloudflare-dns.com")
        composeRule.onNodeWithText("family.cloudflare-dns.com").assertIsDisplayed()
    }

    @Test
    fun `topics add up`() {
        show()

        composeRule.onNodeWithText("No ads").performClick()
        composeRule.onNodeWithText("No adult content").performClick()

        // Cloudflare Family blocks adult content but not ads.
        composeRule.onNodeWithText("family.cloudflare-dns.com").assertDoesNotExist()
        scrollTo("family.adguard-dns.com")
        composeRule.onNodeWithText("family.adguard-dns.com").assertIsDisplayed()
    }

    @Test
    fun `tapping a topic again shows every provider`() {
        show()

        composeRule.onNodeWithText("No malware").performClick()
        composeRule.onNodeWithText("dns.google").assertDoesNotExist()
        composeRule.onNodeWithText("No malware").performClick()

        scrollTo("dns.google")
        composeRule.onNodeWithText("dns.google").assertIsDisplayed()
    }

    @Test
    fun `your own providers are hidden while filtering, with a note`() {
        val note = "Your own providers are hidden while a filter is on, as the app can't tell what they block."
        show(DnsPresetsRepository.BUILT_IN + DnsPreset("Home", "home.example.org", builtIn = false))
        composeRule.onNodeWithText(note).assertDoesNotExist()

        composeRule.onNodeWithText("No ads").performClick()

        composeRule.onNodeWithText(note).assertIsDisplayed()
        composeRule.onNodeWithText("home.example.org").assertDoesNotExist()
    }

    @Test
    fun `no note without providers of your own`() {
        show()

        composeRule.onNodeWithText("No ads").performClick()

        composeRule.onNodeWithText("Your own providers", substring = true).assertDoesNotExist()
    }
}
