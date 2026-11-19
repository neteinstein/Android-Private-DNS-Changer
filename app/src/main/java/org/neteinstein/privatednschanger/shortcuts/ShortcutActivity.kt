package org.neteinstein.privatednschanger.shortcuts

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import org.neteinstein.privatednschanger.automation.ControlSettings
import org.neteinstein.privatednschanger.automation.DnsCommand
import org.neteinstein.privatednschanger.automation.DnsCommands
import javax.inject.Inject

/** Invisible target of the launcher shortcuts: runs the command, shows a toast and closes. */
@AndroidEntryPoint
class ShortcutActivity : ComponentActivity() {
    @Inject lateinit var commands: DnsCommands

    @Inject lateinit var controlSettings: ControlSettings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val command = DnsCommand.parse(intent)
        val token = intent.getStringExtra(DnsCommand.EXTRA_TOKEN)
        lifecycleScope.launch {
            if (command != null && controlSettings.isShortcutAllowed(token)) {
                val result = commands.run(command)
                val message = result.getOrElse { it.message }
                if (message != null) Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
            }
            finish()
        }
    }
}
