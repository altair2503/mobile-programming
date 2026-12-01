package kbtu.hw2.library

import android.app.Application
import kbtu.hw2.library.data.LibraryRepository
import kbtu.hw2.library.data.local.LibraryDatabase
import kbtu.hw2.library.data.remote.OpenLibraryApi

class LibraryApplication : Application() {
    /** Application-scoped dependency shared by all ViewModels. */
    val repository: LibraryRepository by lazy {
        LibraryRepository(LibraryDatabase.create(this), OpenLibraryApi.create())
    }
}
