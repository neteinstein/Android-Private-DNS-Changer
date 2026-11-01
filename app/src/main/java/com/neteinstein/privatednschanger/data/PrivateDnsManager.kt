package com.neteinstein.privatednschanger.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads and writes the (hidden) Private DNS keys in [Settings.Global].
 *
 * Writing requires WRITE_SECURE_SETTINGS, which can only be granted via ADB:
 * `adb shell pm grant <package> android.permission.WRITE_SECURE_SETTINGS`.
 */
@Singleton
class PrivateDnsManager
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        private val resolver get() = context.contentResolver

        val packageName: String get() = context.packageName

        val grantCommand: String
            get() = "adb shell pm grant $packageName ${Manifest.permission.WRITE_SECURE_SETTINGS}"

        fun hasPermission(): Boolean =
            context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
                PackageManager.PERMISSION_GRANTED

        fun currentState(): PrivateDnsState =
            PrivateDnsState(
                mode = PrivateDnsMode.fromValue(Settings.Global.getString(resolver, KEY_MODE)),
                specifier = Settings.Global.getString(resolver, KEY_SPECIFIER)?.takeIf { it.isNotBlank() },
            )

        /** Emits the current state and then every time the system settings change. */
        fun observeState(): Flow<PrivateDnsState> =
            callbackFlow {
                val observer =
                    object : ContentObserver(Handler(Looper.getMainLooper())) {
                        override fun onChange(selfChange: Boolean) {
                            trySend(currentState())
                        }
                    }
                resolver.registerContentObserver(Settings.Global.getUriFor(KEY_MODE), false, observer)
                resolver.registerContentObserver(Settings.Global.getUriFor(KEY_SPECIFIER), false, observer)
                trySend(currentState())
                awaitClose { resolver.unregisterContentObserver(observer) }
            }.conflate()

        /**
         * Sets a private DNS provider hostname. The specifier is written first, then the mode,
         * so the system never switches to hostname mode with an empty host.
         */
        fun setHostname(host: String): Result<Unit> =
            write {
                val trimmed = host.trim()
                require(isValidHostname(trimmed)) { "Invalid hostname: \"$host\"" }
                Settings.Global.putString(resolver, KEY_SPECIFIER, trimmed)
                Settings.Global.putString(resolver, KEY_MODE, PrivateDnsMode.HOSTNAME.value)
            }

        fun setAutomatic(): Result<Unit> =
            write {
                Settings.Global.putString(resolver, KEY_MODE, PrivateDnsMode.AUTOMATIC.value)
            }

        fun disable(): Result<Unit> =
            write {
                Settings.Global.putString(resolver, KEY_MODE, PrivateDnsMode.OFF.value)
            }

        private inline fun write(block: () -> Unit): Result<Unit> {
            if (!hasPermission()) return Result.failure(MissingPermissionException(grantCommand))
            return runCatching(block)
        }

        companion object {
            // Mirrors hidden Settings.Global.PRIVATE_DNS_MODE / PRIVATE_DNS_SPECIFIER.
            const val KEY_MODE = "private_dns_mode"
            const val KEY_SPECIFIER = "private_dns_specifier"

            private val LABEL = Regex("^(?!-)[A-Za-z0-9-]{1,63}(?<!-)$")

            fun isValidHostname(host: String): Boolean {
                if (host.isEmpty() || host.length > 253) return false
                val labels = host.removeSuffix(".").split('.')
                return labels.size >= 2 && labels.all { LABEL.matches(it) }
            }
        }
    }

class MissingPermissionException(
    val grantCommand: String,
) : SecurityException("WRITE_SECURE_SETTINGS not granted. Run: $grantCommand")
