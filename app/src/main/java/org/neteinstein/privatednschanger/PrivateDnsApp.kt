package org.neteinstein.privatednschanger

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import org.neteinstein.privatednschanger.data.DnsFallbackMonitor
import org.neteinstein.privatednschanger.data.DnsFallbackSettings
import org.neteinstein.privatednschanger.widget.publishWidgetPreviews

@HiltAndroidApp
class PrivateDnsApp : Application() {
    @Inject lateinit var fallbackMonitor: DnsFallbackMonitor

    @Inject lateinit var fallbackSettings: DnsFallbackSettings

    override fun onCreate() {
        super.onCreate()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            if (fallbackSettings.isEnabled()) fallbackMonitor.start()
            publishWidgetPreviews(this@PrivateDnsApp)
        }
    }
}
