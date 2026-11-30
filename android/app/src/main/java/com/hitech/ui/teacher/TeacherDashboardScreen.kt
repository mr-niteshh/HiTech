package com.hitech.ui.teacher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hitech.data.repository.StudentRepository
import com.hitech.data.repository.TeacherRepository
import com.hitech.domain.Resource
import com.hitech.ui.common.HiTechTopBar
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DashboardUi(val students: Int? = null, val teachers: Int? = null, val error: String? = null)

@HiltViewModel
class TeacherDashboardViewModel @Inject constructor(
    private val students: StudentRepository,
    private val teachers: TeacherRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(DashboardUi())
    val ui: StateFlow<DashboardUi> = _ui.asStateFlow()

    fun load() {
        viewModelScope.launch {
            when (val r = students.list(null, null, page = 1, pageSize = 1)) {
                is Resource.Success -> _ui.update { it.copy(students = r.data.total, error = null) }
                is Resource.Error -> _ui.update { it.copy(error = r.message) }
            }
        }
        viewModelScope.launch {
            when (val r = teachers.list()) {
                is Resource.Success -> _ui.update { it.copy(teachers = r.data.size) }
                is Resource.Error -> Unit
            }
        }
    }
}

@Composable
fun TeacherDashboardScreen(
    name: String,
    onAddStudent: () -> Unit,
    vm: TeacherDashboardViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.load() }

    Scaffold(topBar = { HiTechTopBar("Dashboard") }) { padding ->
        Column(Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Welcome, $name", style = MaterialTheme.typography.headlineSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Students", ui.students?.toString() ?: "–", Modifier.weight(1f))
                StatCard("Teachers", ui.teachers?.toString() ?: "–", Modifier.weight(1f))
            }
            ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = onAddStudent, modifier = Modifier.fillMaxWidth()) { Text("Add student") }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Coming in next phases", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Attendance %, pending homework and latest notices will show here.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(16.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
