package org.neteinstein.privatednschanger.data

import android.Manifest
import android.app.Application
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class PrivateDnsToggleTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = PrivateDnsManager(app)
    private val presets = DnsPresetsRepository(app)
    private val toggle = PrivateDnsToggle(app, manager, presets)

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        Settings.Global.putString(app.contentResolver, PrivateDnsManager.KEY_MODE, "off")
        runBlocking { presets.setToggleHost("dns.adguard-dns.com") }
    }

    /**
     * Runs [block] off the main thread while pumping the main looper: toggle() refreshes the Glance
     * widget, which needs the main thread, so blocking it (plain runBlocking here) can deadlock.
     */
    private fun <T> pumping(block: suspend () -> T): T {
        val result = CompletableDeferred<T>()
        CoroutineScope(Dispatchers.Default).launch { result.complete(block()) }
        repeat(1_000) {
            ShadowLooper.idleMainLooper()
            if (result.isCompleted) return result.getCompleted()
            Thread.sleep(10)
        }
        error("Timed out")
    }

    @Test
    fun `off toggles on to the configured host`() {
        assertFalse(toggle.isOn())

        assertTrue(pumping { toggle.toggle() }.isSuccess)

        assertTrue(toggle.isOn())
        assertEquals(PrivateDnsState(PrivateDnsMode.HOSTNAME, "dns.adguard-dns.com"), manager.currentState())
    }

    @Test
    fun `on toggles off`() {
        manager.setHostname("dns.google")

        assertTrue(pumping { toggle.toggle() }.isSuccess)

        assertEquals(PrivateDnsMode.OFF, manager.currentState().mode)
    }

    @Test
    fun `automatic counts as off and toggles on`() {
        manager.setAutomatic()
        assertFalse(toggle.isOn())

        pumping { toggle.toggle() }

        assertEquals(PrivateDnsMode.HOSTNAME, manager.currentState().mode)
    }

    @Test
    fun `toggle fails without the permission`() {
        shadowOf(app).denyPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)

        assertTrue(pumping { toggle.toggle() }.exceptionOrNull() is MissingPermissionException)
        assertEquals(PrivateDnsMode.OFF, manager.currentState().mode)
    }

    @Test
    fun `with cycling on, taps step through favourites`() {
        runBlocking {
            presets.setFavorite("dns.google", true)
            presets.setFavorite("dns.quad9.net", true)
            presets.setCycleFavorites(true)
        }
        try {
            pumping { toggle.toggle() }
            assertEquals("dns.google", manager.currentState().specifier)
            pumping { toggle.toggle() }
            assertEquals("dns.quad9.net", manager.currentState().specifier)
            pumping { toggle.toggle() }
            assertEquals(PrivateDnsMode.OFF, manager.currentState().mode)
        } finally {
            runBlocking {
                presets.setCycleFavorites(false)
                presets.setFavorite("dns.google", false)
                presets.setFavorite("dns.quad9.net", false)
            }
        }
    }
}
