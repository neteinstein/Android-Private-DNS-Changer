package org.neteinstein.privatednschanger.rules

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.neteinstein.privatednschanger.data.dataStore
import javax.inject.Inject
import javax.inject.Singleton

/** What a rule does to Private DNS while its network is in use. */
enum class RuleAction {
    /** No rule: use your provider. */
    NONE,
    OFF,
    AUTOMATIC,
}

enum class NetworkKind {
    WIFI,
    CELLULAR,
    ETHERNET,
    OTHER,
    NONE,
}

/** The bits of the current default network that rules can match on. */
data class NetworkSnapshot(
    val kind: NetworkKind,
    val vpn: Boolean = false,
) {
    /** Identifies "the same network" so that rules only act when you actually move. */
    val key: String get() = listOfNotNull(kind.name, "vpn".takeIf { vpn }).joinToString(":")
}

data class NetworkRules(
    val enabled: Boolean = false,
    val wifi: RuleAction = RuleAction.NONE,
    val cellular: RuleAction = RuleAction.NONE,
    val vpn: RuleAction = RuleAction.NONE,
)

/**
 * "VPN active" wins over the network type underneath it. Rules match the type only, never the Wi-Fi
 * network's name: Android hides that from apps without (background) location access.
 */
fun ruleFor(
    rules: NetworkRules,
    network: NetworkSnapshot,
): RuleAction {
    if (!rules.enabled || network.kind == NetworkKind.NONE) return RuleAction.NONE
    if (network.vpn && rules.vpn != RuleAction.NONE) return rules.vpn
    return when (network.kind) {
        NetworkKind.WIFI -> rules.wifi
        NetworkKind.CELLULAR -> rules.cellular
        else -> RuleAction.NONE
    }
}

@Singleton
class NetworkRulesSettings
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        val rulesFlow: Flow<NetworkRules> =
            context.dataStore.data.map { prefs ->
                NetworkRules(
                    enabled = prefs[KEY_ENABLED] ?: false,
                    wifi = prefs[KEY_WIFI].toAction(),
                    cellular = prefs[KEY_CELLULAR].toAction(),
                    vpn = prefs[KEY_VPN].toAction(),
                )
            }

        suspend fun rules(): NetworkRules = rulesFlow.first()

        suspend fun setEnabled(enabled: Boolean) = edit { it[KEY_ENABLED] = enabled }

        suspend fun setWifi(action: RuleAction) = edit { it[KEY_WIFI] = action.name }

        suspend fun setCellular(action: RuleAction) = edit { it[KEY_CELLULAR] = action.name }

        suspend fun setVpn(action: RuleAction) = edit { it[KEY_VPN] = action.name }

        /** The network the rules last acted on; see [NetworkSnapshot.key]. */
        suspend fun lastKey(): String? = context.dataStore.data.first()[KEY_LAST]

        suspend fun setLastKey(key: String?) = edit { if (key == null) it.remove(KEY_LAST) else it[KEY_LAST] = key }

        /** True while a rule, not the user, decided the current mode. */
        suspend fun overrideActive(): Boolean = context.dataStore.data.first()[KEY_OVERRIDE] ?: false

        suspend fun setOverrideActive(active: Boolean) = edit { it[KEY_OVERRIDE] = active }

        private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
            context.dataStore.edit { block(it) }
        }

        private fun String?.toAction(): RuleAction = RuleAction.entries.firstOrNull { it.name == this } ?: RuleAction.NONE

        companion object {
            private val KEY_ENABLED = booleanPreferencesKey("rules_enabled")
            private val KEY_WIFI = stringPreferencesKey("rule_wifi")
            private val KEY_CELLULAR = stringPreferencesKey("rule_cellular")
            private val KEY_VPN = stringPreferencesKey("rule_vpn")
            private val KEY_LAST = stringPreferencesKey("rules_last_network")
            private val KEY_OVERRIDE = booleanPreferencesKey("rules_override_active")
        }
    }
