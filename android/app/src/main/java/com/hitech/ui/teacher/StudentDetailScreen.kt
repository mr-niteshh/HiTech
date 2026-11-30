package com.hitech.ui.teacher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hitech.data.remote.StudentUpdateRequest
import com.hitech.data.remote.UserDto
import com.hitech.data.repository.StudentRepository
import com.hitech.domain.Resource
import com.hitech.domain.model.Credentials
import com.hitech.ui.common.ConfirmDialog
import com.hitech.ui.common.CredentialsDialog
import com.hitech.ui.common.ErrorBox
import com.hitech.ui.common.HiTechTopBar
import com.hitech.ui.common.LoadingBox
import com.hitech.utils.classLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUi(
    val student: UserDto? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val credentials: Credentials? = null,
    val deleted: Boolean = false,
)

@HiltViewModel
class StudentDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: StudentRepository,
) : ViewModel() {

    private val id: String = checkNotNull(savedState["id"])
    private val _ui = MutableStateFlow(DetailUi())
    val ui: StateFlow<DetailUi> = _ui.asStateFlow()

    fun load() {
        viewModelScope.launch {
            when (val r = repo.get(id)) {
                is Resource.Success -> _ui.update { it.copy(student = r.data, loading = false, error = null) }
                is Resource.Error -> _ui.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    fun setActive(active: Boolean) = act {
        when (val r = repo.update(id, StudentUpdateRequest(isActive = active))) {
            is Resource.Success -> _ui.update {
                it.copy(student = r.data, message = if (active) "Account enabled" else "Account disabled")
            }
            is Resource.Error -> _ui.update { it.copy(message = r.message) }
        }
    }

    /** [custom] == null => server generates a password. */
    fun resetPassword(custom: String?) = act {
        val username = _ui.value.student?.username.orEmpty()
        when (val r = repo.resetPassword(id, custom)) {
            is Resource.Success -> _ui.update { it.copy(credentials = Credentials(username, r.data.orEmpty())) }
            is Resource.Error -> _ui.update { it.copy(message = r.message) }
        }
    }

    fun delete() = act {
        when (val r = repo.delete(id)) {
            is Resource.Success -> _ui.update { it.copy(deleted = true) }
            is Resource.Error -> _ui.update { it.copy(message = r.message) }
        }
    }

    fun consumeMessage() = _ui.update { it.copy(message = null) }
    fun dismissCredentials() = _ui.update { it.copy(credentials = null) }

    private fun act(block: suspend () -> Unit) {
        if (_ui.value.busy) return
        _ui.update { it.copy(busy = true) }
        viewModelScope.launch {
            block()
            _ui.update { it.copy(busy = false) }
        }
    }
}

@Composable
fun StudentDetailScreen(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    vm: StudentDetailViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var showReset by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.load() } // also refreshes after editing
    LaunchedEffect(ui.deleted) { if (ui.deleted) onBack() }
    LaunchedEffect(ui.message) {
        ui.message?.let { snackbar.showSnackbar(it); vm.consumeMessage() }
    }

    Scaffold(
        topBar = { HiTechTopBar("Student", onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val s = ui.student
        when {
            ui.loading -> LoadingBox(Modifier.padding(padding))
            s == null -> ErrorBox(ui.error ?: "Could not load student", vm::load, Modifier.padding(padding))
            else -> Column(
                Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(s.fullName, style = MaterialTheme.typography.titleLarge)
                        Text(s.classLabel())
                        Text("Username: ${s.username}")
                        Text("Parent phone: ${s.parentPhone.orEmpty()}")
                        Text(
                            if (s.isActive) "Status: Active" else "Status: Disabled",
                            color = if (s.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Button(onClick = { onEdit(s.id) }, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) { Text("Edit details") }
                OutlinedButton(onClick = { showReset = true }, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) {
                    Text("Reset password")
                }
                OutlinedButton(onClick = { vm.setActive(!s.isActive) }, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (s.isActive) "Disable account" else "Enable account")
                }
                OutlinedButton(
                    onClick = { showDelete = true },
                    enabled = !ui.busy,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Delete student") }
            }
        }
    }

    if (showReset) {
        var custom by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReset = false },
            title = { Text("Reset password") },
            text = {
                OutlinedTextField(
                    value = custom,
                    onValueChange = { custom = it },
                    label = { Text("New password (empty = auto-generate)") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = { showReset = false; vm.resetPassword(custom.ifEmpty { null }) }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { showReset = false }) { Text("Cancel") } },
        )
    }
    if (showDelete) {
        ConfirmDialog(
            title = "Delete student?",
            message = "This permanently removes the account. This cannot be undone.",
            confirmText = "Delete",
            onConfirm = { showDelete = false; vm.delete() },
            onDismiss = { showDelete = false },
        )
    }
    ui.credentials?.let { CredentialsDialog("New password", it, onDismiss = vm::dismissCredentials) }
}
