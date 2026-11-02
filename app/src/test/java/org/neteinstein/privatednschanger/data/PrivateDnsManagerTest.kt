package org.neteinstein.privatednschanger.data

import android.Manifest
import android.app.Application
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

@RunWith(AndroidJUnit4::class)
class PrivateDnsManagerTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val resolver get() = app.contentResolver
    private lateinit var manager: PrivateDnsManager

    @Before
    fun setUp() {
        manager = PrivateDnsManager(app)
        Settings.Global.putString(resolver, PrivateDnsManager.KEY_MODE, null)
        Settings.Global.putString(resolver, PrivateDnsManager.KEY_SPECIFIER, null)
    }

    private fun grant() = shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)

    private fun setting(key: String): String? = Settings.Global.getString(resolver, key)

    @Test
    fun `grant command names this package`() {
        assertEquals(
            "adb shell pm grant ${app.packageName} android.permission.WRITE_SECURE_SETTINGS",
            manager.grantCommand,
        )
    }

    @Test
    fun `without the permission nothing is written`() {
        shadowOf(app).denyPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        assertFalse(manager.hasPermission())

        val result = manager.setHostname("dns.google")

        assertTrue(result.exceptionOrNull() is MissingPermissionException)
        assertTrue(result.exceptionOrNull()!!.message!!.contains(manager.grantCommand))
        assertNull(setting(PrivateDnsManager.KEY_MODE))
        assertNull(setting(PrivateDnsManager.KEY_SPECIFIER))
        assertTrue(manager.disable().isFailure)
        assertTrue(manager.setAutomatic().isFailure)
    }

    @Test
    fun `setHostname writes specifier and hostname mode`() {
        grant()

        assertTrue(manager.setHostname("  dns.quad9.net ").isSuccess)

        assertEquals("dns.quad9.net", setting(PrivateDnsManager.KEY_SPECIFIER))
        assertEquals("hostname", setting(PrivateDnsManager.KEY_MODE))
        assertEquals(PrivateDnsState(PrivateDnsMode.HOSTNAME, "dns.quad9.net"), manager.currentState())
    }

    @Test
    fun `invalid hostname is rejected and leaves settings untouched`() {
        grant()
        manager.setHostname("dns.google")

        val result = manager.setHostname("not a host")

        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertEquals("dns.google", setting(PrivateDnsManager.KEY_SPECIFIER))
        assertEquals("hostname", setting(PrivateDnsManager.KEY_MODE))
    }

    @Test
    fun `disable and automatic only change the mode`() {
        grant()
        manager.setHostname("dns.google")

        assertTrue(manager.disable().isSuccess)
        assertEquals("off", setting(PrivateDnsManager.KEY_MODE))
        assertEquals("dns.google", setting(PrivateDnsManager.KEY_SPECIFIER))

        assertTrue(manager.setAutomatic().isSuccess)
        assertEquals("opportunistic", setting(PrivateDnsManager.KEY_MODE))
    }

    @Test
    fun `unset settings read as automatic without a host`() {
        assertEquals(PrivateDnsState(PrivateDnsMode.AUTOMATIC, null), manager.currentState())
        Settings.Global.putString(resolver, PrivateDnsManager.KEY_SPECIFIER, " ")
        assertNull(manager.currentState().specifier)
    }

    @Test
    fun `observeState emits the current state and then changes`() {
        grant()
        val states = mutableListOf<PrivateDnsState>()
        // Unconfined: collect on the thread that emits, i.e. the main looper the observer runs on.
        val job = CoroutineScope(Dispatchers.Unconfined).launch { manager.observeState().collect { states += it } }

        manager.disable()
        ShadowLooper.idleMainLooper()
        job.cancel()

        assertEquals(PrivateDnsMode.AUTOMATIC, states.first().mode)
        assertEquals(PrivateDnsMode.OFF, states.last().mode)
    }
}
