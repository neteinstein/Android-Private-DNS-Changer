package org.neteinstein.privatednschanger.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * User settings for the "revert to Automatic when Private DNS stops working" feature.
 * Off by default; [periodFlow] is how long the failure must last before the app speaks up.
 */
@Singleton
class DnsFallbackSettings
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        val enabledFlow: Flow<Boolean> = context.dataStore.data.map { it[KEY_ENABLED] ?: false }

        val periodFlow: Flow<Int> =
            context.dataStore.data.map { (it[KEY_PERIOD] ?: DEFAULT_PERIOD_SECONDS).coerceIn(MIN_PERIOD_SECONDS, MAX_PERIOD_SECONDS) }

        suspend fun isEnabled(): Boolean = enabledFlow.first()

        suspend fun period(): Int = periodFlow.first()

        suspend fun setEnabled(enabled: Boolean) {
            context.dataStore.edit { it[KEY_ENABLED] = enabled }
        }

        suspend fun setPeriod(seconds: Int) {
            context.dataStore.edit { it[KEY_PERIOD] = seconds.coerceIn(MIN_PERIOD_SECONDS, MAX_PERIOD_SECONDS) }
        }

        companion object {
            private val KEY_ENABLED = booleanPreferencesKey("fallback_enabled")
            private val KEY_PERIOD = intPreferencesKey("fallback_period_seconds")

            const val DEFAULT_PERIOD_SECONDS = 30
            const val MIN_PERIOD_SECONDS = 5
            const val MAX_PERIOD_SECONDS = 600

            /** Choices offered in the UI, in seconds. */
            val PERIOD_OPTIONS = listOf(15, 30, 60, 300)
        }
    }
