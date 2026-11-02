package org.neteinstein.privatednschanger

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.neteinstein.privatednschanger.widget.publishWidgetPreviews

@HiltAndroidApp
class PrivateDnsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            publishWidgetPreviews(this@PrivateDnsApp)
        }
    }
}
