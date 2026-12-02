package com.hitech.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hitech.data.repository.SchoolRepository
import com.hitech.domain.Resource
import com.hitech.ui.theme.B
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PickerUi(
    val classes: List<String> = emptyList(),
    val sections: List<String> = emptyList(),
    val cls: String? = null,
    val sec: String? = null,
    val loading: Boolean = true,
    val error: String? = null,
)

/** Remembers which class / section the teacher is working on within one screen. */
@HiltViewModel
class ClassPickerViewModel @Inject constructor(private val repo: SchoolRepository) : ViewModel() {
    private val _ui = MutableStateFlow(PickerUi())
    val ui: StateFlow<PickerUi> = _ui.asStateFlow()
    private var allowAll = false

    fun start(allowAllSections: Boolean) {
        allowAll = allowAllSections
        if (_ui.value.classes.isEmpty()) loadClasses()
    }

    fun loadClasses() {
        _ui.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val r = repo.classes()) {
                is Resource.Success -> {
                    _ui.update { it.copy(classes = r.data, loading = false) }
                    val first = _ui.value.cls ?: r.data.firstOrNull()
                    if (first != null) selectClass(first)
                }
                is Resource.Error -> _ui.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    fun selectClass(c: String) {
        _ui.update { it.copy(cls = c, sections = emptyList(), sec = null) }
        viewModelScope.launch {
            when (val r = repo.sections(c)) {
                is Resource.Success -> {
                    val secs = if (allowAll) listOf("ALL") + r.data else r.data
                    _ui.update { it.copy(sections = secs, sec = secs.firstOrNull()) }
                }
                is Resource.Error -> _ui.update { it.copy(error = r.message) }
            }
        }
    }

    fun selectSection(s: String) = _ui.update { it.copy(sec = s) }
}

@Composable
fun ClassPicker(
    modifier: Modifier = Modifier,
    allowAllSections: Boolean = false,
    sectionRow: Boolean = true,
    compact: Boolean = false,
    vm: ClassPickerViewModel,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(allowAllSections) { vm.start(allowAllSections) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            ui.loading -> BLabel("Loading classes…")
            ui.classes.isEmpty() -> BText("No students yet. Add students first to create classes.", color = B.c.muted)
            compact -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    items(ui.classes) { c -> BChip(c, ui.cls == c, { vm.selectClass(c) }, fill = B.c.blue) }
                    if (sectionRow && ui.sections.isNotEmpty()) {
                        item { BText("·", color = B.c.muted) }
                        items(ui.sections) { s -> BChip(s, ui.sec == s, { vm.selectSection(s) }, fill = B.c.pink) }
                    }
                }
            }
            else -> {
                BLabel("Class")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(end = 8.dp)) {
                    items(ui.classes) { c -> BChip(c, ui.cls == c, { vm.selectClass(c) }, fill = B.c.blue) }
                }
                if (sectionRow && ui.sections.isNotEmpty()) {
                    BLabel("Section", Modifier.padding(top = 2.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(end = 8.dp)) {
                        items(ui.sections) { s -> BChip(s, ui.sec == s, { vm.selectSection(s) }, fill = B.c.pink) }
                    }
                }
            }
        }
        ui.error?.let { BText(it, color = B.c.red) }
    }
}

@Composable
fun rememberPicker(): ClassPickerViewModel = hiltViewModel()
