package org.neteinstein.privatednschanger.pause

import android.Manifest
import android.app.Application
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.PrivateDnsManager
import org.neteinstein.privatednschanger.data.PrivateDnsMode
import org.neteinstein.privatednschanger.data.PrivateDnsToggle
import org.neteinstein.privatednschanger.rules.NetworkRulesMonitor
import org.neteinstein.privatednschanger.rules.NetworkRulesSettings
import org.neteinstein.privatednschanger.rules.RuleAction
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class PauseControllerTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = PrivateDnsManager(app)
    private val presets = DnsPresetsRepository(app)
    private val store = PauseStore(app)
    private val rulesSettings = NetworkRulesSettings(app)
    private val toggle = PrivateDnsToggle(app, manager, presets, store)
    private val rules = NetworkRulesMonitor(app, manager, presets, rulesSettings, store, toggle)
    private val controller = PauseController(app, manager, presets, store, rules, toggle)

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        Settings.Global.putString(app.contentResolver, PrivateDnsManager.KEY_MODE, "off")
        runBlocking {
            store.clear()
            presets.setToggleHost(DnsPresetsRepository.DEFAULT_HOST)
            rulesSettings.setEnabled(false)
        }
    }

    /** Widget refreshes need the main looper, so run off it and pump it. */
    private fun <T> pumping(block: suspend () -> T): T {
        val result = CompletableDeferred<T>()
        CoroutineScope(Dispatchers.Default).launch { result.complete(block()) }
        repeat(1_000) {
            ShadowLooper.idleMainLooper()
            if (result.isCompleted) return result.getCompleted()
            Thread.sleep(10)
        }
        error("Timed out")
    }

    @Test
    fun `pausing remembers the provider in use and resuming restores it`() {
        manager.setHostname("dns.quad9.net")

        assertTrue(pumping { controller.pause(15) }.isSuccess)
        assertEquals(PrivateDnsMode.OFF, manager.currentState().mode)
        val pause = runBlocking { store.current() }!!
        assertEquals("dns.quad9.net", pause.restoreHost)
        assertTrue(pause.untilMillis > System.currentTimeMillis())

        assertTrue(pumping { controller.resume() }.isSuccess)
        assertEquals("dns.quad9.net", manager.currentState().specifier)
        assertEquals(PrivateDnsMode.HOSTNAME, manager.currentState().mode)
        assertNull(runBlocking { store.current() })
    }

    @Test
    fun `pausing while off brings back the widget's provider`() {
        pumping { controller.pause(5) }
        assertEquals(DnsPresetsRepository.DEFAULT_HOST, runBlocking { store.current() }!!.restoreHost)
    }

    @Test
    fun `the timer does nothing if the user already turned Private DNS on`() {
        pumping { controller.pause(5) }
        manager.setAutomatic()

        pumping { controller.onTimerFired() }

        assertEquals(PrivateDnsMode.AUTOMATIC, manager.currentState().mode)
        assertNull(runBlocking { store.current() })
    }

    @Test
    fun `the timer restores the provider when still off`() {
        manager.setHostname("dns.google")
        pumping { controller.pause(5) }

        pumping { controller.onTimerFired() }

        assertEquals(PrivateDnsMode.HOSTNAME, manager.currentState().mode)
        assertEquals("dns.google", manager.currentState().specifier)
    }

    @Test
    fun `a manual toggle ends the pause`() {
        manager.setHostname("dns.google")
        pumping { controller.pause(5) }

        pumping { toggle.toggle() }

        assertEquals(PrivateDnsMode.HOSTNAME, manager.currentState().mode)
        assertNull(runBlocking { store.current() })
    }

    @Test
    fun `rules restore the provider only after a rule changed the mode`() {
        manager.setHostname("dns.google")
        runBlocking { presets.setToggleHost("dns.google") }

        // No rule took over: leave the user's choice alone.
        manager.disable()
        pumping { rules.applyRule(RuleAction.NONE) }
        assertEquals(PrivateDnsMode.OFF, manager.currentState().mode)

        pumping { rules.applyRule(RuleAction.AUTOMATIC) }
        assertEquals(PrivateDnsMode.AUTOMATIC, manager.currentState().mode)
        assertTrue(runBlocking { rulesSettings.overrideActive() })

        pumping { rules.applyRule(RuleAction.NONE) }
        assertEquals("dns.google", manager.currentState().specifier)
        assertEquals(PrivateDnsMode.HOSTNAME, manager.currentState().mode)
        assertTrue(!runBlocking { rulesSettings.overrideActive() })
    }
}
