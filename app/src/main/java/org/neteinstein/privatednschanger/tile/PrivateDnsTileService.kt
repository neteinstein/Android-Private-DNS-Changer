package org.neteinstein.privatednschanger.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.neteinstein.privatednschanger.MainActivity
import org.neteinstein.privatednschanger.R
import org.neteinstein.privatednschanger.automation.errorMessage
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.PrivateDnsManager
import org.neteinstein.privatednschanger.data.PrivateDnsToggle
import javax.inject.Inject

/**
 * Quick settings tile (the buttons above the notification list): toggles Private DNS
 * between Off and the pre-configured hostname, or steps through your favourites.
 */
@AndroidEntryPoint
class PrivateDnsTileService : TileService() {
    @Inject lateinit var dnsManager: PrivateDnsManager

    @Inject lateinit var toggle: PrivateDnsToggle

    @Inject lateinit var presets: DnsPresetsRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            updateTile()
            // DNS may have been changed from system Settings; keep the widget in sync too.
            toggle.refreshWidgets()
        }
    }

    override fun onClick() {
        super.onClick()
        if (!dnsManager.hasPermission()) {
            openApp()
            return
        }
        scope.launch {
            toggle.toggle().onFailure {
                Toast.makeText(this@PrivateDnsTileService, errorMessage(this@PrivateDnsTileService, it), Toast.LENGTH_LONG).show()
            }
            updateTile()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun updateTile() {
        val tile = qsTile ?: return
        val state = dnsManager.currentState()
        val on = toggle.isOn(state)
        tile.label = getString(R.string.tile_label)
        tile.state =
            when {
                !dnsManager.hasPermission() -> Tile.STATE_UNAVAILABLE
                on -> Tile.STATE_ACTIVE
                else -> Tile.STATE_INACTIVE
            }
        tile.subtitle =
            when {
                !dnsManager.hasPermission() -> getString(R.string.setup_needed)
                on -> state.specifier?.let { presets.nameOf(it) }
                else -> getString(R.string.off_tap_for, toggle.nextTarget(state)?.let { presets.nameOf(it) }.orEmpty())
            }
        tile.updateTile()
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE),
            )
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }
}
