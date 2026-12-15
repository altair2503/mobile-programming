package kbtu.hw2.bookshelf.ui.session

import androidx.lifecycle.ViewModel
import kbtu.hw2.bookshelf.data.AuthRepository
import kbtu.hw2.bookshelf.domain.SessionState
import kotlinx.coroutines.flow.StateFlow

/** Exposes the app-wide role (Loading / Guest / SignedIn) to the navigation graph. */
class SessionViewModel(repository: AuthRepository) : ViewModel() {
    val state: StateFlow<SessionState> = repository.state
}
