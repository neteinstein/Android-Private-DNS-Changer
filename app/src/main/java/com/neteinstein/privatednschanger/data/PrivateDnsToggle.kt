package com.neteinstein.privatednschanger.data

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import androidx.glance.appwidget.updateAll
import com.neteinstein.privatednschanger.tile.PrivateDnsTileService
import com.neteinstein.privatednschanger.widget.PrivateDnsWidget
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * On/off toggle shared by the home screen widget and the quick settings tile.
 *
 * "On" means hostname mode; turning it on applies the pre-configured hostname
 * (the one picked in the app). "Off" disables Private DNS.
 */
@Singleton
class PrivateDnsToggle
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val dnsManager: PrivateDnsManager,
        private val presets: DnsPresetsRepository,
    ) {
        fun isOn(state: PrivateDnsState = dnsManager.currentState()): Boolean = state.mode == PrivateDnsMode.HOSTNAME

        suspend fun toggle(): Result<Unit> {
            val result =
                if (isOn()) {
                    dnsManager.disable()
                } else {
                    dnsManager.setHostname(presets.toggleHost())
                }
            refreshSurfaces()
            return result
        }

        /** Redraws the widget(s) and asks the system to refresh the quick settings tile. */
        suspend fun refreshSurfaces() {
            TileService.requestListeningState(
                context,
                ComponentName(context, PrivateDnsTileService::class.java),
            )
            refreshWidgets()
        }

        suspend fun refreshWidgets() {
            PrivateDnsWidget().updateAll(context)
        }
    }
