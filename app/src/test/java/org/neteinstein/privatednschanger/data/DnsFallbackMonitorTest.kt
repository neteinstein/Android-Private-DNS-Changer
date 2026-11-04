package org.neteinstein.privatednschanger.data

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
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
import org.neteinstein.privatednschanger.R
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowNetworkCapabilities

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class DnsFallbackMonitorTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = PrivateDnsManager(app)
    private val settings = DnsFallbackSettings(app)
    private val monitor = DnsFallbackMonitor(app, manager, settings)
    private val connectivity = app.getSystemService(ConnectivityManager::class.java)
    private val notifications = shadowOf(app.getSystemService(NotificationManager::class.java))

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        runBlocking {
            settings.setEnabled(false)
            settings.setPeriodic(false)
        }
        setMode(PrivateDnsMode.HOSTNAME)
        setCapabilities(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun setMode(mode: PrivateDnsMode) {
        Settings.Global.putString(app.contentResolver, PrivateDnsManager.KEY_MODE, mode.value)
        Settings.Global.putString(app.contentResolver, PrivateDnsManager.KEY_SPECIFIER, "dns.google")
    }

    private fun setCapabilities(vararg capabilities: Int) {
        val caps = ShadowNetworkCapabilities.newInstance()
        capabilities.forEach { shadowOf(caps).addCapability(it) }
        shadowOf(connectivity).setNetworkCapabilities(connectivity.activeNetwork, caps)
    }

    /** Runs [block] off the main thread while pumping the main looper (surface refreshes need it). */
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
    fun `connected but unvalidated on a hostname is failing`() {
        assertTrue(monitor.isFailingNow())
    }

    @Test
    fun `a validated network is not failing`() {
        setCapabilities(NetworkCapabilities.NET_CAPABILITY_INTERNET, NetworkCapabilities.NET_CAPABILITY_VALIDATED)

        assertFalse(monitor.isFailingNow())
    }

    @Test
    fun `a captive portal is not failing`() {
        setCapabilities(NetworkCapabilities.NET_CAPABILITY_INTERNET, NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)

        assertFalse(monitor.isFailingNow())
    }

    @Test
    fun `other modes are never failing`() {
        setMode(PrivateDnsMode.AUTOMATIC)

        assertFalse(monitor.isFailingNow())
    }

    @Test
    fun `a revert that fixed the connection is kept and announced`() {
        setMode(PrivateDnsMode.AUTOMATIC)
        setCapabilities(NetworkCapabilities.NET_CAPABILITY_INTERNET, NetworkCapabilities.NET_CAPABILITY_VALIDATED)

        runBlocking { monitor.confirmRevert("dns.google") }

        assertEquals(PrivateDnsMode.AUTOMATIC, manager.currentState().mode)
        val posted = notifications.allNotifications.single()
        assertEquals(app.getString(R.string.fallback_title), posted.extras.getString(Notification.EXTRA_TITLE))
    }

    @Test
    fun `a revert that did not help puts the provider back without announcing`() {
        setMode(PrivateDnsMode.AUTOMATIC)

        pumping { monitor.confirmRevert("dns.google") }

        assertEquals(PrivateDnsState(PrivateDnsMode.HOSTNAME, "dns.google"), manager.currentState())
        assertTrue(notifications.allNotifications.isEmpty())
    }

    @Test
    fun `a mode the user changed meanwhile is left alone`() {
        setMode(PrivateDnsMode.OFF)

        runBlocking { monitor.confirmRevert("dns.google") }

        assertEquals(PrivateDnsMode.OFF, manager.currentState().mode)
        assertTrue(notifications.allNotifications.isEmpty())
    }

    @Test
    fun `the periodic check does nothing while the feature is off`() {
        setCapabilities(NetworkCapabilities.NET_CAPABILITY_INTERNET, NetworkCapabilities.NET_CAPABILITY_VALIDATED)

        runBlocking { monitor.periodicCheck() }

        assertEquals(PrivateDnsMode.HOSTNAME, manager.currentState().mode)
    }

    @Test
    fun `the periodic check on a healthy hostname network changes nothing`() {
        runBlocking { settings.setEnabled(true) }
        setCapabilities(NetworkCapabilities.NET_CAPABILITY_INTERNET, NetworkCapabilities.NET_CAPABILITY_VALIDATED)

        runBlocking { monitor.periodicCheck() }

        assertEquals(PrivateDnsMode.HOSTNAME, manager.currentState().mode)
    }

    @Test
    fun `the periodic check ignores other modes`() {
        runBlocking { settings.setEnabled(true) }
        setMode(PrivateDnsMode.AUTOMATIC)

        runBlocking { monitor.periodicCheck() }

        assertEquals(PrivateDnsMode.AUTOMATIC, manager.currentState().mode)
    }

    @Test
    fun `the periodic job is scheduled only when both switches are on and cancelled otherwise`() {
        val work = WorkManager.getInstance(app)

        runBlocking {
            settings.setEnabled(true)
            settings.setPeriodic(true)
            monitor.refreshSchedule()
        }
        assertEquals(
            WorkInfo.State.ENQUEUED,
            work
                .getWorkInfosForUniqueWork("dns_fallback_periodic")
                .get()
                .single()
                .state,
        )

        runBlocking {
            settings.setPeriodic(false)
            monitor.refreshSchedule()
        }
        assertEquals(
            WorkInfo.State.CANCELLED,
            work
                .getWorkInfosForUniqueWork("dns_fallback_periodic")
                .get()
                .single()
                .state,
        )
    }

    @Test
    fun `a failing network queues the delayed check and a healthy one cancels it`() {
        val work = WorkManager.getInstance(app)
        runBlocking { settings.setEnabled(true) }

        runBlocking { monitor.onNetworkChanged() }
        assertEquals(
            WorkInfo.State.ENQUEUED,
            work
                .getWorkInfosForUniqueWork("dns_fallback_check")
                .get()
                .single()
                .state,
        )

        setCapabilities(NetworkCapabilities.NET_CAPABILITY_INTERNET, NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        runBlocking { monitor.onNetworkChanged() }
        assertEquals(
            WorkInfo.State.CANCELLED,
            work
                .getWorkInfosForUniqueWork("dns_fallback_check")
                .get()
                .single()
                .state,
        )
    }
}
