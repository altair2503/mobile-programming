package kbtu.hw2.bookshelf.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kbtu.hw2.bookshelf.data.AuthRepository
import kbtu.hw2.bookshelf.domain.BusinessRuleException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthMode { SIGN_IN, SIGN_UP }

data class AuthFormState(
    val mode: AuthMode = AuthMode.SIGN_IN,
    val email: String = "",
    val password: String = "",
    val name: String = "",
    val emailError: String? = null,
    val passwordError: String? = null,
    val nameError: String? = null,
    val serverError: String? = null,
    val isSubmitting: Boolean = false,
    val signedIn: Boolean = false,
)

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _state = MutableStateFlow(AuthFormState())
    val state: StateFlow<AuthFormState> = _state.asStateFlow()

    fun onEmailChange(value: String) {
        _state.update { it.copy(email = value, emailError = null, serverError = null) }
    }

    fun onPasswordChange(value: String) {
        _state.update { it.copy(password = value, passwordError = null, serverError = null) }
    }

    fun onNameChange(value: String) {
        _state.update { it.copy(name = value, nameError = null, serverError = null) }
    }

    fun toggleMode() {
        _state.update {
            it.copy(
                mode = if (it.mode == AuthMode.SIGN_IN) AuthMode.SIGN_UP else AuthMode.SIGN_IN,
                emailError = null,
                passwordError = null,
                nameError = null,
                serverError = null,
            )
        }
    }

    fun submit() {
        val form = _state.value
        val errors = AuthValidator.validate(form.mode, form.email, form.password, form.name)
        if (errors.hasAny) {
            _state.update {
                it.copy(emailError = errors.email, passwordError = errors.password, nameError = errors.name)
            }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSubmitting = true, serverError = null) }
            try {
                if (form.mode == AuthMode.SIGN_UP) {
                    repository.signUp(form.email.trim(), form.password, form.name.trim())
                } else {
                    repository.signIn(form.email.trim(), form.password)
                }
                _state.update { it.copy(isSubmitting = false, signedIn = true) }
            } catch (e: BusinessRuleException) {
                _state.update { it.copy(isSubmitting = false, serverError = e.message) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(isSubmitting = false, serverError = "Unexpected error: ${e.message}") }
            }
        }
    }
}

data class AuthErrors(val email: String?, val password: String?, val name: String?) {
    val hasAny: Boolean
        get() = email != null || password != null || name != null
}

/** Pure validation rules, mirrored by the backend. */
object AuthValidator {
    private val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    fun validate(mode: AuthMode, email: String, password: String, name: String): AuthErrors {
        val trimmedEmail = email.trim()
        return AuthErrors(
            email = when {
                trimmedEmail.isEmpty() -> "Email is required"
                !EMAIL_REGEX.matches(trimmedEmail) -> "Enter a valid email"
                else -> null
            },
            password = when {
                password.isEmpty() -> "Password is required"
                mode == AuthMode.SIGN_UP && password.length !in 6..72 -> "Password must be 6-72 characters"
                else -> null
            },
            name = if (mode == AuthMode.SIGN_UP && name.isBlank()) "Name is required" else null,
        )
    }
}
