package org.neteinstein.privatednschanger.pause

import android.app.NotificationManager
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.neteinstein.privatednschanger.data.dataStore
import javax.inject.Inject
import javax.inject.Singleton

/** A running "Private DNS off for a while": when it ends and which provider comes back. */
data class PauseState(
    val untilMillis: Long,
    val restoreHost: String,
)

/** Persists the current pause, so it survives the app being killed. */
@Singleton
class PauseStore
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        val stateFlow: Flow<PauseState?> =
            context.dataStore.data.map { prefs ->
                val until = prefs[KEY_UNTIL] ?: return@map null
                val host = prefs[KEY_HOST] ?: return@map null
                PauseState(until, host)
            }

        suspend fun current(): PauseState? = stateFlow.first()

        suspend fun set(state: PauseState) {
            context.dataStore.edit {
                it[KEY_UNTIL] = state.untilMillis
                it[KEY_HOST] = state.restoreHost
            }
        }

        suspend fun clear() {
            context.dataStore.edit {
                it.remove(KEY_UNTIL)
                it.remove(KEY_HOST)
            }
        }

        /** Ends a pause without restoring anything: the user changed Private DNS themselves. */
        suspend fun cancel() {
            if (current() == null) return
            clear()
            runCatching { WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME) }
            context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
        }

        companion object {
            private val KEY_UNTIL = longPreferencesKey("pause_until")
            private val KEY_HOST = stringPreferencesKey("pause_restore_host")
            const val WORK_NAME = "pause_resume"
            const val NOTIFICATION_ID = 2
        }
    }
