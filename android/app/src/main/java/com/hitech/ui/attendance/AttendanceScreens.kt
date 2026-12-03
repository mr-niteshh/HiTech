package com.hitech.ui.attendance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hitech.data.remote.AttendanceSummaryDto
import com.hitech.ui.common.*
import com.hitech.ui.theme.B
import com.hitech.ui.theme.BDim
import com.hitech.ui.theme.BType
import com.hitech.utils.Dates
import com.hitech.utils.clean

@Composable
private fun statusColor(st: String?): Color = when (st) {
    "present" -> B.c.green
    "absent" -> B.c.red
    "late" -> B.c.orange
    else -> B.c.surface
}

/** Date control: ◀ date ▶ plus a "Today" shortcut. */
@Composable
fun DateStepper(date: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BSmallButton("◀", { onChange(Dates.shiftDays(date, -1)) })
        BCard(Modifier.weight(1f), fill = B.c.surface, padding = 8.dp) {
            BText(Dates.pretty(date), style = BType.bodyBold, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        BSmallButton("▶", { onChange(Dates.shiftDays(date, 1)) })
        BSmallButton("Today", { onChange(Dates.today()) }, fill = B.c.yellow)
    }
}

@Composable
fun MonthStepper(month: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BSmallButton("◀", { onChange(Dates.shiftMonth(month, -1)) })
        BCard(Modifier.weight(1f), fill = B.c.surface, padding = 8.dp) {
            BText(Dates.monthTitle(month), style = BType.bodyBold, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        BSmallButton("▶", { onChange(Dates.shiftMonth(month, 1)) })
    }
}

// ============================================================ teacher: mark + report

@Composable
fun TeacherAttendanceScreen(onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val picker = rememberPicker()
    val pui by picker.ui.collectAsStateWithLifecycle()
    BScreen("Attendance", onBack = onBack) {
        Column(Modifier.fillMaxSize().padding(horizontal = BDim.gutter)) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BChip("Mark", tab == 0, { tab = 0 })
                BChip("Monthly report", tab == 1, { tab = 1 })
            }
            Spacer(Modifier.height(10.dp))
            ClassPicker(vm = picker, compact = true)
            Spacer(Modifier.height(10.dp))
            if (pui.cls == null || pui.sec == null) {
                if (!pui.loading) EmptyBox("Pick a class to continue.")
            } else if (tab == 0) {
                MarkTab(pui.cls!!, pui.sec!!)
            } else {
                ReportTab(pui.cls!!, pui.sec!!)
            }
        }
    }
}

@Composable
private fun MarkTab(cls: String, sec: String, vm: MarkAttendanceViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(cls, sec) { vm.load(cls, sec) }

    Column(Modifier.fillMaxSize()) {
        DateStepper(ui.date, vm::setDate)
        Spacer(Modifier.height(10.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LoadView(ui.roster, { vm.load(cls, sec) }) { roster ->
                if (roster.isEmpty()) {
                    EmptyBox("No students in Class $cls-$sec.")
                } else {
                    val present = roster.count { ui.status[it.studentId] == "present" }
                    val absent = roster.count { ui.status[it.studentId] == "absent" }
                    val late = roster.count { ui.status[it.studentId] == "late" }
                    val marked = present + absent + late
                    Column(Modifier.fillMaxSize()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CountTile("Present", present, B.c.green, Modifier.weight(1f))
                            CountTile("Absent", absent, B.c.red, Modifier.weight(1f))
                            CountTile("Late", late, B.c.orange, Modifier.weight(1f))
                            CountTile("Pending", roster.size - marked, B.c.surface, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                            BSmallButton("All present", { vm.markAll("present") }, Modifier.weight(1f), fill = B.c.green)
                            BSmallButton("All absent", { vm.markAll("absent") }, Modifier.weight(1f), fill = B.c.red)
                        }
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(roster, key = { _, x -> x.studentId }) { idx, s ->
                                val st = ui.status[s.studentId]
                                BCard(Modifier.rise(idx), fill = B.c.surface, padding = 8.dp) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Column(Modifier.weight(1f)) {
                                            BText(s.fullName, style = BType.bodyBold, maxLines = 1)
                                            BLabel("Roll ${s.rollNo}")
                                        }
                                        StatusBtn("P", "present", st, B.c.green, Modifier.width(40.dp)) { vm.set(s.studentId, "present") }
                                        StatusBtn("A", "absent", st, B.c.red, Modifier.width(40.dp)) { vm.set(s.studentId, "absent") }
                                        StatusBtn("L", "late", st, B.c.orange, Modifier.width(40.dp)) { vm.set(s.studentId, "late") }
                                    }
                                }
                            }
                            if (roster.size < 4) {
                                item {
                                    BText(
                                        "Only ${roster.size} student${if (roster.size == 1) "" else "s"} in $cls-$sec.\nAdd more from the Students tab.",
                                        style = BType.small, color = B.c.muted, align = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                    )
                                }
                            }
                        }
                        BDock {
                            Column {
                                BText("$marked / ${roster.size}", style = BType.bodyBold)
                                BLabel("marked")
                            }
                            BButton("Save attendance", vm::save, Modifier.weight(1f), loading = ui.saving, flat = true)
                        }
                    }
                }
            }
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 84.dp)) { Toast(ui.message, vm::consumeMessage) }
        }
    }
}

@Composable
private fun CountTile(label: String, value: Int, fill: Color, modifier: Modifier) {
    BCard(modifier, fill = fill, padding = 6.dp) {
        BText(value.toString(), style = BType.h2, color = B.c.onAccent)
        BLabel(label, color = B.c.onAccent)
    }
}

@Composable
private fun StatusBtn(letter: String, value: String, current: String?, fill: Color, modifier: Modifier, onClick: () -> Unit) {
    val selected = current == value
    val bg by androidx.compose.animation.animateColorAsState(if (selected) fill else B.c.surface, androidx.compose.animation.core.tween(160), label = "st")
    Box(
        modifier
            .height(34.dp)
            .background(bg, RoundedCornerShape(8.dp))
            .androidBorder(selected)
            .clickableNoRipple(onClick),
        contentAlignment = Alignment.Center,
    ) { Text(letter, style = BType.h3, color = if (selected) B.c.onAccent else B.c.muted) }
}

@Composable
private fun ReportTab(cls: String, sec: String, vm: AttendanceReportViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(cls, sec) { vm.load(cls, sec) }
    Column(Modifier.fillMaxSize()) {
        val context = androidx.compose.ui.platform.LocalContext.current
        var exportError by remember { mutableStateOf<String?>(null) }
        MonthStepper(ui.month, vm::setMonth)
        Spacer(Modifier.height(12.dp))
        Box(Modifier.weight(1f)) {
            LoadView(ui.rows, { vm.load(cls, sec) }) { rows ->
                if (rows.isEmpty()) EmptyBox("No students in this class.") else {
                  val counted = rows.filter { it.total > 0 }
                  val avg = if (counted.isEmpty()) 0.0 else counted.sumOf { it.percent } / counted.size
                  val below = counted.count { it.percent < 75 }
                  Column(Modifier.fillMaxSize()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BCard(Modifier.weight(1f), fill = B.c.green, padding = 8.dp) {
                            BText(if (counted.isEmpty()) "–" else "${avg.clean()}%", style = BType.h2, color = B.c.onAccent)
                            BLabel("Class average", color = B.c.onAccent)
                        }
                        BCard(Modifier.weight(1f), fill = if (below > 0) B.c.red else B.c.surface, padding = 8.dp) {
                            BText(below.toString(), style = BType.h2, color = if (below > 0) B.c.onAccent else B.c.ink)
                            BLabel("Below 75%", color = if (below > 0) B.c.onAccent else B.c.ink)
                        }
                    }
                    Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BSmallButton("PDF", {
                            runCatching {
                                com.hitech.utils.Exports.share(context, com.hitech.utils.Exports.attendancePdf(context, cls, sec, ui.month, rows), "application/pdf")
                            }.onFailure { exportError = "Could not create the PDF" }
                        }, Modifier.weight(1f), fill = B.c.purple)
                        BSmallButton("Excel (CSV)", {
                            runCatching {
                                com.hitech.utils.Exports.share(context, com.hitech.utils.Exports.attendanceCsv(context, cls, sec, ui.month, rows), "text/csv")
                            }.onFailure { exportError = "Could not create the file" }
                        }, Modifier.weight(1f), fill = B.c.green)
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(rows, key = { it.studentId }) { r ->
                            BCard(fill = B.c.surface, padding = 10.dp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        BText(r.fullName, style = BType.bodyBold, maxLines = 1)
                                        BLabel("Roll ${r.rollNo} · P ${r.present} · A ${r.absent} · L ${r.late}")
                                    }
                                    BTag(if (r.total == 0) "–" else "${r.percent.clean()}%", if (r.total > 0 && r.percent < 75) B.c.red else B.c.green)
                                }
                                if (r.total > 0) BProgress((r.percent / 100.0).toFloat(), Modifier.padding(top = 8.dp), fill = if (r.percent < 75) B.c.red else B.c.green)
                            }
                        }
                    }
                  }
                }
            }
            Box(Modifier.align(Alignment.BottomCenter)) { Toast(exportError) { exportError = null } }
        }
    }
}

// ============================================================ student (and teacher viewing one student)

@Composable
fun MyAttendanceScreen(onBack: () -> Unit, vm: MyAttendanceViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    BScreen("Attendance", onBack = onBack) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(BDim.gutter), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            LoadView(ui.data, vm::load) { d -> SummaryContent(d, ui.month, vm::setMonth) }
        }
    }
}

@Composable
private fun SummaryContent(d: AttendanceSummaryDto, month: String, onMonth: (String) -> Unit) {
    BCard(fill = if (d.warning) B.c.red else B.c.green) {
        BLabel("Overall attendance", color = B.c.onAccent)
        BText(if (d.total == 0) "–" else "${animatedNumber(d.percent.toFloat()).toDouble().clean()}%", style = BType.big, color = B.c.onAccent)
        BText(
            when {
                d.total == 0 -> "No attendance recorded yet."
                d.warning -> "Below 75%! Attend regularly."
                else -> "Great going. Keep it up!"
            },
            style = BType.bodyBold, color = B.c.onAccent,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Tile("Present", d.present.toString(), B.c.green, Modifier.weight(1f))
        Tile("Absent", d.absent.toString(), B.c.red, Modifier.weight(1f))
        Tile("Late", d.late.toString(), B.c.orange, Modifier.weight(1f))
    }
    MonthStepper(month, onMonth)
    BCard(fill = B.c.surface) {
        BLabel("This month: ${d.monthPercent.clean()}% present")
        Spacer(Modifier.height(8.dp))
        CalendarGrid(month, d)
    }
}

@Composable
private fun Tile(label: String, value: String, fill: Color, modifier: Modifier) {
    BCard(modifier, fill = fill, padding = 10.dp) {
        BText(value, style = BType.h1, color = B.c.onAccent)
        BLabel(label, color = B.c.onAccent)
    }
}

@Composable
private fun CalendarGrid(month: String, d: AttendanceSummaryDto) {
    val byDay = d.days.associate { it.date.takeLast(2).toInt() to it.status }
    val offset = Dates.firstWeekdayIndex(month)
    val total = Dates.daysInMonth(month)
    Row(Modifier.fillMaxWidth()) {
        listOf("M", "T", "W", "T", "F", "S", "S").forEach {
            BLabel(it, Modifier.weight(1f), color = B.c.muted)
        }
    }
    Spacer(Modifier.height(4.dp))
    val cells = offset + total
    val rows = (cells + 6) / 7
    for (r in 0 until rows) {
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
            for (c in 0 until 7) {
                val day = r * 7 + c - offset + 1
                Box(Modifier.weight(1f).padding(2.dp).aspectRatio(1f), contentAlignment = Alignment.Center) {
                    if (day in 1..total) {
                        val st = byDay[day]
                        Box(
                            Modifier.fillMaxSize()
                                .background(statusFill(st), RoundedCornerShape(6.dp))
                                .androidBorder(st != null),
                            contentAlignment = Alignment.Center,
                        ) { Text(day.toString(), style = BType.small, color = if (st != null) B.c.onAccent else B.c.ink) }
                    }
                }
            }
        }
    }
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BTag("Present", B.c.green); BTag("Absent", B.c.red); BTag("Late", B.c.orange)
    }
}

@Composable
private fun statusFill(st: String?): Color = if (st == null) Color.Transparent else statusColor(st)
