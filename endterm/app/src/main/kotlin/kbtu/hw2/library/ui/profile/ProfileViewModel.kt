package kbtu.hw2.library.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kbtu.hw2.library.data.AuthRepository
import kbtu.hw2.library.domain.BusinessRuleException
import kbtu.hw2.library.domain.Profile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ProfileUiState {
    data object Loading : ProfileUiState
    data class Ready(val profile: Profile) : ProfileUiState
    data class Failed(val message: String) : ProfileUiState
}

class ProfileViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _state = MutableStateFlow<ProfileUiState>(ProfileUiState.Loading)
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    init {
        // The ViewModel lives with the screen, so each visit fetches fresh data.
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = ProfileUiState.Loading
            _state.value = try {
                ProfileUiState.Ready(repository.loadProfile())
            } catch (e: BusinessRuleException) {
                ProfileUiState.Failed(e.message ?: "Failed to load profile.")
            } catch (e: Exception) {
                ProfileUiState.Failed("Unexpected error: ${e.message}")
            }
        }
    }

    fun signOut() {
        viewModelScope.launch { repository.signOut() }
    }
}
