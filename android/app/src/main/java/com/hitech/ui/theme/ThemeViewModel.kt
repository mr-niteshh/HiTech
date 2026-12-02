package com.hitech.ui.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hitech.data.local.ThemeStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ThemeViewModel @Inject constructor(private val store: ThemeStore) : ViewModel() {
    val theme: StateFlow<String> = store.theme.stateIn(viewModelScope, SharingStarted.Eagerly, "classic")
    fun set(id: String) { viewModelScope.launch { store.set(id) } }
}
