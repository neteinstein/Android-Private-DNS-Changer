package org.neteinstein.privatednschanger.rules

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.PrivateDnsManager
import org.neteinstein.privatednschanger.data.PrivateDnsToggle
import org.neteinstein.privatednschanger.di.appEntryPoint
import org.neteinstein.privatednschanger.pause.PauseStore
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Applies [NetworkRules] when the default network changes: e.g. Private DNS off on Wi-Fi (where
 * a Pi-hole or router filters), your provider on mobile data. Rules only act when you move to a different network, so changing
 * Private DNS yourself is respected until the next move. When you leave a network whose rule
 * changed the mode, your provider comes back; otherwise the app leaves Private DNS alone.
 */
@Singleton
class NetworkRulesMonitor
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val dnsManager: PrivateDnsManager,
        private val presets: DnsPresetsRepository,
        private val settings: NetworkRulesSettings,
        private val pauseStore: PauseStore,
        private val toggle: PrivateDnsToggle,
    ) {
        private val connectivity get() = context.getSystemService(ConnectivityManager::class.java)

        /** Starts listening and applies the rules for the network you are on now. */
        suspend fun start() {
            register()
            settings.setLastKey(null)
            onNetworkChanged()
        }

        /** Registering the same PendingIntent again replaces the earlier registration. */
        private fun register() {
            val request = NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
            runCatching { connectivity.registerNetworkCallback(request, receiverIntent()) }
        }

        suspend fun stop() {
            runCatching { connectivity.unregisterNetworkCallback(receiverIntent()) }
            settings.setLastKey(null)
            settings.setOverrideActive(false)
        }

        /**
         * Re-registers after a reboot, an app update or a process restart, when the registration
         * may be gone. Only acts if you moved to another network in the meantime.
         */
        suspend fun restore() {
            if (!settings.rules().enabled) return
            register()
            onNetworkChanged()
        }

        suspend fun onNetworkChanged() {
            val rules = settings.rules()
            if (!rules.enabled) return
            val network = snapshot()
            // Ignore the gap between two networks, and repeated updates about the same one.
            if (network.kind == NetworkKind.NONE || network.key == settings.lastKey()) return
            settings.setLastKey(network.key)
            // A pause is in charge until it ends; resuming applies the rules.
            if (pauseStore.current() != null) return
            applyRule(ruleFor(rules, network))
        }

        /** The rule for the network you are on now. */
        suspend fun currentRule(): RuleAction = ruleFor(settings.rules(), snapshot())

        suspend fun applyRule(action: RuleAction): Result<Unit> {
            val result =
                when (action) {
                    RuleAction.OFF -> {
                        dnsManager.disable().also { if (it.isSuccess) settings.setOverrideActive(true) }
                    }

                    RuleAction.AUTOMATIC -> {
                        dnsManager.setAutomatic().also { if (it.isSuccess) settings.setOverrideActive(true) }
                    }

                    RuleAction.NONE -> {
                        if (settings.overrideActive()) {
                            dnsManager.setHostname(presets.toggleHost()).also { if (it.isSuccess) settings.setOverrideActive(false) }
                        } else {
                            Result.success(Unit)
                        }
                    }
                }
            toggle.refreshSurfaces()
            return result
        }

        fun snapshot(): NetworkSnapshot {
            val caps =
                connectivity.getNetworkCapabilities(connectivity.activeNetwork)
                    ?: return NetworkSnapshot(NetworkKind.NONE)
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return NetworkSnapshot(NetworkKind.NONE)
            // A VPN's capabilities include the transport underneath it.
            val kind =
                when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkKind.WIFI
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkKind.CELLULAR
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkKind.ETHERNET
                    else -> NetworkKind.OTHER
                }
            return NetworkSnapshot(kind = kind, vpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))
        }

        // Mutable because the system adds the network details to the intent it delivers.
        private fun receiverIntent(): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                Intent(ACTION_NETWORK_CHANGED).setComponent(ComponentName(context, NetworkRulesReceiver::class.java)),
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        companion object {
            const val ACTION_NETWORK_CHANGED = "org.neteinstein.privatednschanger.RULES_NETWORK_CHANGED"
            private const val REQUEST_CODE = 2
        }
    }

/** Receives network changes for the rules, and restarts them after a reboot or app update. */
class NetworkRulesReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val pending = goAsync()
        val monitor = context.appEntryPoint().networkRulesMonitor()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                when (intent.action) {
                    Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> monitor.restore()
                    else -> monitor.onNetworkChanged()
                }
            } finally {
                pending.finish()
            }
        }
    }
}
