package com.neteinstein.privatednschanger.tile

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.neteinstein.privatednschanger.MainActivity
import com.neteinstein.privatednschanger.data.DnsPresetsRepository
import com.neteinstein.privatednschanger.data.PrivateDnsManager
import com.neteinstein.privatednschanger.data.PrivateDnsMode
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Quick settings tile: toggles between Off and the last used Private DNS hostname.
 */
@AndroidEntryPoint
class PrivateDnsTileService : TileService() {

    @Inject lateinit var dnsManager: PrivateDnsManager
    @Inject lateinit var presets: DnsPresetsRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (!dnsManager.hasPermission()) {
            openApp()
            return
        }
        scope.launch {
            val state = dnsManager.currentState()
            val result = if (state.mode == PrivateDnsMode.OFF) {
                val host = state.specifier ?: presets.lastHostOrDefault()
                dnsManager.setHostname(host).onSuccess { presets.setLastHost(host) }
            } else {
                dnsManager.disable()
            }
            result.onFailure {
                Toast.makeText(this@PrivateDnsTileService, it.message, Toast.LENGTH_LONG).show()
            }
            updateTile()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val state = dnsManager.currentState()
        tile.state = when {
            !dnsManager.hasPermission() -> Tile.STATE_UNAVAILABLE
            state.mode == PrivateDnsMode.OFF -> Tile.STATE_INACTIVE
            else -> Tile.STATE_ACTIVE
        }
        tile.subtitle = when (state.mode) {
            PrivateDnsMode.OFF -> "Off"
            PrivateDnsMode.AUTOMATIC -> "Automatic"
            PrivateDnsMode.HOSTNAME -> state.specifier ?: "Hostname"
        }
        tile.updateTile()
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE),
            )
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        /** Ask the system to refresh the tile, e.g. after changing DNS from the app. */
        fun requestUpdate(context: Context) {
            requestListeningState(
                context,
                ComponentName(context, PrivateDnsTileService::class.java),
            )
        }
    }
}
