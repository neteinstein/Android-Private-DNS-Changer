package org.neteinstein.privatednschanger.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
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
import org.neteinstein.privatednschanger.data.DnsFallbackMonitor
import org.neteinstein.privatednschanger.data.DnsFallbackSettings
import org.neteinstein.privatednschanger.data.DnsPreset
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.PrivateDnsManager
import org.neteinstein.privatednschanger.data.PrivateDnsMode
import org.neteinstein.privatednschanger.data.PrivateDnsState
import org.neteinstein.privatednschanger.data.PrivateDnsToggle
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
) {
    val isOn: Boolean get() = dns?.mode == PrivateDnsMode.HOSTNAME
}

@HiltViewModel
class MainViewModel
    @Inject
    constructor(
        private val dnsManager: PrivateDnsManager,
        private val presetsRepository: DnsPresetsRepository,
        private val toggle: PrivateDnsToggle,
        private val fallbackSettings: DnsFallbackSettings,
        private val fallbackMonitor: DnsFallbackMonitor,
    ) : ViewModel() {
        private val hasPermission = MutableStateFlow(dnsManager.hasPermission())

        private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
        val messages: SharedFlow<String> = _messages.asSharedFlow()

        val uiState: StateFlow<MainUiState> =
            combine(
                hasPermission,
                dnsManager.observeState(),
                presetsRepository.toggleHostFlow,
                presetsRepository.presets,
                fallbackSettings.configFlow,
            ) { granted, dns, toggleHost, presets, fallback ->
                MainUiState(
                    hasPermission = granted,
                    grantCommand = dnsManager.grantCommand,
                    dns = dns,
                    toggleHost = toggleHost,
                    presets = presets,
                    fallbackEnabled = fallback.enabled,
                    fallbackPeriodSeconds = fallback.periodSeconds,
                    fallbackPeriodic = fallback.periodic,
                    fallbackPeriodicMinutes = fallback.periodicMinutes,
                )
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

        /** Call on resume: the permission may have been granted via ADB while the app was open. */
        fun refreshPermission() {
            val granted = dnsManager.hasPermission()
            if (granted != hasPermission.value) {
                hasPermission.value = granted
                viewModelScope.launch { toggle.refreshSurfaces() }
            }
        }

        /** Makes [host] the widget/tile hostname and switches Private DNS to it. */
        fun useHostname(host: String) =
            viewModelScope.launch {
                val trimmed = host.trim()
                presetsRepository.setToggleHost(trimmed)
                presetsRepository.addCustom(trimmed)
                dnsManager.setHostname(trimmed).report("Private DNS set to $trimmed")
            }

        fun toggle() =
            viewModelScope.launch {
                val wasOn = toggle.isOn()
                toggle.toggle().report(if (wasOn) "Private DNS turned off" else "Private DNS turned on")
            }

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

        fun setAutomatic() = dnsManager.setAutomatic().report("Private DNS set to Automatic")

        fun disable() = dnsManager.disable().report("Private DNS turned off")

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
                        dnsManager.setHostname(fallback).report("Private DNS set to $fallback")
                    }
                }
            }

        private fun Result<Unit>.report(success: String) {
            refreshPermission()
            _messages.tryEmit(fold({ success }, { it.message ?: "Failed to change Private DNS" }))
        }
    }
