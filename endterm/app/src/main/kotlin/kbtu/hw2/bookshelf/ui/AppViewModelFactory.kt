package kbtu.hw2.bookshelf.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kbtu.hw2.bookshelf.BookshelfApplication
import kbtu.hw2.bookshelf.data.AuthRepository
import kbtu.hw2.bookshelf.data.BookshelfRepository
import kbtu.hw2.bookshelf.ui.auth.AuthViewModel
import kbtu.hw2.bookshelf.ui.browse.BrowseViewModel
import kbtu.hw2.bookshelf.ui.detail.BookDetailViewModel
import kbtu.hw2.bookshelf.ui.discover.DiscoverViewModel
import kbtu.hw2.bookshelf.ui.form.BookFormViewModel
import kbtu.hw2.bookshelf.ui.profile.ProfileViewModel
import kbtu.hw2.bookshelf.ui.session.SessionViewModel
import kbtu.hw2.bookshelf.ui.shelf.ShelfViewModel

object AppViewModelFactory {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer { BrowseViewModel(repository(), createSavedStateHandle()) }
        initializer { BookDetailViewModel(repository(), authRepository(), createSavedStateHandle(), app()) }
        initializer { BookFormViewModel(repository(), createSavedStateHandle()) }
        initializer { DiscoverViewModel(repository(), createSavedStateHandle()) }
        initializer { ShelfViewModel(repository(), createSavedStateHandle()) }
        initializer { AuthViewModel(authRepository()) }
        initializer { ProfileViewModel(authRepository()) }
        initializer { SessionViewModel(authRepository()) }
    }
}

private fun CreationExtras.app(): BookshelfApplication =
    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as BookshelfApplication

private fun CreationExtras.repository(): BookshelfRepository = app().repository

private fun CreationExtras.authRepository(): AuthRepository = app().authRepository
