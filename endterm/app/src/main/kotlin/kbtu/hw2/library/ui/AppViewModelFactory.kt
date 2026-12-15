package kbtu.hw2.library.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kbtu.hw2.library.LibraryApplication
import kbtu.hw2.library.data.AuthRepository
import kbtu.hw2.library.data.LibraryRepository
import kbtu.hw2.library.ui.auth.AuthViewModel
import kbtu.hw2.library.ui.detail.BookDetailViewModel
import kbtu.hw2.library.ui.discover.DiscoverViewModel
import kbtu.hw2.library.ui.form.BookFormViewModel
import kbtu.hw2.library.ui.library.LibraryViewModel
import kbtu.hw2.library.ui.loans.LoansViewModel
import kbtu.hw2.library.ui.profile.ProfileViewModel
import kbtu.hw2.library.ui.session.SessionViewModel

object AppViewModelFactory {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer { LibraryViewModel(repository(), createSavedStateHandle()) }
        initializer { BookDetailViewModel(repository(), createSavedStateHandle()) }
        initializer { BookFormViewModel(repository(), createSavedStateHandle()) }
        initializer { DiscoverViewModel(repository(), createSavedStateHandle()) }
        initializer { LoansViewModel(repository(), createSavedStateHandle()) }
        initializer { AuthViewModel(authRepository()) }
        initializer { ProfileViewModel(authRepository()) }
        initializer { SessionViewModel(authRepository()) }
    }
}

private fun CreationExtras.app(): LibraryApplication =
    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as LibraryApplication

private fun CreationExtras.repository(): LibraryRepository = app().repository

private fun CreationExtras.authRepository(): AuthRepository = app().authRepository
