package org.neteinstein.privatednschanger

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.neteinstein.privatednschanger.automation.ControlSettings
import org.neteinstein.privatednschanger.data.DnsFallbackMonitor
import org.neteinstein.privatednschanger.data.DnsFallbackSettings
import org.neteinstein.privatednschanger.data.DnsPreset
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.rules.NetworkRulesMonitor
import org.neteinstein.privatednschanger.rules.NetworkRulesSettings
import org.neteinstein.privatednschanger.shortcuts.AppShortcuts
import org.neteinstein.privatednschanger.shortcuts.shortcutSpecs
import org.neteinstein.privatednschanger.widget.publishWidgetPreviews
import javax.inject.Inject

@HiltAndroidApp
class PrivateDnsApp : Application() {
    @Inject lateinit var fallbackMonitor: DnsFallbackMonitor

    @Inject lateinit var fallbackSettings: DnsFallbackSettings

    @Inject lateinit var rulesMonitor: NetworkRulesMonitor

    @Inject lateinit var rulesSettings: NetworkRulesSettings

    @Inject lateinit var presets: DnsPresetsRepository

    @Inject lateinit var controlSettings: ControlSettings

    override fun onCreate() {
        super.onCreate()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope.launch {
            if (fallbackSettings.isEnabled()) fallbackMonitor.start()
            if (rulesSettings.rules().enabled) rulesMonitor.restore()
            publishWidgetPreviews(this@PrivateDnsApp)
        }
        // Keep the launcher shortcuts in step with your favourites and the widget's provider.
        scope.launch {
            val token = controlSettings.shortcutToken()
            combine(presets.presets, presets.favoritesFlow, presets.toggleHostFlow) { all, favorites, toggleHost ->
                shortcutSpecs(favorites, all.firstOrNull { it.host == toggleHost } ?: DnsPreset(toggleHost, toggleHost, builtIn = false))
            }.distinctUntilChanged()
                .collect { AppShortcuts.update(this@PrivateDnsApp, it, token) }
        }
    }
}
