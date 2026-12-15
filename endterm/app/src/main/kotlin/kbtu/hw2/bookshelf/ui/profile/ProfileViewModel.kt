package kbtu.hw2.bookshelf.ui.profile

import androidx.lifecycle.viewModelScope
import kbtu.hw2.bookshelf.data.AuthRepository
import kbtu.hw2.bookshelf.domain.BusinessRuleException
import kbtu.hw2.bookshelf.domain.Profile
import kbtu.hw2.bookshelf.domain.ReadingPolicy
import kbtu.hw2.bookshelf.ui.common.EventfulViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ProfileUiState {
    data object Loading : ProfileUiState
    data class Ready(val profile: Profile) : ProfileUiState
    data class Failed(val message: String) : ProfileUiState
}

class ProfileViewModel(private val repository: AuthRepository) : EventfulViewModel() {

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

    fun setReadingGoal(goal: Int) = perform {
        if (goal !in ReadingPolicy.MIN_GOAL..ReadingPolicy.MAX_GOAL) {
            throw BusinessRuleException("Goal must be between ${ReadingPolicy.MIN_GOAL} and ${ReadingPolicy.MAX_GOAL} books.")
        }
        val profile = repository.setReadingGoal(goal)
        _state.value = ProfileUiState.Ready(profile)
        "Reading goal set to $goal books."
    }

    fun signOut() {
        viewModelScope.launch { repository.signOut() }
    }}
