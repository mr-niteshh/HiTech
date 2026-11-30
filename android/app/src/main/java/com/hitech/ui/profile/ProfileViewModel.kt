package com.hitech.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hitech.data.remote.UserDto
import com.hitech.data.repository.AuthRepository
import com.hitech.domain.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUi(
    val user: UserDto? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val saving: Boolean = false,
    val formError: String? = null,
    val success: String? = null,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(private val auth: AuthRepository) : ViewModel() {

    private val _ui = MutableStateFlow(ProfileUi())
    val ui: StateFlow<ProfileUi> = _ui.asStateFlow()

    init { load() }

    fun load() {
        _ui.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val r = auth.me()) {
                is Resource.Success -> _ui.update { it.copy(user = r.data, loading = false) }
                is Resource.Error -> _ui.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    /** [onDone] runs after success so the screen can clear its fields. */
    fun changePassword(old: String, new: String, confirm: String, onDone: () -> Unit) {
        when {
            old.isEmpty() || new.isEmpty() -> return fail("Fill in all fields")
            new != confirm -> return fail("New passwords do not match")
            new.length < 6 -> return fail("New password must be at least 6 characters")
        }
        _ui.update { it.copy(saving = true, formError = null, success = null) }
        viewModelScope.launch {
            when (val r = auth.changePassword(old, new)) {
                is Resource.Success -> {
                    _ui.update { it.copy(saving = false, success = "Password changed") }
                    onDone()
                }
                is Resource.Error -> _ui.update { it.copy(saving = false, formError = r.message) }
            }
        }
    }

    private fun fail(msg: String) = _ui.update { it.copy(formError = msg, success = null) }
}
