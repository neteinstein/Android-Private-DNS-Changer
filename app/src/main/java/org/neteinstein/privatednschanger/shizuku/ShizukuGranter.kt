package org.neteinstein.privatednschanger.shizuku

import android.Manifest
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.neteinstein.privatednschanger.data.PrivateDnsManager
import rikka.shizuku.Shizuku
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

enum class ShizukuStatus {
    /** Shizuku is not installed or not started. */
    NOT_RUNNING,

    /** A Shizuku version older than 11, which this app can't use. */
    TOO_OLD,
    READY,
}

sealed class ShizukuGrantException(
    message: String,
) : Exception(message) {
    class NotRunning : ShizukuGrantException("Shizuku is not running")

    class Denied : ShizukuGrantException("Shizuku access was denied")

    class Failed(
        detail: String,
    ) : ShizukuGrantException(detail)
}

/**
 * Grants WRITE_SECURE_SETTINGS through Shizuku (https://shizuku.rikka.app), which runs with the
 * same rights as `adb shell`. It runs the very `pm grant` command the app shows for a computer.
 */
@Singleton
class ShizukuGranter
    @Inject
    constructor(
        private val dnsManager: PrivateDnsManager,
    ) {
        fun status(): ShizukuStatus =
            runCatching {
                when {
                    !Shizuku.pingBinder() -> ShizukuStatus.NOT_RUNNING
                    Shizuku.isPreV11() -> ShizukuStatus.TOO_OLD
                    else -> ShizukuStatus.READY
                }
            }.getOrDefault(ShizukuStatus.NOT_RUNNING)

        suspend fun grant(): Result<Unit> =
            runCatching {
                if (status() != ShizukuStatus.READY) throw ShizukuGrantException.NotRunning()
                if (!requestPermission()) throw ShizukuGrantException.Denied()
                val exit =
                    withContext(
                        Dispatchers.IO,
                    ) { runAsShell(arrayOf("pm", "grant", dnsManager.packageName, Manifest.permission.WRITE_SECURE_SETTINGS)) }
                if (exit != 0 || !dnsManager.hasPermission()) throw ShizukuGrantException.Failed("pm grant exited with $exit")
            }

        private suspend fun requestPermission(): Boolean {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return true
            if (Shizuku.shouldShowRequestPermissionRationale()) return false // "Deny and don't ask again"
            return suspendCancellableCoroutine { cont ->
                val listener =
                    object : Shizuku.OnRequestPermissionResultListener {
                        override fun onRequestPermissionResult(
                            requestCode: Int,
                            grantResult: Int,
                        ) {
                            if (requestCode != REQUEST_CODE) return
                            Shizuku.removeRequestPermissionResultListener(this)
                            if (cont.isActive) cont.resume(grantResult == PackageManager.PERMISSION_GRANTED)
                        }
                    }
                Shizuku.addRequestPermissionResultListener(listener)
                cont.invokeOnCancellation { Shizuku.removeRequestPermissionResultListener(listener) }
                Shizuku.requestPermission(REQUEST_CODE)
            }
        }

        /**
         * Shizuku 13 made newProcess private in favour of bound "user services", which would be a lot
         * of machinery for one command. Calling it reflectively is the widely used workaround;
         * app/proguard-rules.pro keeps the method for release builds.
         */
        private fun runAsShell(command: Array<String>): Int {
            val method =
                Shizuku::class.java.getDeclaredMethod(
                    "newProcess",
                    Array<String>::class.java,
                    Array<String>::class.java,
                    String::class.java,
                )
            method.isAccessible = true
            val process = method.invoke(null, command, null, null) as Process
            if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroy()
                return -1
            }
            return process.exitValue()
        }

        private companion object {
            const val REQUEST_CODE = 4242
            const val TIMEOUT_SECONDS = 15L
        }
    }
