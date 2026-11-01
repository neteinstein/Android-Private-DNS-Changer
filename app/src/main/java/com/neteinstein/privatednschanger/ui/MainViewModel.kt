package com.neteinstein.privatednschanger.ui

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neteinstein.privatednschanger.data.DnsPreset
import com.neteinstein.privatednschanger.data.DnsPresetsRepository
import com.neteinstein.privatednschanger.data.PrivateDnsManager
import com.neteinstein.privatednschanger.data.PrivateDnsState
import com.neteinstein.privatednschanger.tile.PrivateDnsTileService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MainUiState(
    val hasPermission: Boolean = false,
    val grantCommand: String = "",
    val dns: PrivateDnsState? = null,
    val presets: List<DnsPreset> = DnsPresetsRepository.BUILT_IN,
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val app: Application,
    private val dnsManager: PrivateDnsManager,
    private val presetsRepository: DnsPresetsRepository,
) : ViewModel() {

    private val hasPermission = MutableStateFlow(dnsManager.hasPermission())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<MainUiState> = combine(
        hasPermission,
        dnsManager.observeState(),
        presetsRepository.presets,
    ) { granted, dns, presets ->
        MainUiState(
            hasPermission = granted,
            grantCommand = dnsManager.grantCommand,
            dns = dns,
            presets = presets,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        MainUiState(grantCommand = dnsManager.grantCommand),
    )

    /** Call on resume: the permission may have been granted via ADB while the app was open. */
    fun refreshPermission() {
        hasPermission.value = dnsManager.hasPermission()
    }

    fun useHostname(host: String) = viewModelScope.launch {
        val trimmed = host.trim()
        dnsManager.setHostname(trimmed)
            .onSuccess {
                presetsRepository.setLastHost(trimmed)
                presetsRepository.addCustom(trimmed)
            }
            .report("Private DNS set to $trimmed")
    }

    fun setAutomatic() = dnsManager.setAutomatic().report("Private DNS set to Automatic")

    fun disable() = dnsManager.disable().report("Private DNS turned off")

    fun removeCustom(host: String) = viewModelScope.launch {
        presetsRepository.removeCustom(host)
    }

    fun isValidHostname(host: String) = PrivateDnsManager.isValidHostname(host.trim())

    private fun Result<Unit>.report(success: String) {
        refreshPermission()
        onSuccess { PrivateDnsTileService.requestUpdate(app) }
        _messages.tryEmit(fold({ success }, { it.message ?: "Failed to change Private DNS" }))
    }
}
