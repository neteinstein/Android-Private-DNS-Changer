package org.neteinstein.privatednschanger.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.neteinstein.privatednschanger.data.DnsPreset
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.DnsProvider
import org.neteinstein.privatednschanger.data.PrivateDnsMode
import org.neteinstein.privatednschanger.data.PrivateDnsState
import org.neteinstein.privatednschanger.ui.theme.PrivateDnsTheme
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The info button next to each built-in provider and the bottom sheet it opens. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class ProviderInfoSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val opened = mutableListOf<String>()

    private fun show() {
        composeRule.setContent {
            PrivateDnsTheme(darkTheme = false, dynamicColor = false) {
                MainContent(
                    state =
                        MainUiState(
                            hasPermission = true,
                            dns = PrivateDnsState(PrivateDnsMode.HOSTNAME, "dns.google"),
                            toggleHost = "dns.google",
                            presets = DnsPresetsRepository.BUILT_IN + DnsPreset("Home", "home.example.org", builtIn = false),
                        ),
                    actions = MainActions(onOpenUrl = { opened += it }),
                    canAddTile = true,
                )
            }
        }
    }

    @Test
    fun `the info button opens a sheet about that provider`() {
        show()

        composeRule.onNodeWithContentDescription("About Cloudflare").performClick()

        composeRule.onNodeWithTag(TAG_PROVIDER_SHEET).assertIsDisplayed()
        composeRule.onNodeWithText("What it blocks").assertIsDisplayed()
        composeRule.onNodeWithText("Nothing. Every domain resolves normally.").assertIsDisplayed()
        composeRule.onNodeWithText("Cloudflare, Inc. · United States").assertIsDisplayed()
    }

    @Test
    fun `the sheet links to the provider's website and privacy policy`() {
        show()
        composeRule.onNodeWithContentDescription("About Cloudflare").performClick()

        composeRule.onNodeWithText("Website").performClick()
        composeRule.onNodeWithText("Privacy policy").performClick()

        assertEquals(listOf(DnsProvider.CLOUDFLARE.website, DnsProvider.CLOUDFLARE.privacyPolicy), opened)
    }

    @Test
    fun `a provider you added has no info button`() {
        show()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("home.example.org"))

        composeRule.onNodeWithContentDescription("About Home").assertDoesNotExist()
    }
}
