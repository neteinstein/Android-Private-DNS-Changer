package org.neteinstein.privatednschanger.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class FallbackConfig(
    val enabled: Boolean = false,
    val periodSeconds: Int = DnsFallbackSettings.DEFAULT_PERIOD_SECONDS,
    val periodic: Boolean = false,
    val periodicMinutes: Int = DnsFallbackSettings.DEFAULT_PERIODIC_MINUTES,
)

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

        /** Also re-test the connection on a schedule, to catch a provider that dies while idle. */
        val periodicFlow: Flow<Boolean> = context.dataStore.data.map { it[KEY_PERIODIC] ?: false }

        val periodicMinutesFlow: Flow<Int> =
            context.dataStore.data.map {
                (it[KEY_PERIODIC_MINUTES] ?: DEFAULT_PERIODIC_MINUTES).coerceIn(MIN_PERIODIC_MINUTES, MAX_PERIODIC_MINUTES)
            }

        val configFlow: Flow<FallbackConfig> =
            combine(enabledFlow, periodFlow, periodicFlow, periodicMinutesFlow) { enabled, period, periodic, minutes ->
                FallbackConfig(enabled, period, periodic, minutes)
            }

        suspend fun isPeriodic(): Boolean = periodicFlow.first()

        suspend fun periodicMinutes(): Int = periodicMinutesFlow.first()

        suspend fun setPeriodic(periodic: Boolean) {
            context.dataStore.edit { it[KEY_PERIODIC] = periodic }
        }

        suspend fun setPeriodicMinutes(minutes: Int) {
            context.dataStore.edit { it[KEY_PERIODIC_MINUTES] = minutes.coerceIn(MIN_PERIODIC_MINUTES, MAX_PERIODIC_MINUTES) }
        }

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
            private val KEY_PERIODIC = booleanPreferencesKey("fallback_periodic")
            private val KEY_PERIODIC_MINUTES = intPreferencesKey("fallback_periodic_minutes")

            const val DEFAULT_PERIOD_SECONDS = 30
            const val MIN_PERIOD_SECONDS = 5
            const val MAX_PERIOD_SECONDS = 600

            const val DEFAULT_PERIODIC_MINUTES = 30

            // WorkManager does not run periodic work more often than every 15 minutes.
            const val MIN_PERIODIC_MINUTES = 15
            const val MAX_PERIODIC_MINUTES = 240

            /** Periodic check intervals offered in the UI, in minutes. */
            val PERIODIC_OPTIONS = listOf(15, 30, 60)

            /** Choices offered in the UI, in seconds. */
            val PERIOD_OPTIONS = listOf(15, 30, 60, 300)
        }
    }
