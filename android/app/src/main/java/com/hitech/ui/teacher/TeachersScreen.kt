package com.hitech.ui.teacher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hitech.data.remote.UserDto
import com.hitech.data.repository.TeacherRepository
import com.hitech.domain.Resource
import com.hitech.ui.common.ConfirmDialog
import com.hitech.ui.common.EmptyBox
import com.hitech.ui.common.ErrorBox
import com.hitech.ui.common.HiTechTopBar
import com.hitech.ui.common.LoadingBox
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TeachersUi(
    val items: List<UserDto> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    val message: String? = null,
    val dialogError: String? = null,
    val saving: Boolean = false,
    val created: Boolean = false,
)

@HiltViewModel
class TeachersViewModel @Inject constructor(private val repo: TeacherRepository) : ViewModel() {
    private val _ui = MutableStateFlow(TeachersUi())
    val ui: StateFlow<TeachersUi> = _ui.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            when (val r = repo.list()) {
                is Resource.Success -> _ui.update { it.copy(items = r.data, loading = false, error = null) }
                is Resource.Error -> _ui.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    fun create(name: String, username: String, password: String) {
        if (name.isBlank() || username.isBlank() || password.isEmpty()) {
            _ui.update { it.copy(dialogError = "Fill in all fields") }
            return
        }
        _ui.update { it.copy(saving = true, dialogError = null) }
        viewModelScope.launch {
            when (val r = repo.create(name.trim(), username.trim(), password)) {
                is Resource.Success -> {
                    _ui.update { it.copy(saving = false, created = true, message = "Teacher added") }
                    load()
                }
                is Resource.Error -> _ui.update { it.copy(saving = false, dialogError = r.message) }
            }
        }
    }

    fun setActive(t: UserDto, active: Boolean) {
        viewModelScope.launch {
            when (val r = repo.setActive(t.id, active)) {
                is Resource.Success -> load()
                is Resource.Error -> _ui.update { it.copy(message = r.message) }
            }
        }
    }

    fun delete(t: UserDto) {
        viewModelScope.launch {
            when (val r = repo.delete(t.id)) {
                is Resource.Success -> { _ui.update { it.copy(message = "Teacher removed") }; load() }
                is Resource.Error -> _ui.update { it.copy(message = r.message) }
            }
        }
    }

    fun consumeMessage() = _ui.update { it.copy(message = null) }
    fun resetDialog() = _ui.update { it.copy(created = false, dialogError = null) }
}

@Composable
fun TeachersScreen(currentUserId: String, vm: TeachersViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var showAdd by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<UserDto?>(null) }

    LaunchedEffect(ui.message) { ui.message?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }
    LaunchedEffect(ui.created) { if (ui.created) { showAdd = false; vm.resetDialog() } }

    Scaffold(
        topBar = { HiTechTopBar("Teachers") },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Filled.Add, "Add teacher") }
        },
    ) { padding ->
        when {
            ui.loading -> LoadingBox(Modifier.padding(padding))
            ui.error != null && ui.items.isEmpty() -> ErrorBox(ui.error!!, vm::load, Modifier.padding(padding))
            ui.items.isEmpty() -> EmptyBox("No teachers found.", Modifier.padding(padding))
            else -> LazyColumn(Modifier.padding(padding).fillMaxSize()) {
                items(ui.items, key = { it.id }) { t ->
                    val isMe = t.id == currentUserId
                    ListItem(
                        headlineContent = { Text(t.fullName + if (isMe) " (You)" else "") },
                        supportingContent = { Text("@${t.username} • " + if (t.isActive) "Active" else "Disabled") },
                        trailingContent = {
                            if (!isMe) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Switch(checked = t.isActive, onCheckedChange = { vm.setActive(t, it) })
                                IconButton(onClick = { toDelete = t }) {
                                    Icon(Icons.Filled.Delete, "Remove", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var username by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false; vm.resetDialog() },
            title = { Text("Add teacher (full admin)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Full name") }, singleLine = true)
                    OutlinedTextField(username, { username = it }, label = { Text("Username") }, singleLine = true)
                    OutlinedTextField(
                        password, { password = it }, label = { Text("Password (min 8 chars)") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    ui.dialogError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.create(name, username, password) }, enabled = !ui.saving) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false; vm.resetDialog() }) { Text("Cancel") } },
        )
    }

    toDelete?.let { t ->
        ConfirmDialog(
            title = "Remove ${t.fullName}?",
            message = "This teacher will lose admin access immediately.",
            confirmText = "Remove",
            onConfirm = { toDelete = null; vm.delete(t) },
            onDismiss = { toDelete = null },
        )
    }
}
