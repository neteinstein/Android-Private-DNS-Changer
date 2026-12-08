package org.neteinstein.privatednschanger.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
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

/** How the provider list is grouped in the app. */
enum class PresetCategory {
    STANDARD,
    BLOCKING,
    FAMILY,
    CUSTOM,
}

data class DnsPreset(
    val name: String,
    val host: String,
    val builtIn: Boolean,
    val category: PresetCategory = if (builtIn) PresetCategory.STANDARD else PresetCategory.CUSTOM,
)

internal val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class DnsPresetsRepository
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        val presets: Flow<List<DnsPreset>> = context.dataStore.data.map(::presetsFrom)

        /** The pre-configured hostname the widget and quick settings tile switch on. */
        val toggleHostFlow: Flow<String> =
            context.dataStore.data.map { it[KEY_TOGGLE_HOST] ?: DEFAULT_HOST }

        /** Starred providers, in the order the app lists them. */
        val favoritesFlow: Flow<List<DnsPreset>> =
            context.dataStore.data.map { prefs ->
                val starred = prefs[KEY_FAVORITES].orEmpty()
                presetsFrom(prefs).filter { it.host in starred }
            }

        /** When on, the widget and tile step Off → favourite 1 → favourite 2 → … → Off. */
        val cycleFavoritesFlow: Flow<Boolean> = context.dataStore.data.map { it[KEY_CYCLE] ?: false }

        suspend fun toggleHost(): String = toggleHostFlow.first()

        suspend fun favorites(): List<DnsPreset> = favoritesFlow.first()

        suspend fun cycleFavorites(): Boolean = cycleFavoritesFlow.first()

        /** The display name for [host]: the preset's or custom name, or the host itself. */
        suspend fun nameOf(host: String): String = presets.first().firstOrNull { it.host == host }?.name ?: host

        suspend fun setToggleHost(host: String) {
            context.dataStore.edit { it[KEY_TOGGLE_HOST] = host }
        }

        suspend fun setCycleFavorites(enabled: Boolean) {
            context.dataStore.edit { it[KEY_CYCLE] = enabled }
        }

        suspend fun setFavorite(
            host: String,
            favorite: Boolean,
        ) {
            context.dataStore.edit {
                val current = it[KEY_FAVORITES].orEmpty()
                it[KEY_FAVORITES] = if (favorite) current + host else current - host
            }
        }

        /** Adds a custom provider. [name] is optional; a blank one shows the hostname instead. */
        suspend fun addCustom(
            host: String,
            name: String? = null,
        ) {
            if (BUILT_IN.any { it.host == host }) return
            context.dataStore.edit {
                it[KEY_CUSTOM] = it[KEY_CUSTOM].orEmpty() + host
                if (!name.isNullOrBlank()) it[nameKey(host)] = name.trim()
            }
        }

        /** Renames a custom provider. A blank name goes back to showing the hostname. */
        suspend fun renameCustom(
            host: String,
            name: String,
        ) {
            context.dataStore.edit {
                if (host !in it[KEY_CUSTOM].orEmpty()) return@edit
                if (name.isBlank()) it.remove(nameKey(host)) else it[nameKey(host)] = name.trim()
            }
        }

        suspend fun removeCustom(host: String) {
            context.dataStore.edit {
                it[KEY_CUSTOM] = it[KEY_CUSTOM].orEmpty() - host
                it[KEY_FAVORITES] = it[KEY_FAVORITES].orEmpty() - host
                it.remove(nameKey(host))
            }
        }

        private fun presetsFrom(prefs: Preferences): List<DnsPreset> =
            BUILT_IN +
                prefs[KEY_CUSTOM]
                    .orEmpty()
                    .map { host -> DnsPreset(prefs[nameKey(host)] ?: host, host, builtIn = false) }
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

        companion object {
            private val KEY_CUSTOM = stringSetPreferencesKey("custom_hosts")
            private val KEY_TOGGLE_HOST = stringPreferencesKey("toggle_host")
            private val KEY_FAVORITES = stringSetPreferencesKey("favorite_hosts")
            private val KEY_CYCLE = booleanPreferencesKey("cycle_favorites")

            private fun nameKey(host: String) = stringPreferencesKey("custom_name:$host")

            private fun standard(
                name: String,
                host: String,
            ) = DnsPreset(name, host, builtIn = true, category = PresetCategory.STANDARD)

            private fun blocking(
                name: String,
                host: String,
            ) = DnsPreset(name, host, builtIn = true, category = PresetCategory.BLOCKING)

            private fun family(
                name: String,
                host: String,
            ) = DnsPreset(name, host, builtIn = true, category = PresetCategory.FAMILY)

            // The first entry is the default for a fresh install.
            val BUILT_IN =
                listOf(
                    standard("Cloudflare", "one.one.one.one"),
                    standard("Google", "dns.google"),
                    standard("Quad9", "dns.quad9.net"),
                    standard("Mullvad", "dns.mullvad.net"),
                    standard("Control D", "p0.freedns.controld.com"),
                    standard("AdGuard (unfiltered)", "unfiltered.adguard-dns.com"),
                    standard("DNS4EU", "unfiltered.joindns4.eu"),
                    standard("DNS.SB", "dot.sb"),
                    standard("OpenDNS", "dns.opendns.com"),
                    standard("Quad9 (ECS)", "dns11.quad9.net"),
                    blocking("Cloudflare (malware blocking)", "security.cloudflare-dns.com"),
                    blocking("AdGuard", "dns.adguard-dns.com"),
                    blocking("Mullvad (ad blocking)", "adblock.dns.mullvad.net"),
                    blocking("Control D (malware blocking)", "p1.freedns.controld.com"),
                    blocking("Control D (ads & tracking)", "p2.freedns.controld.com"),
                    blocking("DNS4EU (malware blocking)", "protective.joindns4.eu"),
                    blocking("DNS4EU (ad blocking)", "noads.joindns4.eu"),
                    blocking("CleanBrowsing Security", "security-filter-dns.cleanbrowsing.org"),
                    family("Cloudflare Family", "family.cloudflare-dns.com"),
                    family("AdGuard Family", "family.adguard-dns.com"),
                    family("CleanBrowsing Family", "family-filter-dns.cleanbrowsing.org"),
                    family("Mullvad Family", "family.dns.mullvad.net"),
                    family("Control D Family", "family.freedns.controld.com"),
                    family("DNS4EU Child", "child.joindns4.eu"),
                    family("DNS4EU Child (ad blocking)", "child-noads.joindns4.eu"),
                    family("CleanBrowsing Adult", "adult-filter-dns.cleanbrowsing.org"),
                    family("OpenDNS FamilyShield", "familyshield.opendns.com"),
                )
            val DEFAULT_HOST = BUILT_IN.first().host

            /** NextDNS gives every configuration its own DNS-over-TLS hostname. */
            fun nextDnsHost(id: String): String = "${id.trim().lowercase()}.dns.nextdns.io"

            private val NEXT_DNS_ID = Regex("^[A-Za-z0-9]{4,32}$")

            fun isValidNextDnsId(id: String): Boolean = NEXT_DNS_ID.matches(id.trim())
        }
    }
