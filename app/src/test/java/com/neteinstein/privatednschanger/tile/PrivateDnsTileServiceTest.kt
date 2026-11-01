package com.neteinstein.privatednschanger.tile

import android.Manifest
import android.app.Application
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.neteinstein.privatednschanger.data.PrivateDnsManager
import com.neteinstein.privatednschanger.data.PrivateDnsMode
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

@RunWith(AndroidJUnit4::class)
class PrivateDnsTileServiceTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = PrivateDnsManager(app)

    @Before
    fun setUp() {
        Settings.Global.putString(app.contentResolver, PrivateDnsManager.KEY_MODE, "off")
    }

    private fun eventually(condition: () -> Boolean) {
        repeat(300) {
            ShadowLooper.idleMainLooper()
            if (condition()) return
            Thread.sleep(10)
        }
        error("Condition never met")
    }

    @Test
    fun `click toggles private dns on and off`() {
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        val controller = Robolectric.buildService(PrivateDnsTileService::class.java).create()
        val service = controller.get()

        service.onStartListening()
        service.onClick()
        eventually { manager.currentState().mode == PrivateDnsMode.HOSTNAME }

        service.onClick()
        eventually { manager.currentState().mode == PrivateDnsMode.OFF }
        // No controller.destroy(): Robolectric's ShadowTileService cannot run Service.onDestroy, and
        // the "no permission" path (startActivityAndCollapse) needs a bound Quick Settings service.
    }
}
