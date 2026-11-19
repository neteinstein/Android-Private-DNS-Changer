package org.neteinstein.privatednschanger.pause

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.android.qualifiers.ApplicationContext
import org.neteinstein.privatednschanger.MainActivity
import org.neteinstein.privatednschanger.R
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.NotificationActionReceiver
import org.neteinstein.privatednschanger.data.PrivateDnsManager
import org.neteinstein.privatednschanger.data.PrivateDnsMode
import org.neteinstein.privatednschanger.data.PrivateDnsToggle
import org.neteinstein.privatednschanger.di.appEntryPoint
import org.neteinstein.privatednschanger.rules.NetworkRulesMonitor
import org.neteinstein.privatednschanger.rules.RuleAction
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Turns Private DNS off for a few minutes (captive portals, a site that won't load) and turns it
 * back on afterwards. An ongoing notification counts down and offers "Resume now".
 */
@Singleton
class PauseController
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val dnsManager: PrivateDnsManager,
        private val presets: DnsPresetsRepository,
        private val store: PauseStore,
        private val rules: NetworkRulesMonitor,
        private val toggle: PrivateDnsToggle,
    ) {
        private val notifications get() = context.getSystemService(NotificationManager::class.java)

        suspend fun pause(minutes: Int): Result<Unit> {
            val state = dnsManager.currentState()
            // Pausing again keeps the provider of the first pause; otherwise bring back what was on.
            val restore =
                store.current()?.restoreHost
                    ?: state.specifier.takeIf { state.mode == PrivateDnsMode.HOSTNAME }
                    ?: presets.toggleHost()
            val result = dnsManager.disable()
            if (result.isFailure) return result
            val pause = PauseState(System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(minutes.toLong()), restore)
            store.set(pause)
            val request =
                OneTimeWorkRequestBuilder<PauseResumeWorker>()
                    .setInitialDelay(minutes.toLong(), TimeUnit.MINUTES)
                    .build()
            WorkManager.getInstance(context).enqueueUniqueWork(PauseStore.WORK_NAME, ExistingWorkPolicy.REPLACE, request)
            showNotification(pause)
            toggle.refreshSurfaces()
            return result
        }

        /** Ends the pause now. A network rule for the current network wins over the saved provider. */
        suspend fun resume(): Result<Unit> {
            val pause = store.current() ?: return Result.success(Unit)
            store.cancel()
            val rule = rules.currentRule()
            val result =
                if (rule != RuleAction.NONE) {
                    rules.applyRule(rule)
                } else {
                    dnsManager.setHostname(pause.restoreHost)
                }
            toggle.refreshSurfaces()
            return result
        }

        /** The timer ran out. If the user already turned Private DNS back on, just forget the pause. */
        suspend fun onTimerFired() {
            if (store.current() == null) return
            if (dnsManager.currentState().mode != PrivateDnsMode.OFF) {
                store.cancel()
                toggle.refreshSurfaces()
            } else {
                resume()
            }
        }

        private suspend fun showNotification(pause: PauseState) {
            val nm = notifications ?: return
            if (!nm.areNotificationsEnabled()) return
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.pause_channel_name), NotificationManager.IMPORTANCE_LOW),
            )
            val open =
                PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            val name = presets.nameOf(pause.restoreHost)
            nm.notify(
                PauseStore.NOTIFICATION_ID,
                Notification
                    .Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_dns_off)
                    .setContentTitle(context.getString(R.string.pause_notification_title))
                    .setContentText(context.getString(R.string.pause_notification_text, name))
                    .setWhen(pause.untilMillis)
                    .setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setOngoing(true)
                    .setContentIntent(open)
                    .addAction(
                        Notification.Action
                            .Builder(
                                null,
                                context.getString(R.string.resume_now),
                                NotificationActionReceiver.pendingIntent(context, NotificationActionReceiver.ACTION_RESUME),
                            ).build(),
                    ).build(),
            )
        }

        companion object {
            private const val CHANNEL_ID = "pause"

            /** Durations offered in the app, the shortcuts and the notification, in minutes. */
            val OPTIONS = listOf(5, 15, 60)
            const val DEFAULT_MINUTES = 15
        }
    }

class PauseResumeWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        applicationContext.appEntryPoint().pauseController().onTimerFired()
        return Result.success()
    }
}
