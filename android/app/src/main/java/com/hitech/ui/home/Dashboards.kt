package com.hitech.ui.home

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hitech.data.remote.StudentDashDto
import com.hitech.data.remote.TeacherDashDto
import com.hitech.data.repository.SchoolRepository
import com.hitech.ui.common.*
import com.hitech.ui.notices.NoticeCard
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

@HiltViewModel
class TeacherDashViewModel @Inject constructor(private val repo: SchoolRepository) : ViewModel() {
    private val _ui = MutableStateFlow(Load<TeacherDashDto>())
    val ui: StateFlow<Load<TeacherDashDto>> = _ui.asStateFlow()
    fun load() { viewModelScope.launch { _ui.update { it.with(repo.teacherDashboard()) } } }
}

@HiltViewModel
class StudentDashViewModel @Inject constructor(private val repo: SchoolRepository) : ViewModel() {
    private val _ui = MutableStateFlow(Load<StudentDashDto>())
    val ui: StateFlow<Load<StudentDashDto>> = _ui.asStateFlow()
    fun load() { viewModelScope.launch { _ui.update { it.with(repo.studentDashboard()) } } }
}

data class Tile(val route: String, val label: String, val glyph: String, val color: @Composable () -> Color)

/** Grid of big colour tiles; 2 columns on phones, 3 on wide screens. */
@Composable
fun TileGrid(tiles: List<Tile>, onOpen: (String) -> Unit) {
    val cols = if (LocalConfiguration.current.screenWidthDp >= 600) 3 else 2
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        tiles.chunked(cols).forEachIndexed { rowIdx, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEachIndexed { col, t ->
                    BCard(Modifier.weight(1f).pop(rowIdx * cols + col), fill = t.color(), onClick = { onOpen(t.route) }) {
                        Text(t.glyph, style = BType.big.copy(fontSize = 26.sp, lineHeight = 30.sp))
                        Spacer(Modifier.height(6.dp))
                        BText(t.label.uppercase(), style = BType.h3.copy(fontSize = 13.sp), color = B.c.onAccent)
                    }
                }
                repeat(cols - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun GreetingCard(hello: String, name: String, fill: Color) {
    BCard(fill = fill, padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).background(B.c.surface, CircleShape).border(2.dp, B.c.ink, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text(name.take(1).uppercase(), style = BType.h2, color = B.c.ink) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                BLabel(hello, color = B.c.onAccent)
                BText(name, style = BType.h2, color = B.c.onAccent, maxLines = 1)
            }
        }
    }
}

@Composable
fun teacherTiles(admin: Boolean = true) = listOfNotNull(
    Tile("attendance", "Attendance", "📅") { B.c.green },
    Tile("homework", "Homework", "📚") { B.c.blue },
    Tile("marks", "Marks", "📝") { B.c.purple },
    Tile("timetable", "Timetable", "🕒") { B.c.orange },
    Tile("notices", "Notices", "📢") { B.c.pink },
    if (admin) Tile("fees", "Fees", "💰") { B.c.yellow } else null,
    if (admin) Tile("teachers", "Teachers", "🧑‍🏫") { B.c.blue } else null,
)

@Composable
fun studentTiles() = listOf(
    Tile("attendance", "Attendance", "📅") { B.c.green },
    Tile("homework", "Homework", "📚") { B.c.blue },
    Tile("marks", "Report card", "📝") { B.c.purple },
    Tile("timetable", "Timetable", "🕒") { B.c.orange },
    Tile("notices", "Notices", "📢") { B.c.pink },
    Tile("fees", "Fees", "💰") { B.c.yellow },
)

@Composable
fun MenuScreen(teacher: Boolean, onOpen: (String) -> Unit) {
    BScreen("Menu") {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(BDim.gutter)) {
            TileGrid(if (teacher) teacherTiles(com.hitech.ui.common.LocalIsAdmin.current) else studentTiles(), onOpen)
        }
    }
}

@Composable
fun TeacherDashboardScreen(name: String, onOpen: (String) -> Unit, vm: TeacherDashViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.load() }
    BScreen("Dashboard") {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(BDim.gutter), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            GreetingCard("Welcome back", name, B.c.blue)
            LoadView(ui, vm::load) { d ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BStat("Students", d.students.toString(), B.c.blue, Modifier.weight(1f))
                    BStat("Teachers", d.teachers.toString(), B.c.pink, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BStat(
                        if (d.attendanceToday.marked == 0) "Attendance today: not marked" else "Present today",
                        if (d.attendanceToday.marked == 0) "–" else "${d.attendanceToday.percent.clean()}%",
                        B.c.green, Modifier.weight(1f),
                    )
                    BStat("Active homework", d.pendingHomework.toString(), B.c.orange, Modifier.weight(1f))
                }
                BSectionTitle("Quick actions")
                TileGrid(teacherTiles(com.hitech.ui.common.LocalIsAdmin.current), onOpen)
                BSectionTitle("Latest notices")
                if (d.notices.isEmpty()) BCard { BText("No notices yet.") }
                d.notices.forEach { NoticeCard(it, compact = true) }
            }
        }
    }
}

@Composable
fun StudentDashboardScreen(name: String, onOpen: (String) -> Unit, vm: StudentDashViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.load() }
    BScreen("Home", actions = { com.hitech.ui.notifications.NotificationBell({ onOpen("notifications") }) }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(BDim.gutter), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            GreetingCard("Hello", name, B.c.pink)
            LoadView(ui, vm::load) { d ->
                BCard(fill = if (d.attendanceWarning) B.c.red else B.c.green, onClick = { onOpen("attendance") }, padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            BLabel("Attendance", color = B.c.onAccent)
                            BText(
                                when {
                                    d.attendanceTotal == 0 -> "No records yet"
                                    d.attendanceWarning -> "Below 75%. Attend regularly!"
                                    else -> "Great, keep it up!"
                                },
                                style = BType.small, color = B.c.onAccent,
                            )
                        }
                        BText(if (d.attendanceTotal == 0) "–" else "${animatedNumber(d.attendancePercent.toFloat()).toDouble().clean()}%", style = BType.h1, color = B.c.onAccent)
                    }
                    if (d.attendanceTotal > 0) BProgress((d.attendancePercent / 100).toFloat(), Modifier.padding(top = 8.dp), fill = B.c.surface)
                }
                BSectionTitle("Today · ${d.today}")
                if (d.todayPeriods.isEmpty()) BCard { BText("No classes scheduled today.") }
                d.todayPeriods.forEach { p ->
                    BCard(fill = B.c.surface, padding = 10.dp, onClick = { onOpen("timetable") }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BText(p.subject, Modifier.weight(1f), style = BType.bodyBold)
                            BTag("${p.start}–${p.end}", B.c.yellow)
                        }
                    }
                }
                BSectionTitle("Homework pending (${d.homeworkPending})")
                if (d.homework.isEmpty()) BCard { BText("All caught up! 🎉") }
                d.homework.forEach { h ->
                    BCard(fill = B.c.surface, padding = 10.dp, onClick = { onOpen("homework") }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                BText(h.title, style = BType.bodyBold, maxLines = 1)
                                BLabel("${h.subject} · due ${h.dueDate}")
                            }
                            if (h.overdue) BTag("Overdue", B.c.red)
                        }
                    }
                }
                BSectionTitle("Notices")
                if (d.notices.isEmpty()) BCard { BText("No notices.") }
                d.notices.forEach { NoticeCard(it, compact = true) }
            }
        }
    }
}
