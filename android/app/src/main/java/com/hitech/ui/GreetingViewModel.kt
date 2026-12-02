package com.hitech.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hitech.data.local.ThemeStore
import com.hitech.utils.Dates
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Decides whether the welcome banner shows: once per day per user. */
@HiltViewModel
class GreetingViewModel @Inject constructor(private val store: ThemeStore) : ViewModel() {
    private val _show = MutableStateFlow(false)
    val show: StateFlow<Boolean> = _show.asStateFlow()

    fun check(userId: String) {
        viewModelScope.launch {
            val key = "${Dates.today()}|$userId"
            if (store.lastGreeted.first() != key) {
                store.markGreeted(key)
                _show.value = true
            }
        }
    }

    fun dismiss() { _show.value = false }
}
