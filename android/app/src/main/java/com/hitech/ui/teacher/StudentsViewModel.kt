package com.hitech.ui.teacher

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hitech.data.remote.UserDto
import com.hitech.data.repository.StudentRepository
import com.hitech.domain.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudentsUi(
    val items: List<UserDto> = emptyList(),
    val total: Int = 0,
    val search: String = "",
    val classFilter: String? = null,
    val classes: List<String> = emptyList(),
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val page: Int = 1,
)

@HiltViewModel
class StudentsViewModel @Inject constructor(private val repo: StudentRepository) : ViewModel() {

    private val _ui = MutableStateFlow(StudentsUi())
    val ui: StateFlow<StudentsUi> = _ui.asStateFlow()
    private var job: Job? = null

    fun onSearch(q: String) {
        _ui.update { it.copy(search = q) }
        job?.cancel()
        job = viewModelScope.launch {
            delay(350) // debounce typing
            fetch(reset = true)
        }
    }

    fun onClassFilter(c: String?) {
        _ui.update { it.copy(classFilter = c) }
        refresh()
    }

    fun refresh() {
        job?.cancel()
        job = viewModelScope.launch {
            fetch(reset = true)
            when (val r = repo.classes()) {
                is Resource.Success -> _ui.update { it.copy(classes = r.data) }
                is Resource.Error -> Unit
            }
        }
    }

    fun loadMore() {
        val s = _ui.value
        if (s.loading || s.loadingMore || s.items.size >= s.total) return
        job = viewModelScope.launch { fetch(reset = false) }
    }

    private suspend fun fetch(reset: Boolean) {
        val s = _ui.value
        val page = if (reset) 1 else s.page + 1
        // Only show the full-screen spinner on the first load; later refreshes keep the list visible
        _ui.update { if (reset) it.copy(loading = it.items.isEmpty(), error = null) else it.copy(loadingMore = true) }
        when (val r = repo.list(s.search, s.classFilter, page)) {
            is Resource.Success -> _ui.update {
                it.copy(
                    items = if (reset) r.data.items else it.items + r.data.items,
                    total = r.data.total,
                    page = page,
                    loading = false,
                    loadingMore = false,
                )
            }
            is Resource.Error -> _ui.update { it.copy(loading = false, loadingMore = false, error = r.message) }
        }
    }
}
