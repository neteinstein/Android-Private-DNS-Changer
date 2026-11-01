package com.neteinstein.privatednschanger.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class DnsPreset(val name: String, val host: String, val builtIn: Boolean)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class DnsPresetsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    val presets: Flow<List<DnsPreset>> = context.dataStore.data.map { prefs ->
        BUILT_IN + prefs[KEY_CUSTOM].orEmpty().sorted().map { DnsPreset(it, it, builtIn = false) }
    }

    /** Last hostname used; the quick settings tile re-enables this one. */
    val lastHost: Flow<String?> = context.dataStore.data.map { it[KEY_LAST_HOST] }

    suspend fun lastHostOrDefault(): String =
        lastHost.first() ?: BUILT_IN.first().host

    suspend fun setLastHost(host: String) {
        context.dataStore.edit { it[KEY_LAST_HOST] = host }
    }

    suspend fun addCustom(host: String) {
        if (BUILT_IN.any { it.host == host }) return
        context.dataStore.edit { it[KEY_CUSTOM] = it[KEY_CUSTOM].orEmpty() + host }
    }

    suspend fun removeCustom(host: String) {
        context.dataStore.edit { it[KEY_CUSTOM] = it[KEY_CUSTOM].orEmpty() - host }
    }

    companion object {
        private val KEY_CUSTOM = stringSetPreferencesKey("custom_hosts")
        private val KEY_LAST_HOST = stringPreferencesKey("last_host")

        val BUILT_IN = listOf(
            DnsPreset("Cloudflare", "one.one.one.one", builtIn = true),
            DnsPreset("Cloudflare (malware blocking)", "security.cloudflare-dns.com", builtIn = true),
            DnsPreset("Google", "dns.google", builtIn = true),
            DnsPreset("Quad9", "dns.quad9.net", builtIn = true),
            DnsPreset("AdGuard", "dns.adguard-dns.com", builtIn = true),
            DnsPreset("Mullvad (ad blocking)", "adblock.dns.mullvad.net", builtIn = true),
        )
    }
}
