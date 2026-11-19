package org.neteinstein.privatednschanger.automation

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.neteinstein.privatednschanger.data.dataStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Who may change Private DNS from outside the app. Automation apps (Tasker, MacroDroid, …) need the
 * switch on and must send the token; launcher shortcuts carry their own internal token. Without
 * the tokens any installed app could switch your DNS.
 */
@Singleton
class ControlSettings
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        val automationEnabledFlow: Flow<Boolean> = context.dataStore.data.map { it[KEY_AUTOMATION] ?: false }

        /** Null until automation is first switched on. */
        val automationTokenFlow: Flow<String?> = context.dataStore.data.map { it[KEY_AUTOMATION_TOKEN] }

        suspend fun setAutomationEnabled(enabled: Boolean) {
            context.dataStore.edit {
                it[KEY_AUTOMATION] = enabled
                if (enabled && it[KEY_AUTOMATION_TOKEN] == null) it[KEY_AUTOMATION_TOKEN] = newToken()
            }
        }

        /** Invalidates the token every automation app was given. */
        suspend fun regenerateAutomationToken() {
            context.dataStore.edit { it[KEY_AUTOMATION_TOKEN] = newToken() }
        }

        suspend fun isAutomationAllowed(token: String?): Boolean {
            val prefs = context.dataStore.data.first()
            return prefs[KEY_AUTOMATION] == true && matches(prefs[KEY_AUTOMATION_TOKEN], token)
        }

        suspend fun shortcutToken(): String {
            context.dataStore.data
                .first()[KEY_SHORTCUT_TOKEN]
                ?.let { return it }
            var token = ""
            context.dataStore.edit {
                token = it[KEY_SHORTCUT_TOKEN] ?: newToken().also { new -> it[KEY_SHORTCUT_TOKEN] = new }
            }
            return token
        }

        suspend fun isShortcutAllowed(token: String?): Boolean = matches(context.dataStore.data.first()[KEY_SHORTCUT_TOKEN], token)

        companion object {
            private val KEY_AUTOMATION = booleanPreferencesKey("automation_enabled")
            private val KEY_AUTOMATION_TOKEN = stringPreferencesKey("automation_token")
            private val KEY_SHORTCUT_TOKEN = stringPreferencesKey("shortcut_token")

            private fun newToken(): String {
                val bytes = ByteArray(18).also { SecureRandom().nextBytes(it) }
                return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            }

            /** Constant-time, so the token can't be guessed a character at a time. */
            internal fun matches(
                expected: String?,
                actual: String?,
            ): Boolean {
                if (expected.isNullOrEmpty() || actual == null) return false
                return MessageDigest.isEqual(expected.toByteArray(), actual.toByteArray())
            }
        }
    }
