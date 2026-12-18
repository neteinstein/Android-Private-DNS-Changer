package org.neteinstein.privatednschanger.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.neteinstein.privatednschanger.R
import org.neteinstein.privatednschanger.automation.ControlSettings
import org.neteinstein.privatednschanger.automation.errorMessage
import org.neteinstein.privatednschanger.data.DnsFallbackMonitor
import org.neteinstein.privatednschanger.data.DnsFallbackSettings
import org.neteinstein.privatednschanger.data.DnsHealthStatus
import org.neteinstein.privatednschanger.data.DnsPreset
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.DnsVerifier
import org.neteinstein.privatednschanger.data.NetworkStatusMonitor
import org.neteinstein.privatednschanger.data.PrivateDnsManager
import org.neteinstein.privatednschanger.data.PrivateDnsMode
import org.neteinstein.privatednschanger.data.PrivateDnsState
import org.neteinstein.privatednschanger.data.PrivateDnsToggle
import org.neteinstein.privatednschanger.data.VerifyResult
import org.neteinstein.privatednschanger.data.healthOf
import org.neteinstein.privatednschanger.pause.PauseController
import org.neteinstein.privatednschanger.pause.PauseState
import org.neteinstein.privatednschanger.pause.PauseStore
import org.neteinstein.privatednschanger.rules.NetworkRules
import org.neteinstein.privatednschanger.rules.NetworkRulesMonitor
import org.neteinstein.privatednschanger.rules.NetworkRulesSettings
import org.neteinstein.privatednschanger.rules.RuleAction
import org.neteinstein.privatednschanger.shizuku.ShizukuGrantException
import org.neteinstein.privatednschanger.shizuku.ShizukuGranter
import org.neteinstein.privatednschanger.shizuku.ShizukuStatus
import javax.inject.Inject

data class MainUiState(
    val hasPermission: Boolean = false,
    val grantCommand: String = "",
    val dns: PrivateDnsState? = null,
    val toggleHost: String = DnsPresetsRepository.DEFAULT_HOST,
    val presets: List<DnsPreset> = DnsPresetsRepository.BUILT_IN,
    val fallbackEnabled: Boolean = false,
    val fallbackPeriodSeconds: Int = DnsFallbackSettings.DEFAULT_PERIOD_SECONDS,
    val fallbackPeriodic: Boolean = false,
    val fallbackPeriodicMinutes: Int = DnsFallbackSettings.DEFAULT_PERIODIC_MINUTES,
    val favorites: Set<String> = emptySet(),
    val cycleFavorites: Boolean = false,
    val pause: PauseState? = null,
    val health: DnsHealthStatus? = null,
    /** The provider being tested right after it was applied. */
    val verifyingHost: String? = null,
    /** Connected to Wi-Fi. */
    val onWifi: Boolean = false,
    val rules: NetworkRules = NetworkRules(),
    val automationEnabled: Boolean = false,
    val automationToken: String? = null,
    val shizuku: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
) {
    /** DNS is failing on Wi-Fi: worth analysing the network itself with Signum Wi-Fi. */
    val suggestSignum: Boolean
        get() = health == DnsHealthStatus.NOT_WORKING && onWifi && verifyingHost == null

    val isOn: Boolean get() = dns?.mode == PrivateDnsMode.HOSTNAME

    /** The display name of [host], from the provider list. */
    fun nameOf(host: String?): String? = host?.let { h -> presets.firstOrNull { it.host == h }?.name ?: h }
}

/** Things that can change behind the app's back (ADB, Shizuku) and are re-read on resume. */
private data class SystemAccess(
    val writeSecureSettings: Boolean,
    val shizuku: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
)

@HiltViewModel
class MainViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val dnsManager: PrivateDnsManager,
        private val presetsRepository: DnsPresetsRepository,
        private val toggle: PrivateDnsToggle,
        private val fallbackSettings: DnsFallbackSettings,
        private val fallbackMonitor: DnsFallbackMonitor,
        private val pauseController: PauseController,
        private val pauseStore: PauseStore,
        private val rulesSettings: NetworkRulesSettings,
        private val rulesMonitor: NetworkRulesMonitor,
        private val controlSettings: ControlSettings,
        private val statusMonitor: NetworkStatusMonitor,
        private val verifier: DnsVerifier,
        private val shizuku: ShizukuGranter,
    ) : ViewModel() {
        private val access = MutableStateFlow(readAccess())
        private val verifying = MutableStateFlow<String?>(null)
        private var verifyJob: Job? = null

        private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
        val messages: SharedFlow<String> = _messages.asSharedFlow()

        private val base =
            combine(
                access,
                dnsManager.observeState(),
                presetsRepository.toggleHostFlow,
                presetsRepository.presets,
                fallbackSettings.configFlow,
            ) { access, dns, toggleHost, presets, fallback ->
                MainUiState(
                    hasPermission = access.writeSecureSettings,
                    grantCommand = dnsManager.grantCommand,
                    dns = dns,
                    toggleHost = toggleHost,
                    presets = presets,
                    fallbackEnabled = fallback.enabled,
                    fallbackPeriodSeconds = fallback.periodSeconds,
                    fallbackPeriodic = fallback.periodic,
                    fallbackPeriodicMinutes = fallback.periodicMinutes,
                    shizuku = access.shizuku,
                )
            }

        private val control =
            combine(controlSettings.automationEnabledFlow, controlSettings.automationTokenFlow) { enabled, token -> enabled to token }

        private val extras =
            combine(
                presetsRepository.favoritesFlow,
                presetsRepository.cycleFavoritesFlow,
                pauseStore.stateFlow,
                rulesSettings.rulesFlow,
                control,
            ) { favorites, cycle, pause, rules, (automation, token) ->
                { state: MainUiState ->
                    state.copy(
                        favorites = favorites.map { it.host }.toSet(),
                        cycleFavorites = cycle,
                        pause = pause,
                        rules = rules,
                        automationEnabled = automation,
                        automationToken = token,
                    )
                }
            }

        val uiState: StateFlow<MainUiState> =
            combine(base, extras, statusMonitor.observe(), verifying) { state, addExtras, status, verifyingHost ->
                addExtras(state).copy(health = healthOf(status, state.dns), onWifi = status?.wifi == true, verifyingHost = verifyingHost)
            }.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                MainUiState(grantCommand = dnsManager.grantCommand),
            )

        init {
            // Keep the widget and tile in sync with changes made anywhere while the app is open,
            // including from the system Settings screen.
            dnsManager
                .observeState()
                .distinctUntilChanged()
                .drop(1)
                .onEach { toggle.refreshSurfaces() }
                .launchIn(viewModelScope)
        }

        private fun readAccess() =
            SystemAccess(
                writeSecureSettings = dnsManager.hasPermission(),
                shizuku = shizuku.status(),
            )

        /** Call on resume: the permission may have been granted via ADB while the app was open. */
        fun refreshPermission() {
            val now = readAccess()
            val before = access.value
            if (now != before) {
                access.value = now
                if (now.writeSecureSettings != before.writeSecureSettings) viewModelScope.launch { toggle.refreshSurfaces() }
            }
        }

        /** Makes [host] the widget/tile hostname, switches Private DNS to it and checks it works. */
        fun useHostname(
            host: String,
            name: String? = null,
        ) = viewModelScope.launch {
            val trimmed = host.trim()
            val previous = dnsManager.currentState()
            val previousToggleHost = presetsRepository.toggleHost()
            presetsRepository.setToggleHost(trimmed)
            presetsRepository.addCustom(trimmed, name)
            val result = toggle.apply(trimmed)
            result.report(context.getString(R.string.msg_set_to, presetsRepository.nameOf(trimmed)))
            val changed = previous.mode != PrivateDnsMode.HOSTNAME || previous.specifier != trimmed
            if (result.isSuccess && changed) verify(trimmed, previous, previousToggleHost)
        }

        fun useNextDns(id: String) = useHostname(DnsPresetsRepository.nextDnsHost(id), context.getString(R.string.nextdns_name, id.trim()))

        /**
         * Watches Android test the new provider. If the connection stops working, a typo or a dead
         * provider must not leave you offline: go back to what was set before.
         */
        private fun verify(
            host: String,
            previous: PrivateDnsState,
            previousToggleHost: String,
        ) {
            verifyJob?.cancel()
            verifyJob =
                viewModelScope.launch {
                    verifying.value = host
                    try {
                        val result = verifier.verify(host)
                        val still = dnsManager.currentState()
                        // The user moved on in the meantime: their choice wins.
                        if (still.mode != PrivateDnsMode.HOSTNAME || still.specifier != host) return@launch
                        val name = presetsRepository.nameOf(host)
                        when (result) {
                            VerifyResult.WORKING -> {
                                _messages.tryEmit(context.getString(R.string.msg_verified, name))
                            }

                            VerifyResult.UNKNOWN -> {
                                _messages.tryEmit(context.getString(R.string.msg_verify_offline, name))
                            }

                            VerifyResult.FAILED -> {
                                restore(previous)
                                if (previous.mode == PrivateDnsMode.HOSTNAME) presetsRepository.setToggleHost(previousToggleHost)
                                _messages.tryEmit(context.getString(R.string.msg_verify_failed, name, describe(previous)))
                            }
                        }
                    } finally {
                        if (verifying.value == host) verifying.value = null
                    }
                }
        }

        private suspend fun restore(previous: PrivateDnsState) {
            when (previous.mode) {
                PrivateDnsMode.OFF -> dnsManager.disable()
                PrivateDnsMode.AUTOMATIC -> dnsManager.setAutomatic()
                PrivateDnsMode.HOSTNAME -> previous.specifier?.let { dnsManager.setHostname(it) } ?: dnsManager.setAutomatic()
            }
            toggle.refreshSurfaces()
        }

        private suspend fun describe(state: PrivateDnsState): String =
            when (state.mode) {
                PrivateDnsMode.OFF -> {
                    context.getString(R.string.mode_off)
                }

                PrivateDnsMode.AUTOMATIC -> {
                    context.getString(R.string.mode_automatic)
                }

                PrivateDnsMode.HOSTNAME -> {
                    state.specifier?.let { presetsRepository.nameOf(it) }
                        ?: context.getString(R.string.mode_automatic)
                }
            }

        fun toggle() =
            viewModelScope.launch {
                val target = toggle.nextTarget()
                toggle.apply(target).report(
                    if (target == null) {
                        context.getString(R.string.msg_turned_off)
                    } else {
                        context.getString(R.string.msg_set_to, presetsRepository.nameOf(target))
                    },
                )
            }

        fun setFavorite(
            host: String,
            favorite: Boolean,
        ) = viewModelScope.launch { presetsRepository.setFavorite(host, favorite) }

        fun setCycleFavorites(enabled: Boolean) =
            viewModelScope.launch {
                presetsRepository.setCycleFavorites(enabled)
                toggle.refreshSurfaces()
            }

        fun renameCustom(
            host: String,
            name: String,
        ) = viewModelScope.launch { presetsRepository.renameCustom(host, name) }

        fun pause(minutes: Int) =
            viewModelScope.launch {
                pauseController.pause(minutes).report(context.resources.getQuantityString(R.plurals.msg_paused, minutes, minutes))
            }

        fun resume() = viewModelScope.launch { pauseController.resume().report(context.getString(R.string.msg_resumed)) }

        fun setFallbackEnabled(enabled: Boolean) =
            viewModelScope.launch {
                fallbackSettings.setEnabled(enabled)
                if (enabled) fallbackMonitor.start() else fallbackMonitor.stop()
            }

        fun setFallbackPeriod(seconds: Int) = viewModelScope.launch { fallbackSettings.setPeriod(seconds) }

        fun setFallbackPeriodic(periodic: Boolean) =
            viewModelScope.launch {
                fallbackSettings.setPeriodic(periodic)
                fallbackMonitor.refreshSchedule()
            }

        fun setFallbackPeriodicMinutes(minutes: Int) =
            viewModelScope.launch {
                fallbackSettings.setPeriodicMinutes(minutes)
                fallbackMonitor.refreshSchedule()
            }

        fun setRulesEnabled(enabled: Boolean) =
            viewModelScope.launch {
                rulesSettings.setEnabled(enabled)
                if (enabled) rulesMonitor.start() else rulesMonitor.stop()
            }

        fun setRule(
            target: RuleTarget,
            action: RuleAction,
        ) = viewModelScope.launch {
            when (target) {
                RuleTarget.WIFI -> rulesSettings.setWifi(action)
                RuleTarget.CELLULAR -> rulesSettings.setCellular(action)
                RuleTarget.VPN -> rulesSettings.setVpn(action)
            }
            // Apply a changed rule to the network you're on right away.
            if (rulesSettings.rules().enabled) rulesMonitor.start()
        }

        fun setAutomationEnabled(enabled: Boolean) = viewModelScope.launch { controlSettings.setAutomationEnabled(enabled) }

        fun regenerateAutomationToken() = viewModelScope.launch { controlSettings.regenerateAutomationToken() }

        fun grantWithShizuku() =
            viewModelScope.launch {
                val result = shizuku.grant()
                refreshPermission()
                val message =
                    result.fold(
                        { context.getString(R.string.msg_shizuku_granted) },
                        {
                            when (it) {
                                is ShizukuGrantException.NotRunning -> context.getString(R.string.msg_shizuku_not_running)
                                is ShizukuGrantException.Denied -> context.getString(R.string.msg_shizuku_denied)
                                else -> context.getString(R.string.msg_shizuku_failed)
                            }
                        },
                    )
                _messages.tryEmit(message)
            }

        fun setAutomatic() =
            viewModelScope.launch {
                dnsManager
                    .setAutomatic()
                    .onSuccess { pauseStore.cancel() }
                    .report(context.getString(R.string.msg_set_automatic))
            }

        fun disable() = viewModelScope.launch { toggle.apply(null).report(context.getString(R.string.msg_turned_off)) }

        fun removeCustom(host: String) =
            viewModelScope.launch {
                presetsRepository.removeCustom(host)
                if (presetsRepository.toggleHost() == host) {
                    val fallback = DnsPresetsRepository.DEFAULT_HOST
                    presetsRepository.setToggleHost(fallback)
                    // If the system is actually using the host that was just deleted, move it to the
                    // fallback too; otherwise the list shows one provider while another is in effect.
                    val current = dnsManager.currentState()
                    if (current.mode == PrivateDnsMode.HOSTNAME && current.specifier == host) {
                        toggle.apply(fallback).report(context.getString(R.string.msg_set_to, presetsRepository.nameOf(fallback)))
                    }
                }
            }

        private fun Result<Unit>.report(success: String) {
            refreshPermission()
            _messages.tryEmit(fold({ success }, { errorMessage(context, it) }))
        }
    }

/** Which rule a choice in the "Network rules" section changes. */
enum class RuleTarget {
    WIFI,
    CELLULAR,
    VPN,
}
