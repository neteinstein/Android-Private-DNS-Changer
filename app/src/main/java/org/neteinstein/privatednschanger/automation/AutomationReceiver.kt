package org.neteinstein.privatednschanger.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.neteinstein.privatednschanger.di.appEntryPoint

/**
 * Lets automation apps change Private DNS with an explicit broadcast to this receiver, e.g. from
 * Tasker's "Send Intent": action `org.neteinstein.privatednschanger.action.TURN_OFF`, package
 * `org.neteinstein.privatednschanger`, class `…automation.AutomationReceiver`, extra `token:<token>`.
 * Ignored unless automation is switched on in the app and the token matches.
 */
class AutomationReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val command = DnsCommand.parse(intent) ?: return
        val token = intent.getStringExtra(DnsCommand.EXTRA_TOKEN)
        val pending = goAsync()
        val deps = context.appEntryPoint()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                if (!deps.controlSettings().isAutomationAllowed(token)) {
                    Log.w(TAG, "Ignored ${intent.action}: automation is off or the token is wrong")
                    return@launch
                }
                deps.commands().run(command).onFailure { Log.w(TAG, "${intent.action} failed: ${it.message}") }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "PrivateDnsAutomation"
    }
}
