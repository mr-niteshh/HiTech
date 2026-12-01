package com.hitech.ui.marks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hitech.data.remote.MarkEntryDto
import com.hitech.data.remote.MarkRowDto
import com.hitech.data.remote.ReportCardsDto
import com.hitech.data.remote.SaveMarksRequest
import com.hitech.data.repository.SchoolRepository
import com.hitech.domain.Resource
import com.hitech.ui.common.*
import com.hitech.ui.theme.B
import com.hitech.ui.theme.BDim
import com.hitech.ui.theme.BType
import com.hitech.utils.clean
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

val SUBJECT_SUGGESTIONS = listOf("English", "Hindi", "Maths", "Science", "Social Science", "Computer")

data class MarksEntryUi(
    val exams: List<String> = emptyList(),
    val exam: String? = null,
    val subject: String = "",
    val maxMarks: String = "100",
    val sheet: Load<List<MarkRowDto>> = Load(loading = false),
    val values: Map<String, String> = emptyMap(),
    val saving: Boolean = false,
    val message: String? = null,
)

@HiltViewModel
class MarksEntryViewModel @Inject constructor(private val repo: SchoolRepository) : ViewModel() {
    private val _ui = MutableStateFlow(MarksEntryUi())
    val ui: StateFlow<MarksEntryUi> = _ui.asStateFlow()
    private var cls: String? = null
    private var sec: String? = null
    private var subjectJob: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            (repo.exams() as? Resource.Success)?.let { r -> _ui.update { it.copy(exams = r.data, exam = it.exam ?: r.data.firstOrNull()) } }
        }
    }

    fun setClass(c: String?, s: String?) { cls = c; sec = s; reload() }
    fun setExam(e: String) { _ui.update { it.copy(exam = e) }; reload() }
    fun setSubject(s: String) {
        _ui.update { it.copy(subject = s) }
        subjectJob?.cancel()
        subjectJob = viewModelScope.launch { kotlinx.coroutines.delay(500); reload() }
    }
    fun setMax(m: String) = _ui.update { it.copy(maxMarks = m) }
    fun setValue(id: String, v: String) = _ui.update { it.copy(values = it.values + (id to v)) }

    private fun reload() {
        val c = cls; val s = sec; val st = _ui.value
        if (c == null || s == null || st.exam == null || st.subject.isBlank()) { _ui.update { it.copy(sheet = Load(loading = false)) }; return }
        _ui.update { it.copy(sheet = Load()) }
        viewModelScope.launch {
            val r = repo.markSheet(c, s, st.exam, st.subject.trim())
            if (r is Resource.Success) {
                _ui.update {
                    it.copy(
                        sheet = Load(r.data.items, false),
                        values = r.data.items.associate { i -> i.studentId to (i.marks?.clean() ?: "") },
                        maxMarks = r.data.maxMarks?.clean() ?: it.maxMarks,
                    )
                }
            } else if (r is Resource.Error) _ui.update { it.copy(sheet = Load(null, false, r.message)) }
        }
    }

    fun save() {
        val c = cls; val s = sec; val st = _ui.value
        val items = st.sheet.data ?: return
        val max = st.maxMarks.toDoubleOrNull()
        if (c == null || s == null || st.exam == null) return
        if (max == null || max <= 0) { _ui.update { it.copy(message = "Enter valid maximum marks") }; return }
        val entries = ArrayList<MarkEntryDto>()
        for (i in items) {
            val raw = st.values[i.studentId].orEmpty().trim()
            if (raw.isEmpty()) { entries += MarkEntryDto(i.studentId, null); continue }
            val v = raw.toDoubleOrNull()
            if (v == null || v < 0 || v > max) { _ui.update { it.copy(message = "Invalid marks for ${i.fullName} (0 to ${max.clean()})") }; return }
            entries += MarkEntryDto(i.studentId, v)
        }
        _ui.update { it.copy(saving = true) }
        viewModelScope.launch {
            when (val r = repo.saveMarks(SaveMarksRequest(c, s, st.exam, st.subject.trim(), max, entries))) {
                is Resource.Success -> _ui.update { it.copy(saving = false, message = "Marks saved") }
                is Resource.Error -> _ui.update { it.copy(saving = false, message = r.message) }
            }
        }
    }

    fun consumeMessage() = _ui.update { it.copy(message = null) }
}

@Composable
fun MarksEntryScreen(onBack: () -> Unit, vm: MarksEntryViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val picker = rememberPicker()
    val pui by picker.ui.collectAsStateWithLifecycle()
    LaunchedEffect(pui.cls, pui.sec) { vm.setClass(pui.cls, pui.sec) }

    BScreen("Marks entry", onBack = onBack, snackbar = { Toast(ui.message, vm::consumeMessage) }) {
        Column(Modifier.fillMaxSize().padding(horizontal = BDim.gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.height(2.dp))
            ClassPicker(vm = picker)
            BLabel("Exam", color = B.c.ink)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ui.exams) { e -> BChip(e, ui.exam == e, { vm.setExam(e) }, fill = B.c.purple) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BField(ui.subject, vm::setSubject, "Subject", Modifier.weight(2f))
                BField(ui.maxMarks, vm::setMax, "Max marks", Modifier.weight(1f), keyboard = KeyboardType.Decimal)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SUBJECT_SUGGESTIONS) { s -> BChip(s, ui.subject == s, { vm.setSubject(s) }, fill = B.c.green) }
            }
            Box(Modifier.weight(1f)) {
                if (ui.subject.isBlank()) EmptyBox("Type or pick a subject to enter marks.") else
                    LoadView(ui.sheet, { vm.setSubject(ui.subject) }) { rows ->
                        if (rows.isEmpty()) EmptyBox("No students in this class.") else Column(Modifier.fillMaxSize()) {
                            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(rows, key = { it.studentId }) { r ->
                                    BCard(fill = B.c.surface, padding = 10.dp) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                BText(r.fullName, style = BType.bodyBold, maxLines = 1)
                                                BLabel("Roll ${r.rollNo}")
                                            }
                                            BField(ui.values[r.studentId].orEmpty(), { vm.setValue(r.studentId, it) }, "Marks", Modifier.width(100.dp), keyboard = KeyboardType.Decimal)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            BButton("Save marks", vm::save, Modifier.fillMaxWidth(), loading = ui.saving)
                        }
                    }
            }
        }
    }
}

// ---------------------------------------------------------------- report card (student, or teacher via id)

@HiltViewModel
class ReportCardViewModel @Inject constructor(saved: SavedStateHandle, private val repo: SchoolRepository) : ViewModel() {
    private val id: String? = saved["id"]
    private val _ui = MutableStateFlow(Load<ReportCardsDto>())
    val ui: StateFlow<Load<ReportCardsDto>> = _ui.asStateFlow()
    init { load() }
    fun load() {
        viewModelScope.launch {
            val r = if (id == null) repo.myMarks() else repo.studentMarks(id)
            _ui.update { it.with(r) }
        }
    }
}

@Composable
fun ReportCardScreen(onBack: () -> Unit, vm: ReportCardViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pdfError by remember { mutableStateOf<String?>(null) }
    BScreen("Report card", onBack = onBack, snackbar = { Toast(pdfError) { pdfError = null } }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(BDim.gutter), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            LoadView(ui, vm::load) { card ->
                BCard(fill = B.c.blue) {
                    BText(card.student.fullName, style = BType.h2, color = B.c.onAccent)
                    BLabel("Class ${card.student.className.orEmpty()}-${card.student.section.orEmpty()} · Roll ${card.student.rollNo.orEmpty()}", color = B.c.onAccent)
                }
                if (card.exams.isEmpty()) {
                    EmptyBoxInline("No marks recorded yet.")
                } else {
                    BButton("Download / share PDF", {
                        runCatching { ReportPdf.open(context, ReportPdf.create(context, card)) }
                            .onFailure { pdfError = "Could not create the PDF" }
                    }, Modifier.fillMaxWidth(), fill = B.c.green)
                    card.exams.forEach { e ->
                        BCard(fill = B.c.surface) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BText(e.exam.uppercase(), style = BType.h3, modifier = Modifier.weight(1f))
                                BTag("${e.percent.clean()}% · ${e.grade}", gradeColor(e.percent))
                            }
                            Spacer(Modifier.height(8.dp))
                            e.subjects.forEach { s ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    BText(s.subject, Modifier.weight(1f), style = BType.bodyBold)
                                    BText("${s.marks.clean()}/${s.maxMarks.clean()}", style = BType.mono)
                                    BTag(s.grade, gradeColor(s.percent), Modifier.padding(start = 8.dp))
                                }
                                BProgress((s.percent / 100).toFloat(), fill = gradeColor(s.percent))
                            }
                            Spacer(Modifier.height(8.dp))
                            BText("Total ${e.total.clean()} / ${e.maxTotal.clean()}", style = BType.bodyBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyBoxInline(text: String) = BCard(fill = B.c.surface) { BText(text) }

@Composable
fun gradeColor(p: Double) = when {
    p >= 81 -> B.c.green
    p >= 61 -> B.c.blue
    p >= 41 -> B.c.orange
    else -> B.c.red
}
