package kbtu.hw2.bookshelf.data.remote.backend

import com.google.gson.Gson
import kbtu.hw2.bookshelf.domain.AuthRequiredException
import kbtu.hw2.bookshelf.domain.BusinessRuleException
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

private val gson = Gson()

/**
 * Runs a backend request. Failures become [BusinessRuleException] (or [AuthRequiredException]
 * for a missing or expired session) with a message that the UI can show as-is.
 */
suspend fun <T> backendCall(block: suspend () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: IOException) {
    throw BusinessRuleException("No internet connection. Check the network and try again.")
} catch (e: HttpException) {
    throw e.toBackendException()
}

private fun HttpException.toBackendException(): BusinessRuleException {
    val serverMessage = response()?.errorBody()?.string()?.let { body ->
        runCatching { gson.fromJson(body, ErrorDto::class.java).error }.getOrNull()
    }
    return when {
        serverMessage != null -> BusinessRuleException(serverMessage)
        code() == 401 -> AuthRequiredException()
        else -> BusinessRuleException("Server error (${code()}). Please try again later.")
    }
}
