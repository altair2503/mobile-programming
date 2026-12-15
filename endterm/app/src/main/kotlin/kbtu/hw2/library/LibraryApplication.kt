package kbtu.hw2.library

import android.app.Application
import kbtu.hw2.library.data.AuthRepository
import kbtu.hw2.library.data.LibraryRepository
import kbtu.hw2.library.data.local.LibraryDatabase
import kbtu.hw2.library.data.remote.OpenLibraryApi
import kbtu.hw2.library.data.remote.backend.BackendApi
import kbtu.hw2.library.data.session.SessionStore
import kbtu.hw2.library.notifications.LoanNotifications
import kbtu.hw2.library.work.LoanReminderWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class LibraryApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val sessionStore: SessionStore by lazy { SessionStore(this, appScope) }

    private val backendApi: BackendApi by lazy {
        BackendApi.create(BuildConfig.BACKEND_URL, sessionStore)
    }

    val authRepository: AuthRepository by lazy { AuthRepository(backendApi, sessionStore) }

    /** Catalog and loans: backend first, Room cache for offline access. */
    val repository: LibraryRepository by lazy {
        LibraryRepository(LibraryDatabase.create(this), OpenLibraryApi.create(), backendApi, sessionStore)
    }

    override fun onCreate() {
        super.onCreate()
        LoanNotifications.createChannel(this)
        LoanReminderWorker.schedule(this)
    }
}
