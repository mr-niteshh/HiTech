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
import androidx.compose.foundation.horizontalScroll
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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hitech.data.remote.UserDto
import com.hitech.data.repository.TeacherRepository
import com.hitech.domain.Resource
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
    val allClasses: List<String> = emptyList(),
)

@HiltViewModel
class TeachersViewModel @Inject constructor(private val repo: TeacherRepository) : ViewModel() {
    private val _ui = MutableStateFlow(TeachersUi())
    val ui: StateFlow<TeachersUi> = _ui.asStateFlow()

    init { load(); loadClasses() }

    private fun loadClasses() {
        viewModelScope.launch {
            (repo.classSections() as? Resource.Success)?.let { r -> _ui.update { it.copy(allClasses = r.data) } }
        }
    }

    fun setAdmin(t: UserDto, admin: Boolean) {
        viewModelScope.launch {
            when (val r = repo.setAdmin(t.id, admin)) {
                is Resource.Success -> load()
                is Resource.Error -> _ui.update { it.copy(message = r.message) }
            }
        }
    }

    fun setClasses(t: UserDto, classes: List<String>) {
        viewModelScope.launch {
            when (val r = repo.setClasses(t.id, classes)) {
                is Resource.Success -> { _ui.update { it.copy(message = "Classes saved") }; load() }
                is Resource.Error -> _ui.update { it.copy(message = r.message) }
            }
        }
    }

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
fun TeachersScreen(currentUserId: String, onBack: () -> Unit, vm: TeachersViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<UserDto?>(null) }
    var assign by remember { mutableStateOf<UserDto?>(null) }

    LaunchedEffect(ui.created) { if (ui.created) { showAdd = false; vm.resetDialog() } }

    BScreen("Teachers", onBack = onBack, snackbar = { Toast(ui.message, vm::consumeMessage) }) {
        Column(Modifier.fillMaxSize().padding(horizontal = BDim.gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.height(2.dp))
            BButton("+ Add teacher", { showAdd = true }, Modifier.fillMaxWidth())
            Box(Modifier.weight(1f)) {
                when {
                    ui.loading -> LoadingBox()
                    ui.error != null && ui.items.isEmpty() -> ErrorBox(ui.error!!, vm::load)
                    ui.items.isEmpty() -> EmptyBox("No teachers found.")
                    else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(ui.items, key = { it.id }) { t ->
                            val isMe = t.id == currentUserId
                            BCard(fill = B.c.surface, padding = 10.dp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        BText(t.fullName + if (isMe) " (You)" else "", style = BType.bodyBold)
                                        BLabel("@${t.username}")
                                    }
                                    BTag(if (t.isActive) "Active" else "Disabled", if (t.isActive) B.c.green else B.c.red)
                                }
                                if (t.isAdmin == false) {
                                    val cl = t.classes.orEmpty()
                                    BLabel(if (cl.isEmpty()) "Classes: none assigned" else "Classes: " + cl.joinToString(", "), Modifier.padding(top = 6.dp))
                                } else BLabel("Admin · all classes", Modifier.padding(top = 6.dp))
                                if (!isMe) Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (t.isAdmin == false) BSmallButton("Classes", { assign = t }, fill = B.c.blue)
                                    BSmallButton(if (t.isAdmin == false) "Make admin" else "Remove admin", { vm.setAdmin(t, t.isAdmin == false) }, fill = B.c.purple)
                                    BSmallButton(if (t.isActive) "Disable" else "Enable", { vm.setActive(t, !t.isActive) }, fill = B.c.orange)
                                    BSmallButton("Remove", { toDelete = t }, fill = B.c.red)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var username by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        BDialog("Add teacher (assign classes after)", { showAdd = false; vm.resetDialog() }, "Add", { vm.create(name, username, password) }, confirmEnabled = !ui.saving) {
            BField(name, { name = it }, "Full name")
            BField(username, { username = it }, "Username")
            BField(password, { password = it }, "Password (min 8 chars)", password = true)
            ui.dialogError?.let { BText(it, style = BType.small, color = B.c.red) }
        }
    }

    assign?.let { t ->
        var picked by remember(t.id) { mutableStateOf(t.classes.orEmpty().toSet()) }
        var manual by remember(t.id) { mutableStateOf("") }
        val options = (ui.allClasses + picked).distinct().sorted()
        BDialog("Classes for ${t.fullName}", { assign = null }, "Save", { vm.setClasses(t, picked.toList().sorted()); assign = null }) {
            BLabel("Tap to select")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(options) { c ->
                    BChip(c, c in picked, { picked = if (c in picked) picked - c else picked + c }, fill = B.c.blue)
                }
            }
            BField(manual, { manual = it.uppercase() }, "Add manually, e.g. 9-B")
            BSmallButton("Add", {
                val v = manual.trim()
                if (Regex("^[A-Z0-9]{1,10}-[A-Z0-9]{1,10}$").matches(v)) { picked = picked + v; manual = "" }
            }, fill = B.c.green)
        }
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
