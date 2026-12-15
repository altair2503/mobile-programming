package kbtu.hw2.bookshelf.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kbtu.hw2.bookshelf.domain.AuthRequiredException
import kbtu.hw2.bookshelf.domain.BusinessRuleException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Base ViewModel: runs user actions and reports the result as a [UiEvent]. */
abstract class EventfulViewModel : ViewModel() {

    private val channel = Channel<UiEvent>(Channel.BUFFERED)
    val events: Flow<UiEvent> = channel.receiveAsFlow()

    protected suspend fun emit(event: UiEvent) {
        channel.send(event)
    }

    /**
     * Runs [block]; its returned text (or the error) is shown as feedback.
     * A guest hitting a restricted action opens the sign-in screen.
     */
    protected fun perform(block: suspend () -> String) {
        viewModelScope.launch {
            val message = try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: AuthRequiredException) {
                SignInPrompts.request()
                e.message ?: "Please sign in."
            } catch (e: BusinessRuleException) {
                e.message ?: "Action failed."
            } catch (e: Exception) {
                "Unexpected error: ${e.message}"
            }
            emit(UiEvent.Message(message))
        }
    }

    /**
     * Runs a background sync, publishing its loading and error state to [status].
     * On failure the screen keeps showing cached data, and [savedNotice] explains that.
     */
    protected fun runSync(
        status: MutableStateFlow<SyncStatus>,
        savedNotice: String,
        block: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            status.value = SyncStatus(isLoading = true)
            try {
                block()
                status.value = SyncStatus()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val reason = e.message ?: "Sync failed."
                status.value = SyncStatus(error = reason)
                emit(UiEvent.Message("$savedNotice $reason"))
            }
        }
    }
}
