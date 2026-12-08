package org.neteinstein.privatednschanger.ui

import android.Manifest
import android.app.Application
import android.provider.Settings
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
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
import org.neteinstein.privatednschanger.automation.ControlSettings
import org.neteinstein.privatednschanger.data.DnsFallbackMonitor
import org.neteinstein.privatednschanger.data.DnsFallbackSettings
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.DnsVerifier
import org.neteinstein.privatednschanger.data.NetworkStatusMonitor
import org.neteinstein.privatednschanger.data.PrivateDnsManager
import org.neteinstein.privatednschanger.data.PrivateDnsMode
import org.neteinstein.privatednschanger.data.PrivateDnsToggle
import org.neteinstein.privatednschanger.data.VerifyResult
import org.neteinstein.privatednschanger.pause.PauseController
import org.neteinstein.privatednschanger.pause.PauseStore
import org.neteinstein.privatednschanger.rules.NetworkRulesMonitor
import org.neteinstein.privatednschanger.rules.NetworkRulesSettings
import org.neteinstein.privatednschanger.rules.RuleAction
import org.neteinstein.privatednschanger.shizuku.ShizukuGranter
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class MainViewModelTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = PrivateDnsManager(app)
    private val presets = DnsPresetsRepository(app)
    private val collectors = CoroutineScope(Job() + Dispatchers.Main.immediate)
    private val messages = mutableListOf<String>()
    private val pauseStore = PauseStore(app)
    private val rulesSettings = NetworkRulesSettings(app)

    /** What the next provider test reports; by default it never finishes, like a slow network. */
    private var verifyResult: VerifyResult? = null
    private val verifier =
        object : DnsVerifier {
            override suspend fun verify(host: String): VerifyResult = verifyResult ?: awaitCancellation()
        }
    private val viewModelStore = ViewModelStore()
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        Settings.Global.putString(app.contentResolver, PrivateDnsManager.KEY_MODE, "off")
        pumping {
            presets.setToggleHost(DnsPresetsRepository.DEFAULT_HOST)
            pauseStore.clear()
            rulesSettings.setEnabled(false)
        }
        val settings = DnsFallbackSettings(app)
        val toggle = PrivateDnsToggle(app, manager, presets, pauseStore)
        val rulesMonitor = NetworkRulesMonitor(app, manager, presets, rulesSettings, pauseStore, toggle)
        // Owned by a store, as an activity would own it, so tearDown can clear it.
        val factory =
            viewModelFactory {
                initializer {
                    MainViewModel(
                        context = app,
                        dnsManager = manager,
                        presetsRepository = presets,
                        toggle = toggle,
                        fallbackSettings = settings,
                        fallbackMonitor = DnsFallbackMonitor(app, manager, settings),
                        pauseController = PauseController(app, manager, presets, pauseStore, rulesMonitor, toggle),
                        pauseStore = pauseStore,
                        rulesSettings = rulesSettings,
                        rulesMonitor = rulesMonitor,
                        controlSettings = ControlSettings(app),
                        statusMonitor = NetworkStatusMonitor(app),
                        verifier = verifier,
                        shizuku = ShizukuGranter(manager),
                    )
                }
            }
        viewModel = ViewModelProvider(viewModelStore, factory)[MainViewModel::class.java]
        // uiState is shared WhileSubscribed, so keep a subscriber, as the screen would.
        collectors.launch { viewModel.uiState.collect {} }
        collectors.launch { viewModel.messages.collect { messages += it } }
    }

    @After
    fun tearDown() {
        collectors.cancel()
        // DataStore runs each edit's transform in the caller's context. An edit the view model queued
        // on the main dispatcher must finish before Robolectric resets the main looper, or DataStore
        // keeps waiting for it and every later test hangs.
        // Clearing the view model first cancels its coroutines, such as a network rules start() a test
        // never waited for, so none of them can start an edit after the drain below. A cancelled edit
        // fails at once instead of waiting for the main looper.
        viewModelStore.clear()
        // A last write behind any edit already queued drains the queue.
        pumping { presets.setToggleHost(DnsPresetsRepository.DEFAULT_HOST) }
    }

    /** Runs [block] off the main thread while pumping the main looper, so main-dispatched work can finish. */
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
        eventually { messages.lastOrNull() == "Private DNS set to Cloudflare" }
    }

    @Test
    fun `removing the selected custom host while Private DNS is off leaves it off`() {
        viewModel.useHostname("abc.dns.nextdns.io")
        eventually { manager.currentState().specifier == "abc.dns.nextdns.io" }
        viewModel.disable()
        eventually { manager.currentState().mode == PrivateDnsMode.OFF }

        viewModel.removeCustom("abc.dns.nextdns.io")

        eventually { viewModel.uiState.value.toggleHost == DnsPresetsRepository.DEFAULT_HOST }
        assertEquals(PrivateDnsMode.OFF, manager.currentState().mode)
    }

    @Test
    fun `toggle, disable and automatic change the mode`() {
        viewModel.toggle()
        eventually { manager.currentState().mode == PrivateDnsMode.HOSTNAME }
        eventually { messages.lastOrNull() == "Private DNS set to Cloudflare" }

        viewModel.toggle()
        eventually { manager.currentState().mode == PrivateDnsMode.OFF }

        viewModel.setAutomatic()
        eventually { manager.currentState().mode == PrivateDnsMode.AUTOMATIC }

        viewModel.disable()
        eventually { manager.currentState().mode == PrivateDnsMode.OFF }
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

    @Test
    fun `a provider that fails its test is switched back to the previous one`() {
        viewModel.useHostname("dns.quad9.net")
        eventually { manager.currentState().specifier == "dns.quad9.net" }
        verifyResult = VerifyResult.FAILED

        viewModel.useHostname("typo.example.org")

        eventually { manager.currentState().specifier == "dns.quad9.net" }
        assertEquals(PrivateDnsMode.HOSTNAME, manager.currentState().mode)
        eventually { messages.lastOrNull() == "typo.example.org didn't answer, so Private DNS went back to Quad9" }
        eventually { viewModel.uiState.value.toggleHost == "dns.quad9.net" && viewModel.uiState.value.verifyingHost == null }
    }

    @Test
    fun `a provider that passes its test is kept`() {
        verifyResult = VerifyResult.WORKING
        viewModel.useHostname("dns.google")

        eventually { messages.lastOrNull() == "Google works" }
        assertEquals("dns.google", manager.currentState().specifier)
    }

    @Test
    fun `nextdns ids become their hostname with a readable name`() {
        viewModel.useNextDns("abc123")

        eventually { manager.currentState().specifier == "abc123.dns.nextdns.io" }
        eventually {
            viewModel.uiState.value.presets
                .any { it.host == "abc123.dns.nextdns.io" && it.name == "NextDNS (abc123)" }
        }
    }

    @Test
    fun `favourites, cycling and renaming show up in the state`() {
        viewModel.setFavorite("dns.google", true)
        viewModel.setCycleFavorites(true)
        viewModel.useHostname("my.dns.example")
        eventually {
            viewModel.uiState.value.presets
                .any { it.host == "my.dns.example" }
        }
        viewModel.renameCustom("my.dns.example", "Home")

        eventually {
            val state = viewModel.uiState.value
            state.favorites == setOf("dns.google") && state.cycleFavorites && state.nameOf("my.dns.example") == "Home"
        }
    }

    @Test
    fun `pause turns Private DNS off and resume brings the provider back`() {
        viewModel.useHostname("dns.google")
        eventually { manager.currentState().specifier == "dns.google" }

        viewModel.pause(15)
        eventually { manager.currentState().mode == PrivateDnsMode.OFF && viewModel.uiState.value.pause != null }
        assertEquals(
            "dns.google",
            viewModel.uiState.value.pause!!
                .restoreHost,
        )
        eventually { messages.lastOrNull() == "Private DNS off for 15 minutes" }

        viewModel.resume()
        eventually { manager.currentState().mode == PrivateDnsMode.HOSTNAME && viewModel.uiState.value.pause == null }
        assertEquals("dns.google", manager.currentState().specifier)
    }

    @Test
    fun `rules and automation settings are reflected in the state`() {
        viewModel.setRulesEnabled(true)
        viewModel.setRule(RuleTarget.WIFI, RuleAction.OFF)
        viewModel.setAutomationEnabled(true)

        eventually {
            val state = viewModel.uiState.value
            state.rules.enabled && state.rules.wifi == RuleAction.OFF && state.automationEnabled && state.automationToken != null
        }
        val token = viewModel.uiState.value.automationToken
        viewModel.regenerateAutomationToken()
        eventually { viewModel.uiState.value.automationToken != token }

        viewModel.setRulesEnabled(false)
        eventually { !viewModel.uiState.value.rules.enabled }
    }

    @Test
    fun `granting with Shizuku reports that it is not running`() {
        viewModel.grantWithShizuku()
        eventually { messages.lastOrNull() == "Shizuku isn't running" }
    }
}
