package kbtu.hw2.library.ui.session

import androidx.lifecycle.ViewModel
import kbtu.hw2.library.data.AuthRepository
import kbtu.hw2.library.domain.SessionState
import kotlinx.coroutines.flow.StateFlow

/** Exposes the app-wide role (Loading / Guest / SignedIn) to the navigation graph. */
class SessionViewModel(repository: AuthRepository) : ViewModel() {
    val state: StateFlow<SessionState> = repository.state
}
