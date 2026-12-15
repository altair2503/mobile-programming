package kbtu.hw2.bookshelf

import android.app.Application
import kbtu.hw2.bookshelf.data.AuthRepository
import kbtu.hw2.bookshelf.data.BookshelfRepository
import kbtu.hw2.bookshelf.data.local.BookshelfDatabase
import kbtu.hw2.bookshelf.data.remote.OpenLibraryApi
import kbtu.hw2.bookshelf.data.remote.backend.BackendApi
import kbtu.hw2.bookshelf.data.session.SessionStore
import kbtu.hw2.bookshelf.notifications.ReadingNotifications
import kbtu.hw2.bookshelf.work.ReadingReminderWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class BookshelfApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val sessionStore: SessionStore by lazy { SessionStore(this, appScope) }

    private val backendApi: BackendApi by lazy {
        BackendApi.create(BuildConfig.BACKEND_URL, sessionStore)
    }

    val authRepository: AuthRepository by lazy { AuthRepository(backendApi, sessionStore, repository) }

    /** Books, shelf and reviews: backend first, Room cache for offline access. */
    val repository: BookshelfRepository by lazy {
        BookshelfRepository(BookshelfDatabase.create(this), OpenLibraryApi.create(), backendApi, sessionStore)
    }

    override fun onCreate() {
        super.onCreate()
        ReadingNotifications.createChannel(this)
        ReadingReminderWorker.schedule(this)
    }
}
