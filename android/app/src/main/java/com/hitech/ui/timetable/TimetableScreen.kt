package com.hitech.ui.timetable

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hitech.data.remote.PeriodDto
import com.hitech.data.remote.SaveDayRequest
import com.hitech.data.remote.TimetableDto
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

val DAY_LIST = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

data class TimetableUi(val tt: Load<TimetableDto> = Load(), val message: String? = null, val saving: Boolean = false)

@HiltViewModel
class TimetableViewModel @Inject constructor(private val repo: SchoolRepository) : ViewModel() {
    private val _ui = MutableStateFlow(TimetableUi())
    val ui: StateFlow<TimetableUi> = _ui.asStateFlow()
    private var cls: String? = null
    private var sec: String? = null

    fun loadMine() {
        viewModelScope.launch { _ui.update { it.copy(tt = it.tt.with(repo.timetable(null, null))) } }
    }

    fun loadClass(c: String?, s: String?) {
        cls = c; sec = s
        if (c == null || s == null) return
        _ui.update { it.copy(tt = Load()) }
        viewModelScope.launch { _ui.update { it.copy(tt = it.tt.with(repo.timetable(c, s))) } }
    }

    /** Replaces one day's periods on the server. */
    fun saveDay(day: String, periods: List<PeriodDto>) {
        val c = cls; val s = sec
        if (c == null || s == null) return
        _ui.update { it.copy(saving = true) }
        viewModelScope.launch {
            when (val r = repo.saveTimetableDay(SaveDayRequest(c, s, day, periods))) {
                is Resource.Success -> _ui.update { it.copy(saving = false, tt = Load(r.data, false), message = "Saved") }
                is Resource.Error -> _ui.update { it.copy(saving = false, message = r.message) }
            }
        }
    }

    fun consumeMessage() = _ui.update { it.copy(message = null) }
}

@Composable
private fun PeriodCard(i: Int, p: PeriodDto, onEdit: (() -> Unit)?, onDelete: (() -> Unit)?) {
    val colors = listOf(B.c.yellow, B.c.blue, B.c.pink, B.c.green, B.c.purple, B.c.orange)
    BCard(fill = colors[i % colors.size]) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                BText(p.subject, style = BType.h3, color = B.c.onAccent)
                if (!p.teacher.isNullOrBlank()) BText(p.teacher, style = BType.small, color = B.c.onAccent)
            }
            BTag("${p.start}–${p.end}", B.c.surface)
        }
        if (onEdit != null && onDelete != null) {
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BSmallButton("Edit", onEdit); BSmallButton("Delete", onDelete, fill = B.c.red)
            }
        }
    }
}

@Composable
private fun DayChips(day: String, onDay: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(DAY_LIST) { d -> BChip(d, day == d, { onDay(d) }) }
    }
}

@Composable
fun StudentTimetableScreen(onBack: () -> Unit, vm: TimetableViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var day by rememberSaveable { mutableStateOf(Dates.dayAbbr(Dates.today()).takeIf { it in DAY_LIST } ?: "Mon") }
    LaunchedEffect(Unit) { vm.loadMine() }
    BScreen("Timetable", onBack = onBack) {
        Column(Modifier.fillMaxSize().padding(horizontal = BDim.gutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Spacer(Modifier.height(2.dp))
            DayChips(day) { day = it }
            Box(Modifier.weight(1f)) {
                LoadView(ui.tt, vm::loadMine) { tt ->
                    val list = tt.days[day].orEmpty()
                    if (list.isEmpty()) EmptyBox("No periods on $day.") else
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(list.size) { i -> PeriodCard(i, list[i], null, null) }
                        }
                }
            }
        }
    }
}

@Composable
fun TeacherTimetableScreen(onBack: () -> Unit, vm: TimetableViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val picker = rememberPicker()
    val pui by picker.ui.collectAsStateWithLifecycle()
    var day by rememberSaveable { mutableStateOf("Mon") }
    var editing by remember { mutableStateOf<Pair<Int, PeriodDto?>?>(null) } // index (-1 = new)
    LaunchedEffect(pui.cls, pui.sec) { vm.loadClass(pui.cls, pui.sec) }

    BScreen("Timetable", onBack = onBack, snackbar = { Toast(ui.message, vm::consumeMessage) }) {
        Column(Modifier.fillMaxSize().padding(horizontal = BDim.gutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Spacer(Modifier.height(2.dp))
            ClassPicker(vm = picker)
            DayChips(day) { day = it }
            Box(Modifier.weight(1f)) {
                if (pui.cls == null || pui.sec == null) EmptyBox("Pick a class first.") else
                    LoadView(ui.tt, { vm.loadClass(pui.cls, pui.sec) }) { tt ->
                        val list = tt.days[day].orEmpty()
                        Column(Modifier.fillMaxSize()) {
                            BButton("+ Add period", { editing = -1 to null }, Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            if (list.isEmpty()) EmptyBox("No periods on $day yet.") else
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(list.size) { i ->
                                        PeriodCard(i, list[i], { editing = i to list[i] }, {
                                            vm.saveDay(day, list.filterIndexed { idx, _ -> idx != i })
                                        })
                                    }
                                }
                        }
                    }
            }
        }
    }

    editing?.let { (idx, existing) ->
        var subject by remember { mutableStateOf(existing?.subject.orEmpty()) }
        var start by remember { mutableStateOf(existing?.start ?: "09:00") }
        var end by remember { mutableStateOf(existing?.end ?: "09:40") }
        var teacher by remember { mutableStateOf(existing?.teacher.orEmpty()) }
        val valid = subject.isNotBlank() && Dates.isValidTime(start) && Dates.isValidTime(end) && end > start
        BDialog(if (idx < 0) "Add period" else "Edit period", { editing = null }, "Save", {
            val current = ui.tt.data?.days?.get(day).orEmpty().toMutableList()
            val p = PeriodDto(subject.trim(), start, end, teacher.trim().ifEmpty { null })
            if (idx < 0) current += p else current[idx] = p
            vm.saveDay(day, current)
            editing = null
        }, confirmEnabled = valid) {
            BField(subject, { subject = it }, "Subject")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BField(start, { start = it }, "Start HH:MM", Modifier.weight(1f))
                BField(end, { end = it }, "End HH:MM", Modifier.weight(1f))
            }
            BField(teacher, { teacher = it }, "Teacher (optional)")
            if (!valid) BText("Use 24h times like 09:00; end must be after start.", style = BType.small, color = B.c.muted)
        }
    }
}
