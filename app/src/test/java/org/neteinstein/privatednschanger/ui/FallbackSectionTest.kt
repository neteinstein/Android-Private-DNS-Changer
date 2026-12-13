package org.neteinstein.privatednschanger.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.neteinstein.privatednschanger.data.PrivateDnsMode
import org.neteinstein.privatednschanger.data.PrivateDnsState
import org.neteinstein.privatednschanger.ui.theme.PrivateDnsTheme
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The "DNS failure detection" section of the settings screen: what it shows and what it calls. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class FallbackSectionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(
        state: MainUiState,
        actions: MainActions = MainActions(),
    ) {
        composeRule.setContent {
            PrivateDnsTheme(darkTheme = false, dynamicColor = false) {
                MainContent(state = state, actions = actions, canAddTile = true)
            }
        }
        composeRule.onNodeWithContentDescription("Settings").performClick()
        // The section sits in the settings list; bring it into composition.
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Revert to Automatic when DNS fails"))
    }

    // The interval picker sits below the section header; on a short screen it can start off-screen.
    private fun scrollToPicker() {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(TAG_PERIODIC_PICKER))
    }

    private fun state(
        enabled: Boolean,
        periodic: Boolean = false,
        periodicMinutes: Int = 30,
    ) = MainUiState(
        hasPermission = true,
        dns = PrivateDnsState(PrivateDnsMode.HOSTNAME, "dns.google"),
        fallbackEnabled = enabled,
        fallbackPeriodic = periodic,
        fallbackPeriodicMinutes = periodicMinutes,
    )

    @Test
    fun `when off only the main switch is shown`() {
        show(state(enabled = false))

        composeRule.onNodeWithText("Revert to Automatic when DNS fails").assertIsDisplayed()
        composeRule.onNodeWithText("Wait before reverting").assertDoesNotExist()
        composeRule.onNodeWithText("Also check periodically").assertDoesNotExist()
    }

    @Test
    fun `the main switch reports the new value`() {
        val calls = mutableListOf<Boolean>()
        show(state(enabled = false), MainActions(onSetFallbackEnabled = { calls += it }))

        composeRule.onNodeWithTag(TAG_FALLBACK_SWITCH).performClick()

        assertEquals(listOf(true), calls)
    }

    @Test
    fun `when on the validation period and the periodic switch appear`() {
        val periods = mutableListOf<Int>()
        show(state(enabled = true), MainActions(onSetFallbackPeriod = { periods += it }))

        composeRule.onNodeWithText("Wait before reverting").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Also check periodically").performScrollTo().assertIsDisplayed()
        // The period picker is the last "5 min" on the screen.
        composeRule
            .onAllNodesWithText("5 min")
            .onLast()
            .performScrollTo()
            .performClick()

        assertEquals(listOf(300), periods)
    }

    @Test
    fun `the periodic switch and its interval picker are wired`() {
        val switched = mutableListOf<Boolean>()
        val intervals = mutableListOf<Int>()
        show(
            state(enabled = true, periodic = true),
            MainActions(onSetFallbackPeriodic = { switched += it }, onSetFallbackPeriodicMinutes = { intervals += it }),
        )

        scrollToPicker()
        composeRule.onNode(hasText("1 h") and hasAnyAncestor(hasTestTag(TAG_PERIODIC_PICKER))).performClick()
        composeRule.onNodeWithTag(TAG_PERIODIC_SWITCH).performClick()

        assertEquals(listOf(60), intervals)
        assertEquals(listOf(false), switched)
    }

    @Test
    fun `an unusual stored interval is still shown as a choice`() {
        show(state(enabled = true, periodic = true, periodicMinutes = 45))
        scrollToPicker()

        composeRule.onNodeWithText("45 min").assertIsDisplayed()
    }
}
