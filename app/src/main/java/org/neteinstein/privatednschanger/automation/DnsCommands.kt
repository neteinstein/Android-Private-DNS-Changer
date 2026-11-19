package org.neteinstein.privatednschanger.automation

import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import org.neteinstein.privatednschanger.R
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.PrivateDnsManager
import org.neteinstein.privatednschanger.data.PrivateDnsToggle
import org.neteinstein.privatednschanger.pause.PauseController
import org.neteinstein.privatednschanger.pause.PauseStore
import javax.inject.Inject
import javax.inject.Singleton

/** Something a shortcut or an automation app asks for. */
sealed interface DnsCommand {
    /** Your provider, or [host] when given. */
    data class TurnOn(
        val host: String? = null,
    ) : DnsCommand

    data object TurnOff : DnsCommand

    data object Automatic : DnsCommand

    data object Toggle : DnsCommand

    data class Pause(
        val minutes: Int,
    ) : DnsCommand

    data object Resume : DnsCommand

    companion object {
        const val PREFIX = "org.neteinstein.privatednschanger.action."
        const val ACTION_TURN_ON = PREFIX + "TURN_ON"
        const val ACTION_TURN_OFF = PREFIX + "TURN_OFF"
        const val ACTION_SET_AUTOMATIC = PREFIX + "SET_AUTOMATIC"
        const val ACTION_TOGGLE = PREFIX + "TOGGLE"
        const val ACTION_PAUSE = PREFIX + "PAUSE"
        const val ACTION_RESUME = PREFIX + "RESUME"
        const val EXTRA_HOST = "host"
        const val EXTRA_MINUTES = "minutes"
        const val EXTRA_TOKEN = "token"

        const val MAX_PAUSE_MINUTES = 24 * 60

        /** Null for an unknown action or an invalid hostname. */
        fun parse(
            action: String?,
            host: String?,
            minutes: Int?,
        ): DnsCommand? =
            when (action) {
                ACTION_TURN_ON -> {
                    when {
                        host.isNullOrBlank() -> TurnOn()
                        PrivateDnsManager.isValidHostname(host.trim()) -> TurnOn(host.trim())
                        else -> null
                    }
                }

                ACTION_TURN_OFF -> {
                    TurnOff
                }

                ACTION_SET_AUTOMATIC -> {
                    Automatic
                }

                ACTION_TOGGLE -> {
                    Toggle
                }

                ACTION_PAUSE -> {
                    Pause((minutes ?: PauseController.DEFAULT_MINUTES).coerceIn(1, MAX_PAUSE_MINUTES))
                }

                ACTION_RESUME -> {
                    Resume
                }

                else -> {
                    null
                }
            }

        fun parse(intent: Intent): DnsCommand? =
            parse(
                intent.action,
                intent.getStringExtra(EXTRA_HOST),
                // Tasker sends numbers as strings unless told otherwise; accept both.
                if (intent.hasExtra(EXTRA_MINUTES)) {
                    intent.getIntExtra(EXTRA_MINUTES, -1).takeIf { it > 0 }
                        ?: intent.getStringExtra(EXTRA_MINUTES)?.trim()?.toIntOrNull()
                } else {
                    null
                },
            )
    }
}

/** Runs [DnsCommand]s and describes the outcome in a sentence for a toast. */
@Singleton
class DnsCommands
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val dnsManager: PrivateDnsManager,
        private val presets: DnsPresetsRepository,
        private val toggle: PrivateDnsToggle,
        private val pause: PauseController,
        private val pauseStore: PauseStore,
    ) {
        suspend fun run(command: DnsCommand): Result<String> =
            when (command) {
                is DnsCommand.TurnOn -> {
                    val host = command.host ?: presets.toggleHost()
                    toggle.apply(host).map { context.getString(R.string.msg_set_to, presets.nameOf(host)) }
                }

                DnsCommand.TurnOff -> {
                    toggle.apply(null).map { context.getString(R.string.msg_turned_off) }
                }

                DnsCommand.Automatic -> {
                    dnsManager
                        .setAutomatic()
                        .onSuccess {
                            pauseStore.cancel()
                            toggle.refreshSurfaces()
                        }.map { context.getString(R.string.msg_set_automatic) }
                }

                DnsCommand.Toggle -> {
                    val target = toggle.nextTarget()
                    toggle.apply(target).map {
                        if (target ==
                            null
                        ) {
                            context.getString(R.string.msg_turned_off)
                        } else {
                            context.getString(R.string.msg_set_to, presets.nameOf(target))
                        }
                    }
                }

                is DnsCommand.Pause -> {
                    pause.pause(command.minutes).map {
                        context.resources.getQuantityString(R.plurals.msg_paused, command.minutes, command.minutes)
                    }
                }

                DnsCommand.Resume -> {
                    pause.resume().map { context.getString(R.string.msg_resumed) }
                }
            }.recoverCatching { throw IllegalStateException(errorMessage(context, it), it) }
    }

/** A user-facing sentence for a failed change. */
fun errorMessage(
    context: Context,
    error: Throwable,
): String =
    when (error) {
        is org.neteinstein.privatednschanger.data.MissingPermissionException -> {
            context.getString(
                R.string.error_missing_permission,
                error.grantCommand,
            )
        }

        else -> {
            context.getString(R.string.error_change_failed)
        }
    }
