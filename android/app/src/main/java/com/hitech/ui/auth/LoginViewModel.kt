package com.hitech.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hitech.data.repository.AuthRepository
import com.hitech.domain.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUi(
    val username: String = "",
    val password: String = "",
    val remember: Boolean = true,
    val loading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class LoginViewModel @Inject constructor(private val auth: AuthRepository) : ViewModel() {

    private val _ui = MutableStateFlow(LoginUi())
    val ui: StateFlow<LoginUi> = _ui.asStateFlow()

    fun onUsername(v: String) = _ui.update { it.copy(username = v, error = null) }
    fun onPassword(v: String) = _ui.update { it.copy(password = v, error = null) }
    fun onRemember(v: Boolean) = _ui.update { it.copy(remember = v) }

    fun login() {
        val s = _ui.value
        if (s.loading) return
        if (s.username.isBlank() || s.password.isEmpty()) {
            _ui.update { it.copy(error = "Enter your username and password") }
            return
        }
        _ui.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val r = auth.login(s.username, s.password, s.remember)) {
                // On success the session flow flips AppRoot to the right home screen.
                is Resource.Success -> _ui.update { it.copy(loading = false, password = "") }
                is Resource.Error -> _ui.update { it.copy(loading = false, error = r.message) }
            }
        }
    }
}
