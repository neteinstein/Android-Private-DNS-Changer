package org.neteinstein.privatednschanger.data

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.qualifiers.ApplicationContext
import org.neteinstein.privatednschanger.pause.PauseStore
import org.neteinstein.privatednschanger.tile.PrivateDnsTileService
import org.neteinstein.privatednschanger.widget.PrivateDnsWidget
import javax.inject.Inject
import javax.inject.Singleton

/**
 * On/off toggle shared by the home screen widget and the quick settings tile.
 *
 * "On" means hostname mode; turning it on applies the pre-configured hostname
 * (the one picked in the app). "Off" disables Private DNS. With "cycle through favourites" on and
 * at least two starred providers, each tap moves to the next one instead, and then to Off.
 */
@Singleton
class PrivateDnsToggle
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val dnsManager: PrivateDnsManager,
        private val presets: DnsPresetsRepository,
        private val pauseStore: PauseStore = PauseStore(context),
    ) {
        fun isOn(state: PrivateDnsState = dnsManager.currentState()): Boolean = state.mode == PrivateDnsMode.HOSTNAME

        /** The hostname the next tap switches to, or null when it turns Private DNS off. */
        suspend fun nextTarget(state: PrivateDnsState = dnsManager.currentState()): String? =
            nextToggleTarget(
                state = state,
                toggleHost = presets.toggleHost(),
                cycle = if (presets.cycleFavorites()) presets.favorites().map { it.host } else emptyList(),
            )

        suspend fun toggle(): Result<Unit> = apply(nextTarget())

        /** Switches to [host], or turns Private DNS off when it is null. A manual change ends any pause. */
        suspend fun apply(host: String?): Result<Unit> {
            val result = if (host == null) dnsManager.disable() else dnsManager.setHostname(host)
            if (result.isSuccess) pauseStore.cancel()
            refreshSurfaces()
            return result
        }

        /** Redraws the widget(s) and asks the system to refresh the quick settings tile. */
        suspend fun refreshSurfaces() {
            runCatching {
                TileService.requestListeningState(
                    context,
                    ComponentName(context, PrivateDnsTileService::class.java),
                )
            }
            refreshWidgets()
        }

        suspend fun refreshWidgets() {
            PrivateDnsWidget().updateAll(context)
        }
    }

/**
 * What a tap on the widget or tile does. Without a cycle (fewer than two favourites) it switches
 * between Off and [toggleHost]. With one, Off → cycle[0] → cycle[1] → … → Off; a provider that is
 * not in the cycle goes to Off.
 */
fun nextToggleTarget(
    state: PrivateDnsState,
    toggleHost: String,
    cycle: List<String>,
): String? {
    val on = state.mode == PrivateDnsMode.HOSTNAME
    if (cycle.size < 2) return if (on) null else toggleHost
    if (!on) return cycle.first()
    val index = cycle.indexOf(state.specifier)
    return if (index < 0 || index == cycle.lastIndex) null else cycle[index + 1]
}
