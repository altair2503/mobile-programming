package kbtu.hw2.bookshelf.data.session

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kbtu.hw2.bookshelf.domain.CurrentUser
import kbtu.hw2.bookshelf.domain.Session
import kbtu.hw2.bookshelf.domain.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val Context.sessionDataStore by preferencesDataStore(name = "session")

/** Keeps the auth token and user info on disk, so the session survives app restarts. */
class SessionStore(context: Context, private val scope: CoroutineScope) {

    private val dataStore = context.applicationContext.sessionDataStore

    private object Keys {
        val TOKEN = stringPreferencesKey("token")
        val USER_ID = longPreferencesKey("user_id")
        val EMAIL = stringPreferencesKey("email")
        val NAME = stringPreferencesKey("name")
    }

    /** Read by the HTTP interceptor on every request; kept in sync with [state]. */
    @Volatile
    var currentToken: String? = null
        private set

    /** Starts as Loading while the saved session is read from disk. */
    val state: StateFlow<SessionState> = dataStore.data
        .map { prefs -> prefs.toSession()?.let { SessionState.SignedIn(it) } ?: SessionState.Guest }
        .stateIn(scope, SharingStarted.Eagerly, SessionState.Loading)

    init {
        scope.launch {
            state.collect { value ->
                currentToken = (value as? SessionState.SignedIn)?.session?.token
            }
        }
    }

    suspend fun save(session: Session) {
        dataStore.edit { prefs ->
            prefs[Keys.TOKEN] = session.token
            prefs[Keys.USER_ID] = session.user.id
            prefs[Keys.EMAIL] = session.user.email
            prefs[Keys.NAME] = session.user.name
        }
    }

    suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    /** Called by the HTTP layer when the server rejects the stored token. */
    fun onSessionExpired() {
        scope.launch { clear() }
    }

    private fun Preferences.toSession(): Session? {
        val token = this[Keys.TOKEN] ?: return null
        val userId = this[Keys.USER_ID] ?: return null
        return Session(
            token = token,
            user = CurrentUser(userId, this[Keys.EMAIL].orEmpty(), this[Keys.NAME].orEmpty()),
        )
    }
}
