package org.neteinstein.privatednschanger.ui

import android.Manifest
import android.app.Application
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.neteinstein.privatednschanger.data.DnsFallbackMonitor
import org.neteinstein.privatednschanger.data.DnsFallbackSettings
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.PrivateDnsManager
import org.neteinstein.privatednschanger.data.PrivateDnsMode
import org.neteinstein.privatednschanger.data.PrivateDnsToggle
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

@RunWith(AndroidJUnit4::class)
class MainViewModelTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = PrivateDnsManager(app)
    private val presets = DnsPresetsRepository(app)
    private val collectors = CoroutineScope(Job() + Dispatchers.Main.immediate)
    private val messages = mutableListOf<String>()
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        Settings.Global.putString(app.contentResolver, PrivateDnsManager.KEY_MODE, "off")
        runBlocking { presets.setToggleHost(DnsPresetsRepository.DEFAULT_HOST) }
        val settings = DnsFallbackSettings(app)
        viewModel =
            MainViewModel(manager, presets, PrivateDnsToggle(app, manager, presets), settings, DnsFallbackMonitor(app, manager, settings))
        // uiState is shared WhileSubscribed, so keep a subscriber, as the screen would.
        collectors.launch { viewModel.uiState.collect {} }
        collectors.launch { viewModel.messages.collect { messages += it } }
    }

    @After
    fun tearDown() = collectors.cancel()

    /** viewModelScope runs on the main looper while DataStore works on IO threads: pump both. */
    private fun eventually(condition: () -> Boolean) {
        repeat(300) {
            ShadowLooper.idleMainLooper()
            if (condition()) return
            Thread.sleep(10)
        }
        error("Condition never met; state = ${viewModel.uiState.value}")
    }

    @Test
    fun `ui state reflects permission, mode and toggle host`() {
        eventually { viewModel.uiState.value.dns != null }

        val state = viewModel.uiState.value
        assertTrue(state.hasPermission)
        assertEquals(PrivateDnsMode.OFF, state.dns!!.mode)
        assertFalse(state.isOn)
        assertEquals(DnsPresetsRepository.DEFAULT_HOST, state.toggleHost)
        assertEquals(manager.grantCommand, state.grantCommand)
    }

    @Test
    fun `useHostname applies it and makes it the toggle host`() {
        viewModel.useHostname("abc.dns.nextdns.io")
        eventually { manager.currentState().specifier == "abc.dns.nextdns.io" }

        assertEquals(PrivateDnsMode.HOSTNAME, manager.currentState().mode)
        eventually { viewModel.uiState.value.isOn && viewModel.uiState.value.toggleHost == "abc.dns.nextdns.io" }
        assertTrue(
            viewModel.uiState.value.presets
                .any { it.host == "abc.dns.nextdns.io" && !it.builtIn },
        )
        eventually { messages.lastOrNull() == "Private DNS set to abc.dns.nextdns.io" }

        viewModel.removeCustom("abc.dns.nextdns.io")
        eventually {
            viewModel.uiState.value.presets
                .none { it.host == "abc.dns.nextdns.io" } &&
                viewModel.uiState.value.toggleHost == DnsPresetsRepository.DEFAULT_HOST
        }
    }

    @Test
    fun `removing the selected custom host that is in use switches Private DNS to the default`() {
        viewModel.useHostname("abc.dns.nextdns.io")
        eventually { manager.currentState().specifier == "abc.dns.nextdns.io" }

        viewModel.removeCustom("abc.dns.nextdns.io")

        eventually { manager.currentState().specifier == DnsPresetsRepository.DEFAULT_HOST }
        assertEquals(PrivateDnsMode.HOSTNAME, manager.currentState().mode)
        eventually { messages.lastOrNull() == "Private DNS set to ${DnsPresetsRepository.DEFAULT_HOST}" }
    }

    @Test
    fun `removing the selected custom host while Private DNS is off leaves it off`() {
        viewModel.useHostname("abc.dns.nextdns.io")
        eventually { manager.currentState().specifier == "abc.dns.nextdns.io" }
        viewModel.disable()

        viewModel.removeCustom("abc.dns.nextdns.io")

        eventually { viewModel.uiState.value.toggleHost == DnsPresetsRepository.DEFAULT_HOST }
        assertEquals(PrivateDnsMode.OFF, manager.currentState().mode)
    }

    @Test
    fun `toggle, disable and automatic change the mode`() {
        viewModel.toggle()
        eventually { manager.currentState().mode == PrivateDnsMode.HOSTNAME }
        eventually { messages.lastOrNull() == "Private DNS turned on" }

        viewModel.toggle()
        eventually { manager.currentState().mode == PrivateDnsMode.OFF }

        viewModel.setAutomatic()
        assertEquals(PrivateDnsMode.AUTOMATIC, manager.currentState().mode)

        viewModel.disable()
        assertEquals(PrivateDnsMode.OFF, manager.currentState().mode)
        eventually { messages.lastOrNull() == "Private DNS turned off" }
    }

    @Test
    fun `a missing permission is reported and reflected in the state`() {
        eventually { viewModel.uiState.value.hasPermission }
        shadowOf(app).denyPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)

        viewModel.disable()

        eventually { messages.isNotEmpty() }
        assertTrue(messages.single().contains(manager.grantCommand))
        eventually { !viewModel.uiState.value.hasPermission }

        shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        viewModel.refreshPermission()
        eventually { viewModel.uiState.value.hasPermission }
        runBlocking { assertTrue(viewModel.uiState.first().hasPermission) }
    }

    @Test
    fun `fallback detection is off by default and its period is configurable`() {
        eventually { viewModel.uiState.value.dns != null }
        assertFalse(viewModel.uiState.value.fallbackEnabled)
        assertEquals(DnsFallbackSettings.DEFAULT_PERIOD_SECONDS, viewModel.uiState.value.fallbackPeriodSeconds)

        viewModel.setFallbackEnabled(true)
        viewModel.setFallbackPeriod(60)
        eventually { viewModel.uiState.value.fallbackEnabled && viewModel.uiState.value.fallbackPeriodSeconds == 60 }

        viewModel.setFallbackEnabled(false)
        eventually { !viewModel.uiState.value.fallbackEnabled }
    }

    @Test
    fun `periodic check is off by default and its interval is configurable`() {
        eventually { viewModel.uiState.value.dns != null }
        assertFalse(viewModel.uiState.value.fallbackPeriodic)
        assertEquals(DnsFallbackSettings.DEFAULT_PERIODIC_MINUTES, viewModel.uiState.value.fallbackPeriodicMinutes)

        viewModel.setFallbackPeriodic(true)
        viewModel.setFallbackPeriodicMinutes(60)
        eventually { viewModel.uiState.value.fallbackPeriodic && viewModel.uiState.value.fallbackPeriodicMinutes == 60 }

        viewModel.setFallbackPeriodicMinutes(1)
        eventually { viewModel.uiState.value.fallbackPeriodicMinutes == DnsFallbackSettings.MIN_PERIODIC_MINUTES }
    }
}
