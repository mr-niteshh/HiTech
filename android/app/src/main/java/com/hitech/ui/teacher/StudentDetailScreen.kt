package com.hitech.ui.teacher

import com.hitech.ui.common.*
import com.hitech.ui.theme.B
import com.hitech.ui.theme.BDim
import com.hitech.ui.theme.BType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hitech.data.remote.StudentUpdateRequest
import com.hitech.data.remote.UserDto
import com.hitech.data.repository.StudentRepository
import com.hitech.domain.Resource
import com.hitech.domain.model.Credentials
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
    onOpen: (String, String) -> Unit,
    vm: StudentDetailViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var showReset by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.load() }
    LaunchedEffect(ui.deleted) { if (ui.deleted) onBack() }

    BScreen("Student", onBack = onBack, snackbar = { Toast(ui.message, vm::consumeMessage) }) {
        val s = ui.student
        when {
            ui.loading -> LoadingBox()
            s == null -> ErrorBox(ui.error ?: "Could not load student", vm::load)
            else -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(BDim.gutter),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BCard(fill = B.c.blue) {
                    BText(s.fullName, style = BType.h2, color = B.c.onAccent)
                    BLabel(s.classLabel(), color = B.c.onAccent)
                    BText("Username: ${s.username}", style = BType.small, color = B.c.onAccent, modifier = Modifier.padding(top = 6.dp))
                    BText("Parent phone: ${s.parentPhone.orEmpty()}", style = BType.small, color = B.c.onAccent)
                    BTag(if (s.isActive) "Active" else "Disabled", if (s.isActive) B.c.green else B.c.red, Modifier.padding(top = 8.dp))
                }
                BSectionTitle("Records")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BButton("Attendance", { onOpen(s.id, "attendance") }, Modifier.weight(1f), fill = B.c.green)
                    BButton("Marks", { onOpen(s.id, "marks") }, Modifier.weight(1f), fill = B.c.purple)
                }
                if (LocalIsAdmin.current) BButton("Fees", { onOpen(s.id, "fees") }, Modifier.fillMaxWidth(), fill = B.c.yellow)
                BSectionTitle("Manage")
                BButton("Edit details", { onEdit(s.id) }, Modifier.fillMaxWidth(), fill = B.c.surface, enabled = !ui.busy)
                BButton("Reset password", { showReset = true }, Modifier.fillMaxWidth(), fill = B.c.surface, enabled = !ui.busy)
                BButton(if (s.isActive) "Disable account" else "Enable account", { vm.setActive(!s.isActive) }, Modifier.fillMaxWidth(), fill = B.c.orange, enabled = !ui.busy)
                BButton("Delete student", { showDelete = true }, Modifier.fillMaxWidth(), fill = B.c.red, enabled = !ui.busy)
            }
        }
    }

    if (showReset) {
        var custom by remember { mutableStateOf("") }
        BDialog("Reset password", { showReset = false }, "Reset", { showReset = false; vm.resetPassword(custom.ifEmpty { null }) }) {
            BField(custom, { custom = it }, "New password (empty = auto)")
        }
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
