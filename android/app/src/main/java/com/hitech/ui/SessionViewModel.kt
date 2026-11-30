package com.hitech.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hitech.data.local.TokenStore
import com.hitech.data.repository.AuthRepository
import com.hitech.domain.model.Session
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface SessionState {
    data object Loading : SessionState
    data object LoggedOut : SessionState
    data class LoggedIn(val session: Session) : SessionState
}

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val store: TokenStore,
    private val auth: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<SessionState>(SessionState.Loading)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            store.clearIfNotRemembered() // "Remember me" unchecked => fresh login after app restart
            store.session.collect { s ->
                _state.value = if (s == null) SessionState.LoggedOut else SessionState.LoggedIn(s)
            }
        }
    }

    fun logout() {
        viewModelScope.launch { auth.logout() }
    }
}
