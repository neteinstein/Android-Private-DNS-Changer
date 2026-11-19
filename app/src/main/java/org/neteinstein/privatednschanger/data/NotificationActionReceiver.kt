package org.neteinstein.privatednschanger.data

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.neteinstein.privatednschanger.automation.errorMessage
import org.neteinstein.privatednschanger.di.appEntryPoint

/** The buttons on the app's notifications: restore the provider, keep Automatic, resume a pause. */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val pending = goAsync()
        val deps = context.appEntryPoint()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                val result =
                    when (intent.action) {
                        ACTION_RESTORE -> {
                            dismiss(context, DnsFallbackMonitor.NOTIFICATION_ID)
                            intent.getStringExtra(EXTRA_HOST)?.let { deps.toggle().apply(it) } ?: Result.success(Unit)
                        }

                        ACTION_KEEP -> {
                            dismiss(context, DnsFallbackMonitor.NOTIFICATION_ID)
                            Result.success(Unit)
                        }

                        ACTION_RESUME -> {
                            deps.pauseController().resume()
                        }

                        else -> {
                            Result.success(Unit)
                        }
                    }
                result.exceptionOrNull()?.let { error ->
                    withContext(Dispatchers.Main) { Toast.makeText(context, errorMessage(context, error), Toast.LENGTH_LONG).show() }
                }
            } finally {
                pending.finish()
            }
        }
    }

    private fun dismiss(
        context: Context,
        id: Int,
    ) {
        context.getSystemService(NotificationManager::class.java)?.cancel(id)
    }

    companion object {
        const val ACTION_RESTORE = "org.neteinstein.privatednschanger.notification.RESTORE"
        const val ACTION_KEEP = "org.neteinstein.privatednschanger.notification.KEEP"
        const val ACTION_RESUME = "org.neteinstein.privatednschanger.notification.RESUME"
        const val EXTRA_HOST = "host"

        fun pendingIntent(
            context: Context,
            action: String,
            host: String? = null,
        ): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                action.hashCode(),
                Intent(context, NotificationActionReceiver::class.java).setAction(action).putExtra(EXTRA_HOST, host),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
    }
}
