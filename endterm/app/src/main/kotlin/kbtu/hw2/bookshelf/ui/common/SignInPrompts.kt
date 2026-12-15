package kbtu.hw2.bookshelf.ui.common

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * App-wide request to open the sign-in screen. Raised when a guest tries a restricted action;
 * the navigation graph collects it and opens sign-in.
 */
object SignInPrompts {
    private val _requests = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val requests = _requests.asSharedFlow()

    fun request() {
        _requests.tryEmit(Unit)
    }
}
