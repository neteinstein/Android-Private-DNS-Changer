package org.neteinstein.privatednschanger.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import org.neteinstein.privatednschanger.MainActivity
import org.neteinstein.privatednschanger.R
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Notices that the network is up but the configured private DNS provider is not working, switches
 * Private DNS to Automatic so the connection recovers, checks that it really did, and tells the
 * user with a notification. If Automatic does not help, the problem was not DNS and the provider
 * is put back. Only active when the user has turned the feature on.
 *
 * Android delivers network changes to [DnsFallbackReceiver] through a PendingIntent registration,
 * so no service has to stay alive. A failure must persist for the user's validation period
 * (checked again by [DnsCheckWorker]) before anything is reverted.
 */
@Singleton
class DnsFallbackMonitor
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val dnsManager: PrivateDnsManager,
        private val settings: DnsFallbackSettings,
    ) {
        private val connectivity get() = context.getSystemService(ConnectivityManager::class.java)
        private val notifications get() = context.getSystemService(NotificationManager::class.java)

        /** Starts receiving network changes. Registering the same PendingIntent again replaces it. */
        suspend fun start() {
            val request = NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
            runCatching { connectivity.registerNetworkCallback(request, receiverIntent(ACTION_NETWORK_CHANGED)) }
            refreshSchedule()
        }

        fun stop() {
            runCatching { connectivity.unregisterNetworkCallback(receiverIntent(ACTION_NETWORK_CHANGED)) }
            val work = WorkManager.getInstance(context)
            work.cancelUniqueWork(WORK_NAME)
            work.cancelUniqueWork(VERIFY_WORK_NAME)
            work.cancelUniqueWork(PERIODIC_WORK_NAME)
            notifications.cancel(NOTIFICATION_ID)
        }

        /** Applies the "also check periodically" settings. Call after they change. */
        suspend fun refreshSchedule() {
            val work = WorkManager.getInstance(context)
            if (settings.isEnabled() && settings.isPeriodic()) {
                val request =
                    PeriodicWorkRequestBuilder<DnsPeriodicWorker>(settings.periodicMinutes().toLong(), TimeUnit.MINUTES)
                        // Nothing to test while offline.
                        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                        .build()
                work.enqueueUniquePeriodicWork(PERIODIC_WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
            } else {
                work.cancelUniqueWork(PERIODIC_WORK_NAME)
            }
        }

        /**
         * Safety net for a provider that dies while nothing is using DNS, when Android would not
         * re-test the network on its own. Asks Android to re-validate; if that fails, the usual
         * network-change path takes over. Needs no extra permission.
         */
        suspend fun periodicCheck() {
            if (!settings.isEnabled()) return
            if (dnsManager.currentState().mode != PrivateDnsMode.HOSTNAME) return
            if (isFailingNow()) {
                onNetworkChanged()
            } else {
                val network = connectivity.activeNetwork ?: return
                runCatching { connectivity.reportNetworkConnectivity(network, false) }
            }
        }

        /** Re-registers after a reboot or app update, when the system drops the registration. */
        suspend fun restore() {
            if (!settings.isEnabled()) return
            start()
            onNetworkChanged()
        }

        /** The first sign of trouble: wait out the validation period before deciding. */
        suspend fun onNetworkChanged() {
            if (!settings.isEnabled()) return
            if (isFailingNow()) {
                val request =
                    OneTimeWorkRequestBuilder<DnsCheckWorker>()
                        .setInitialDelay(settings.period().toLong(), TimeUnit.SECONDS)
                        .build()
                // KEEP: a burst of capability updates must not keep postponing the check.
                WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
            } else {
                // Healthy again within the period: nothing to do.
                WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
            }
        }

        /** The validation period has passed: if it is still broken, revert to Automatic and say so. */
        suspend fun confirmAndRevert() {
            if (!settings.isEnabled() || !isFailingNow()) return
            val host = dnsManager.currentState().specifier
            // Fails without WRITE_SECURE_SETTINGS; then nothing was reverted, so say nothing.
            if (dnsManager.setAutomatic().isFailure) return
            refreshSurfaces()
            // Give Android a moment to re-validate the network on Automatic, then check it worked.
            val verify =
                OneTimeWorkRequestBuilder<DnsVerifyWorker>()
                    .setInitialDelay(VERIFY_DELAY_SECONDS, TimeUnit.SECONDS)
                    .setInputData(workDataOf(KEY_HOST to host))
                    .build()
            WorkManager.getInstance(context).enqueueUniqueWork(VERIFY_WORK_NAME, ExistingWorkPolicy.REPLACE, verify)
        }

        /** Runs a few seconds after the revert and keeps it only if it really fixed the connection. */
        suspend fun confirmRevert(host: String?) {
            val verdict = verifyRevert(dnsManager.currentState().mode, isValidatedNow())
            if (verdict == RevertVerdict.KEEP_AUTOMATIC) {
                showReverted(host)
            } else if (verdict == RevertVerdict.RESTORE_HOSTNAME) {
                // Not a DNS problem (e.g. the link itself is down): don't leave strict mode for nothing.
                host?.let { dnsManager.setHostname(it) }
                refreshSurfaces()
            }
        }

        private suspend fun refreshSurfaces() = PrivateDnsToggle(context, dnsManager, DnsPresetsRepository(context)).refreshSurfaces()

        private fun isValidatedNow(): Boolean =
            connectivity.getNetworkCapabilities(connectivity.activeNetwork)?.let {
                it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            } == true

        fun isFailingNow(): Boolean {
            val caps = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
            return isPrivateDnsFailing(
                mode = dnsManager.currentState().mode,
                hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true,
                validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
                captivePortal = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true,
            )
        }

        private fun showReverted(host: String?) {
            val nm = notifications
            if (!nm.areNotificationsEnabled()) return
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.fallback_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ),
            )
            val open =
                PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            val text = context.getString(R.string.fallback_text, host ?: context.getString(R.string.fallback_unknown_host))
            nm.notify(
                NOTIFICATION_ID,
                Notification
                    .Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_dns)
                    .setContentTitle(context.getString(R.string.fallback_title))
                    .setContentText(text)
                    .setStyle(Notification.BigTextStyle().bigText(text))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .apply {
                        if (host != null) {
                            addAction(
                                Notification.Action
                                    .Builder(
                                        null,
                                        context.getString(R.string.fallback_action_restore),
                                        NotificationActionReceiver.pendingIntent(context, NotificationActionReceiver.ACTION_RESTORE, host),
                                    ).build(),
                            )
                        }
                    }.addAction(
                        Notification.Action
                            .Builder(
                                null,
                                context.getString(R.string.fallback_action_keep),
                                NotificationActionReceiver.pendingIntent(context, NotificationActionReceiver.ACTION_KEEP),
                            ).build(),
                    ).build(),
            )
        }

        private fun receiver() = ComponentName(context, DnsFallbackReceiver::class.java)

        // Mutable because the system adds the network details to the intent it delivers.
        private fun receiverIntent(action: String): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                REQUEST_NETWORK,
                Intent(action).setComponent(receiver()),
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        companion object {
            const val ACTION_NETWORK_CHANGED = "org.neteinstein.privatednschanger.NETWORK_CHANGED"
            private const val WORK_NAME = "dns_fallback_check"
            private const val VERIFY_WORK_NAME = "dns_fallback_verify"
            private const val PERIODIC_WORK_NAME = "dns_fallback_periodic"
            private const val VERIFY_DELAY_SECONDS = 10L
            const val KEY_HOST = "host"
            private const val CHANNEL_ID = "dns_fallback"
            const val NOTIFICATION_ID = 1
            private const val REQUEST_NETWORK = 1

            /** For the receiver and worker, which Android creates outside Hilt. */
            fun create(context: Context): DnsFallbackMonitor {
                val app = context.applicationContext
                return DnsFallbackMonitor(app, PrivateDnsManager(app), DnsFallbackSettings(app))
            }
        }
    }

class DnsCheckWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        DnsFallbackMonitor.create(applicationContext).confirmAndRevert()
        return Result.success()
    }
}

class DnsVerifyWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        DnsFallbackMonitor.create(applicationContext).confirmRevert(inputData.getString(DnsFallbackMonitor.KEY_HOST))
        return Result.success()
    }
}

class DnsPeriodicWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        DnsFallbackMonitor.create(applicationContext).periodicCheck()
        return Result.success()
    }
}
