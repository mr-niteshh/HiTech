package com.hitech.ui.homework

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.hitech.utils.FileOpener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hitech.data.remote.HomeworkDto
import com.hitech.data.remote.HomeworkRequest
import com.hitech.data.repository.SchoolRepository
import com.hitech.domain.Resource
import com.hitech.ui.attendance.DateStepper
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

class PickedFile(val name: String, val mime: String, val bytes: ByteArray)

data class HwUi(
    val list: Load<List<HomeworkDto>> = Load(),
    val message: String? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val picked: PickedFile? = null,
    val opening: String? = null,
)

private const val MAX_FILE = 5 * 1024 * 1024

@HiltViewModel
class HomeworkViewModel @Inject constructor(private val repo: SchoolRepository) : ViewModel() {
    private val _ui = MutableStateFlow(HwUi())
    val ui: StateFlow<HwUi> = _ui.asStateFlow()

    fun loadTeacher() {
        viewModelScope.launch { _ui.update { it.copy(list = it.list.with(repo.homework(null, null))) } }
    }

    fun loadStudent() {
        viewModelScope.launch { _ui.update { it.copy(list = it.list.with(repo.myHomework())) } }
    }

    fun toggle(h: HomeworkDto) {
        val newDone = !(h.done ?: false)
        _ui.update { s -> s.copy(list = s.list.map { l -> l.map { if (it.id == h.id) it.copy(done = newDone) else it } }) }
        viewModelScope.launch {
            val r = repo.setHomeworkDone(h.id, newDone)
            if (r is Resource.Error) {
                _ui.update { it.copy(message = r.message) }
                loadStudent()
            }
        }
    }

    fun delete(h: HomeworkDto) {
        viewModelScope.launch {
            when (val r = repo.deleteHomework(h.id)) {
                is Resource.Success -> { _ui.update { it.copy(message = "Homework deleted") }; loadTeacher() }
                is Resource.Error -> _ui.update { it.copy(message = r.message) }
            }
        }
    }

    fun create(cls: String?, sec: String?, subject: String, title: String, desc: String, due: String, link: String) {
        val err = when {
            cls == null || sec == null -> "Pick a class and section"
            subject.isBlank() -> "Subject is required"
            title.isBlank() -> "Title is required"
            !Dates.isValidDate(due) -> "Due date must look like 2026-12-31"
            link.isNotBlank() && !link.trim().lowercase().startsWith("http") -> "Link must start with http:// or https://"
            else -> null
        }
        if (err != null) { _ui.update { it.copy(message = err) }; return }
        _ui.update { it.copy(saving = true) }
        viewModelScope.launch {
            var attId: String? = null
            var attName: String? = null
            val pf = _ui.value.picked
            if (pf != null) {
                when (val u = repo.uploadFile(pf.name, pf.mime, pf.bytes)) {
                    is Resource.Success -> { attId = u.data.id; attName = u.data.name }
                    is Resource.Error -> { _ui.update { it.copy(saving = false, message = u.message) }; return@launch }
                }
            }
            val req = HomeworkRequest(cls!!, sec!!, subject.trim(), title.trim(), desc.trim(), due, link.trim().ifEmpty { null }, attId, attName)
            when (val r = repo.createHomework(req)) {
                is Resource.Success -> _ui.update { it.copy(saving = false, saved = true) }
                is Resource.Error -> _ui.update { it.copy(saving = false, message = r.message) }
            }
        }
    }

    fun consumeMessage() = _ui.update { it.copy(message = null) }

    fun pick(context: Context, uri: Uri) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    val cr = context.contentResolver
                    var name = "file"
                    cr.query(uri, null, null, null, null)?.use { c ->
                        val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (c.moveToFirst() && i >= 0) name = c.getString(i) ?: "file"
                    }
                    val bytes = cr.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                    PickedFile(name, cr.getType(uri) ?: "application/octet-stream", bytes)
                }.getOrNull()
            }
            when {
                file == null || file.bytes.isEmpty() -> _ui.update { it.copy(message = "Could not read that file") }
                file.bytes.size > MAX_FILE -> _ui.update { it.copy(message = "File is too large (max 5 MB)") }
                else -> _ui.update { it.copy(picked = file) }
            }
        }
    }

    fun clearPicked() = _ui.update { it.copy(picked = null) }

    fun downloadAttachment(context: Context, h: HomeworkDto) {
        val id = h.attachmentId ?: return
        if (_ui.value.opening != null) return
        _ui.update { it.copy(opening = id, message = "Downloading…") }
        viewModelScope.launch {
            when (val r = repo.downloadFile(id)) {
                is Resource.Success -> {
                    val name = h.attachmentName ?: "attachment"
                    val saved = withContext(Dispatchers.IO) { FileOpener.saveToDownloads(context, name, r.data) }
                    if (saved) _ui.update { it.copy(opening = null, message = "Saved to Downloads: $name") }
                    else {
                        // older phones: let the user pick where to save / which app opens it
                        val ok = runCatching { FileOpener.open(context, name, r.data) }.isSuccess
                        _ui.update { it.copy(opening = null, message = if (ok) null else "Could not save the file") }
                    }
                }
                is Resource.Error -> _ui.update { it.copy(opening = null, message = r.message) }
            }
        }
    }

    fun openAttachment(context: Context, h: HomeworkDto) {
        val id = h.attachmentId ?: return
        if (_ui.value.opening != null) return
        _ui.update { it.copy(opening = id, message = "Opening attachment…") }
        viewModelScope.launch {
            when (val r = repo.downloadFile(id)) {
                is Resource.Success -> {
                    val ok = runCatching { FileOpener.open(context, h.attachmentName ?: "attachment", r.data) }.isSuccess
                    _ui.update { it.copy(opening = null, message = if (ok) null else "No app found to open this file") }
                }
                is Resource.Error -> _ui.update { it.copy(opening = null, message = r.message) }
            }
        }
    }
}

@Composable
private fun HwCard(h: HomeworkDto, teacher: Boolean, onToggle: () -> Unit, onDelete: () -> Unit, onOpenFile: () -> Unit, onDownload: () -> Unit) {
    val uri = LocalUriHandler.current
    val done = h.done == true
    BCard(fill = if (done) B.c.green.copy(alpha = 0.35f) else B.c.surface) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BTag(h.subject, B.c.blue)
            if (teacher) BTag("${h.className}-${h.section}", B.c.pink)
            if (h.overdue && !done) BTag("Overdue", B.c.red)
            if (done) BTag("Done", B.c.green)
        }
        BText(h.title, style = BType.h3, modifier = Modifier.padding(top = 8.dp))
        if (h.description.isNotBlank()) BText(h.description, style = BType.small, color = B.c.muted, modifier = Modifier.padding(top = 4.dp))
        BLabel("Due ${Dates.pretty(h.dueDate)}", Modifier.padding(top = 6.dp), color = B.c.ink)
        if (teacher && h.doneCount != null) BLabel("${h.doneCount} students marked done", Modifier.padding(top = 2.dp))
        if (!h.attachmentId.isNullOrBlank()) {
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    BSmallButton("📎 " + (h.attachmentName ?: "Attachment"), onOpenFile, Modifier.fillMaxWidth(), fill = B.c.purple)
                }
                BSmallButton("⬇ Download", onDownload, fill = B.c.yellow)
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!h.attachmentUrl.isNullOrBlank()) BSmallButton("Open link", { runCatching { uri.openUri(h.attachmentUrl) } }, fill = B.c.blue)
            if (teacher) BSmallButton("Delete", onDelete, fill = B.c.red)
            else BSmallButton(if (done) "Mark not done" else "Mark done", onToggle, fill = if (done) B.c.surface else B.c.green)
        }
    }
}

@Composable
fun TeacherHomeworkScreen(onBack: () -> Unit, onAdd: () -> Unit, vm: HomeworkViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var del by remember { mutableStateOf<HomeworkDto?>(null) }
    val context = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.loadTeacher() }
    BScreen("Homework", onBack = onBack, snackbar = { Toast(ui.message, vm::consumeMessage) }) {
        Column(Modifier.fillMaxSize().padding(horizontal = BDim.gutter)) {
            Spacer(Modifier.height(12.dp))
            BButton("+ Assign homework", onAdd, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Box(Modifier.weight(1f)) {
                LoadView(ui.list, vm::loadTeacher) { list ->
                    if (list.isEmpty()) EmptyBox("No homework assigned yet.") else
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(list, key = { it.id }) { h -> HwCard(h, true, {}, { del = h }, { vm.openAttachment(context, h) }, { vm.downloadAttachment(context, h) }) }
                        }
                }
            }
        }
    }
    del?.let { h -> ConfirmDialog("Delete homework?", "\"${h.title}\" will be removed for all students.", "Delete", { del = null; vm.delete(h) }, { del = null }) }
}

@Composable
fun HomeworkFormScreen(onBack: () -> Unit, vm: HomeworkViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val picker = rememberPicker()
    val pui by picker.ui.collectAsStateWithLifecycle()
    var subject by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var due by remember { mutableStateOf(Dates.shiftDays(Dates.today(), 1)) }
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.pick(context, uri)
    }
    LaunchedEffect(ui.saved) { if (ui.saved) onBack() }
    BScreen("Assign homework", onBack = onBack, snackbar = { Toast(ui.message, vm::consumeMessage) }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(BDim.gutter), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ClassPicker(vm = picker, allowAllSections = LocalIsAdmin.current)
            BField(subject, { subject = it }, "Subject")
            BField(title, { title = it }, "Title")
            BField(desc, { desc = it }, "Description (optional)", singleLine = false, minLines = 3)
            BLabel("Due date", color = B.c.ink)
            DateStepper(due, { due = it })
            BLabel("Attach file (PDF, image, Word, Excel… max 5 MB)", color = B.c.ink)
            val pf = ui.picked
            BCard(fill = B.c.surface, padding = 10.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        BText(pf?.name ?: "No file attached", style = BType.bodyBold, maxLines = 1)
                        if (pf != null) BLabel("${pf.bytes.size / 1024} KB")
                    }
                    if (pf != null) BSmallButton("Remove", vm::clearPicked, fill = B.c.red)
                    BSmallButton(if (pf == null) "+ Attach" else "Change", {
                        launcher.launch(arrayOf(
                            "application/pdf", "image/*", "text/plain",
                            "application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            "application/vnd.ms-excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            "application/vnd.ms-powerpoint", "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                        ))
                    }, fill = B.c.purple)
                }
            }
            BField(link, { link = it }, "Link (optional, http…)", keyboard = KeyboardType.Uri)
            BButton("Assign", { vm.create(pui.cls, pui.sec, subject, title, desc, due, link) }, Modifier.fillMaxWidth(), loading = ui.saving)
        }
    }
}

@Composable
fun StudentHomeworkScreen(onBack: () -> Unit, vm: HomeworkViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.loadStudent() }
    BScreen("Homework", onBack = onBack, snackbar = { Toast(ui.message, vm::consumeMessage) }) {
        Box(Modifier.fillMaxSize().padding(horizontal = BDim.gutter).padding(top = 12.dp)) {
            LoadView(ui.list, vm::loadStudent) { list ->
                if (list.isEmpty()) EmptyBox("No homework. Enjoy!") else
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(list, key = { it.id }) { h -> HwCard(h, false, { vm.toggle(h) }, {}, { vm.openAttachment(context, h) }, { vm.downloadAttachment(context, h) }) }
                    }
            }
        }
    }
}
