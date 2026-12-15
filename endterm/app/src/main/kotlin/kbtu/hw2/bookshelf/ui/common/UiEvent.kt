package kbtu.hw2.bookshelf.ui.common

/** One-off events from ViewModels (snackbar messages, navigation). */
sealed interface UiEvent {
    data class Message(val text: String) : UiEvent
    data object NavigateBack : UiEvent
}
