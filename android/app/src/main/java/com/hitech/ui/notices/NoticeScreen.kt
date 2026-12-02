package com.hitech.ui.notices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hitech.data.remote.NoticeDto
import com.hitech.data.remote.NoticeRequest
import com.hitech.data.repository.SchoolRepository
import com.hitech.domain.Resource
import com.hitech.ui.common.*
import com.hitech.ui.theme.B
import com.hitech.ui.theme.BDim
import com.hitech.ui.theme.BType
import com.hitech.utils.Dates
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NoticeUi(val list: Load<List<NoticeDto>> = Load(), val classes: List<String> = emptyList(), val message: String? = null, val saving: Boolean = false, val posted: Boolean = false)

@HiltViewModel
class NoticeViewModel @Inject constructor(private val repo: SchoolRepository) : ViewModel() {
    private val _ui = MutableStateFlow(NoticeUi())
    val ui: StateFlow<NoticeUi> = _ui.asStateFlow()

    fun load(teacher: Boolean) {
        viewModelScope.launch {
            _ui.update { it.copy(list = it.list.with(repo.notices())) }
            if (teacher) (repo.classes() as? Resource.Success)?.let { c -> _ui.update { it.copy(classes = c.data) } }
        }
    }

    fun post(title: String, body: String, cls: String?) {
        if (title.isBlank() || body.isBlank()) { _ui.update { it.copy(message = "Title and message are required") }; return }
        _ui.update { it.copy(saving = true) }
        viewModelScope.launch {
            when (val r = repo.createNotice(NoticeRequest(title.trim(), body.trim(), cls))) {
                is Resource.Success -> { _ui.update { it.copy(saving = false, posted = true, message = "Notice posted") }; load(true) }
                is Resource.Error -> _ui.update { it.copy(saving = false, message = r.message) }
            }
        }
    }

    fun delete(n: NoticeDto) {
        viewModelScope.launch {
            when (val r = repo.deleteNotice(n.id)) {
                is Resource.Success -> { _ui.update { it.copy(message = "Notice deleted") }; load(true) }
                is Resource.Error -> _ui.update { it.copy(message = r.message) }
            }
        }
    }

    fun resetPosted() = _ui.update { it.copy(posted = false) }
    fun consumeMessage() = _ui.update { it.copy(message = null) }
}

@Composable
fun NoticeCard(n: NoticeDto, onDelete: (() -> Unit)? = null, compact: Boolean = false) {
    BCard(fill = B.c.surface) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BTag(if (n.className == null) "School" else "Class ${n.className}", if (n.className == null) B.c.yellow else B.c.pink)
            if (n.createdAt.length >= 10) BLabel(Dates.short(n.createdAt.take(10)), Modifier.padding(top = 3.dp))
        }
        BText(n.title, style = BType.h3, modifier = Modifier.padding(top = 6.dp))
        BText(n.body, style = BType.small, color = B.c.muted, modifier = Modifier.padding(top = 4.dp), maxLines = if (compact) 2 else Int.MAX_VALUE)
        if (!compact) BLabel("By ${n.author}", Modifier.padding(top = 6.dp))
        if (onDelete != null) BSmallButton("Delete", onDelete, Modifier.padding(top = 8.dp), fill = B.c.red)
    }
}

@Composable
fun NoticesScreen(teacher: Boolean, onBack: () -> Unit, vm: NoticeViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf<NoticeDto?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.load(teacher) }
    LaunchedEffect(ui.posted) { if (ui.posted) { showAdd = false; vm.resetPosted() } }
    BScreen("Notices", onBack = onBack, snackbar = { Toast(ui.message, vm::consumeMessage) }) {
        Column(Modifier.fillMaxSize().padding(horizontal = BDim.gutter)) {
            Spacer(Modifier.height(12.dp))
            if (teacher) { BButton("+ New notice", { showAdd = true }, Modifier.fillMaxWidth()); Spacer(Modifier.height(8.dp)) }
            Box(Modifier.weight(1f)) {
                LoadView(ui.list, { vm.load(teacher) }) { list ->
                    if (list.isEmpty()) EmptyBox("No notices yet.") else
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(list, key = { _, x -> x.id }) { i, n -> Box(Modifier.rise(i)) { NoticeCard(n, if (teacher) ({ del = n }) else null) } }
                        }
                }
            }
        }
    }
    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        val admin = LocalIsAdmin.current
        var cls by remember { mutableStateOf<String?>(if (admin) null else ui.classes.firstOrNull()) }
        BDialog("New notice", { showAdd = false }, "Post", { vm.post(title, body, cls) }, confirmEnabled = !ui.saving) {
            BField(title, { title = it }, "Title")
            BField(body, { body = it }, "Message", singleLine = false, minLines = 3)
            BLabel("Send to", color = B.c.ink)
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (admin) item { BChip("Whole school", cls == null, { cls = null }) }
                items(ui.classes) { c -> BChip("Class $c", cls == c, { cls = c }, fill = B.c.pink) }
            }
        }
    }
    del?.let { n -> ConfirmDialog("Delete notice?", "\"${n.title}\" will be removed.", "Delete", { del = null; vm.delete(n) }, { del = null }) }
}
