package org.neteinstein.privatednschanger.screenshots

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.PrivateDnsMode
import org.neteinstein.privatednschanger.data.PrivateDnsState
import org.neteinstein.privatednschanger.data.ProviderInfo
import org.neteinstein.privatednschanger.ui.MainActions
import org.neteinstein.privatednschanger.ui.MainContent
import org.neteinstein.privatednschanger.ui.MainUiState
import org.neteinstein.privatednschanger.ui.ProviderInfoContent
import org.neteinstein.privatednschanger.ui.theme.PrivateDnsTheme
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The main screen on a 360 dp phone; goldens live in app/src/test/screenshots. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class MainScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val command = "adb shell pm grant org.neteinstein.privatednschanger android.permission.WRITE_SECURE_SETTINGS"

    private fun show(
        state: MainUiState,
        dark: Boolean = false,
        actions: MainActions = MainActions(),
    ) {
        composeRule.setContent {
            PrivateDnsTheme(darkTheme = dark, dynamicColor = false) {
                MainContent(state = state, actions = actions, canAddTile = true)
            }
        }
    }

    @Test
    fun `provider info sheet`() {
        val preset = DnsPresetsRepository.BUILT_IN.first { it.host == "child.joindns4.eu" }
        composeRule.setContent {
            PrivateDnsTheme(darkTheme = false, dynamicColor = false) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    ProviderInfoContent(preset, requireNotNull(ProviderInfo.forHost(preset.host)), onOpenUrl = {})
                }
            }
        }
        composeRule.onNodeWithText("What it blocks").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/provider_info_sheet.png")
    }

    @Test
    fun on() {
        show(
            MainUiState(
                hasPermission = true,
                grantCommand = command,
                dns = PrivateDnsState(PrivateDnsMode.HOSTNAME, "dns.google"),
                toggleHost = "dns.google",
            ),
        )
        composeRule.onNodeWithText("On").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/main_on.png")
    }

    @Test
    fun filtered() {
        show(
            MainUiState(
                hasPermission = true,
                grantCommand = command,
                dns = PrivateDnsState(PrivateDnsMode.HOSTNAME, "family.adguard-dns.com"),
                toggleHost = "family.adguard-dns.com",
            ),
        )
        composeRule.onNodeWithText("No ads").performClick()
        composeRule.onNodeWithText("No adult content").performClick()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/main_filtered.png")
    }

    @Test
    fun offDark() {
        show(
            MainUiState(
                hasPermission = true,
                grantCommand = command,
                dns = PrivateDnsState(PrivateDnsMode.OFF, "dns.google"),
                toggleHost = "one.one.one.one",
            ),
            dark = true,
        )
        composeRule.onNodeWithText("Turns on: Cloudflare").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/main_off_dark.png")
    }

    @Test
    fun permissionMissing() {
        show(MainUiState(hasPermission = false, grantCommand = command, dns = PrivateDnsState(PrivateDnsMode.OFF, null)))
        composeRule.onNodeWithText("Permission required").assertIsDisplayed()
        composeRule.onNodeWithText(command).assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/main_permission_missing.png")
    }

    private fun showSettings(dark: Boolean) {
        show(
            MainUiState(
                hasPermission = true,
                grantCommand = command,
                dns = PrivateDnsState(PrivateDnsMode.HOSTNAME, "dns.google"),
                toggleHost = "dns.google",
                fallbackEnabled = true,
            ),
            dark = dark,
        )
        composeRule.onNodeWithContentDescription("Settings").performClick()
    }

    @Test
    fun settings() {
        showSettings(dark = false)
        composeRule.onNodeWithText("System mode").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/settings.png")
    }

    @Test
    fun settingsAboutDark() {
        showSettings(dark = true)
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Made by Pedro Vicente"))
        composeRule.onNodeWithText("Made by Pedro Vicente").assertExists()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/settings_about_dark.png")
    }

    @Test
    fun actionsAreWired() {
        val calls = mutableListOf<String>()
        show(
            MainUiState(
                hasPermission = true,
                grantCommand = command,
                dns = PrivateDnsState(PrivateDnsMode.OFF, null),
            ),
            actions =
                MainActions(
                    onToggle = { calls += "toggle" },
                    onUseHostname = { calls += "use:$it" },
                    onAddWidget = { calls += "widget" },
                    onAddTile = { calls += "tile" },
                    onOpenPrivacyPolicy = { calls += "privacy" },
                    onOpenSource = { calls += "source" },
                    onOpenUrl = { calls += "url:$it" },
                ),
        )
        composeRule.onNodeWithText("Add widget").performClick()
        composeRule.onNodeWithText("Add quick tile").performClick()
        composeRule.onNodeWithText("Quad9").performClick()
        composeRule.onNodeWithText("Off").performClick()
        composeRule.onNodeWithContentDescription("Settings").performClick()
        // The footer sits past the end of the settings list; scroll it into composition first.
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Privacy policy"))
        composeRule.onNodeWithText("Privacy policy").performClick()
        composeRule.onNodeWithText("Source code").performClick()
        composeRule.onNodeWithText("Made by Pedro Vicente").performScrollTo().performClick()
        composeRule.onNodeWithText("Signum Wi-Fi").performScrollTo().performClick()
        assertEquals(
            listOf(
                "widget",
                "tile",
                "use:dns.quad9.net",
                "toggle",
                "privacy",
                "source",
                "url:https://pedrovicente.pt",
                "url:https://play.google.com/store/apps/details?id=org.neteinstein.wifidoctor",
            ),
            calls,
        )
    }
}
