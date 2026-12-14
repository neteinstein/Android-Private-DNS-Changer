package org.neteinstein.privatednschanger.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject
import javax.inject.Singleton

/** What Android itself says about the connection and its Private DNS. Needs no network access. */
data class NetworkStatus(
    val connected: Boolean,
    val validated: Boolean,
    val privateDnsActive: Boolean,
    val privateDnsServer: String?,
    /** The active network is Wi-Fi. */
    val wifi: Boolean = false,
)

enum class DnsHealthStatus {
    /** Android checked the connection through the provider and it works. */
    WORKING,

    /** Connected, but Android could not get through: the provider is likely not answering. */
    NOT_WORKING,
    OFFLINE,
}

/** Only meaningful with a provider hostname set; null otherwise. */
fun healthOf(
    status: NetworkStatus?,
    dns: PrivateDnsState?,
): DnsHealthStatus? {
    if (status == null || dns?.mode != PrivateDnsMode.HOSTNAME) return null
    return when {
        !status.connected -> DnsHealthStatus.OFFLINE
        status.validated && status.privateDnsActive -> DnsHealthStatus.WORKING
        else -> DnsHealthStatus.NOT_WORKING
    }
}

enum class VerifyResult {
    WORKING,
    FAILED,

    /** Offline, so there was nothing to test with. */
    UNKNOWN,
}

/**
 * Right after a hostname is applied, the verdict so far: null means keep waiting. Android
 * re-tests the network when Private DNS changes, and only marks it validated again once the new
 * provider answered over DNS-over-TLS.
 */
fun verifyVerdict(
    status: NetworkStatus,
    host: String,
): VerifyResult? =
    if (status.connected && status.validated && status.privateDnsActive && status.privateDnsServer.equals(host, ignoreCase = true)) {
        VerifyResult.WORKING
    } else {
        null
    }

/** Tests a newly applied provider by watching Android's own validation of the connection. */
interface DnsVerifier {
    suspend fun verify(host: String): VerifyResult
}

@Singleton
class NetworkStatusMonitor
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : DnsVerifier {
        private val connectivity get() = context.getSystemService(ConnectivityManager::class.java)

        fun current(): NetworkStatus {
            val network = connectivity.activeNetwork
            return statusOf(connectivity.getNetworkCapabilities(network), connectivity.getLinkProperties(network))
        }

        /** The default network's status, now and on every change. */
        fun observe(): Flow<NetworkStatus> =
            callbackFlow {
                var caps: NetworkCapabilities? = null
                var link: LinkProperties? = null
                val callback =
                    object : ConnectivityManager.NetworkCallback() {
                        override fun onCapabilitiesChanged(
                            network: Network,
                            networkCapabilities: NetworkCapabilities,
                        ) {
                            caps = networkCapabilities
                            trySend(statusOf(caps, link))
                        }

                        override fun onLinkPropertiesChanged(
                            network: Network,
                            linkProperties: LinkProperties,
                        ) {
                            link = linkProperties
                            trySend(statusOf(caps, link))
                        }

                        override fun onLost(network: Network) {
                            caps = null
                            link = null
                            trySend(statusOf(null, null))
                        }
                    }
                trySend(current())
                runCatching { connectivity.registerDefaultNetworkCallback(callback) }
                awaitClose { runCatching { connectivity.unregisterNetworkCallback(callback) } }
            }.conflate().distinctUntilChanged()

        override suspend fun verify(host: String): VerifyResult {
            // Give Android time to notice the change before trusting "validated".
            delay(MIN_WAIT_MS)
            var waited = MIN_WAIT_MS
            while (waited < TIMEOUT_MS) {
                val status = current()
                verifyVerdict(status, host)?.let { return it }
                delay(POLL_MS)
                waited += POLL_MS
            }
            return if (current().connected) VerifyResult.FAILED else VerifyResult.UNKNOWN
        }

        private fun statusOf(
            caps: NetworkCapabilities?,
            link: LinkProperties?,
        ) = NetworkStatus(
            connected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true,
            validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            privateDnsActive = link?.isPrivateDnsActive == true,
            privateDnsServer = link?.privateDnsServerName,
            wifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true,
        )

        companion object {
            private const val MIN_WAIT_MS = 4_000L
            private const val POLL_MS = 1_000L
            private const val TIMEOUT_MS = 20_000L
        }
    }
