package com.hitech.ui.attendance

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hitech.data.remote.AttendanceMarkDto
import com.hitech.data.remote.AttendanceReportRowDto
import com.hitech.data.remote.AttendanceSummaryDto
import com.hitech.data.remote.RosterItemDto
import com.hitech.data.remote.SaveAttendanceRequest
import com.hitech.data.repository.SchoolRepository
import com.hitech.domain.Resource
import com.hitech.ui.common.Load
import com.hitech.ui.common.with
import com.hitech.utils.Dates
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MarkUi(
    val date: String = Dates.today(),
    val roster: Load<List<RosterItemDto>> = Load(),
    val status: Map<String, String> = emptyMap(), // student_id -> present|absent|late (unsaved edits included)
    val saving: Boolean = false,
    val message: String? = null,
    val dirty: Boolean = false,
)

@HiltViewModel
class MarkAttendanceViewModel @Inject constructor(private val repo: SchoolRepository) : ViewModel() {
    private val _ui = MutableStateFlow(MarkUi())
    val ui: StateFlow<MarkUi> = _ui.asStateFlow()
    private var cls: String? = null
    private var sec: String? = null

    fun load(c: String?, s: String?) {
        cls = c; sec = s
        if (c == null || s == null) return
        _ui.update { it.copy(roster = Load(), dirty = false) }
        val date = _ui.value.date
        viewModelScope.launch {
            val r = repo.roster(c, s, date)
            _ui.update {
                if (it.date != date) it // user moved on to another date meanwhile
                else when (r) {
                    is Resource.Success -> it.copy(
                        roster = Load(r.data.items, false),
                        status = r.data.items.mapNotNull { i -> i.status?.let { st -> i.studentId to st } }.toMap(),
                    )
                    is Resource.Error -> it.copy(roster = Load(null, false, r.message))
                }
            }
        }
    }

    fun setDate(d: String) {
        _ui.update { it.copy(date = d) }
        load(cls, sec)
    }

    fun set(studentId: String, st: String) = _ui.update { it.copy(status = it.status + (studentId to st), dirty = true) }

    fun markAll(st: String) {
        val items = _ui.value.roster.data ?: return
        _ui.update { it.copy(status = items.associate { i -> i.studentId to st }, dirty = true) }
    }

    fun save() {
        val c = cls; val s = sec
        val st = _ui.value
        if (c == null || s == null || st.saving) return
        val items = st.roster.data.orEmpty()
        if (items.any { st.status[it.studentId] == null }) {
            _ui.update { it.copy(message = "Mark every student (or use Mark all present) before saving") }
            return
        }
        _ui.update { it.copy(saving = true) }
        viewModelScope.launch {
            val req = SaveAttendanceRequest(c, s, st.date, items.map { AttendanceMarkDto(it.studentId, st.status.getValue(it.studentId)) })
            when (val r = repo.saveAttendance(req)) {
                is Resource.Success -> _ui.update { it.copy(saving = false, dirty = false, message = "Attendance saved") }
                is Resource.Error -> _ui.update { it.copy(saving = false, message = r.message) }
            }
        }
    }

    fun consumeMessage() = _ui.update { it.copy(message = null) }
}

data class ReportUi(val month: String = Dates.month(Dates.today()), val rows: Load<List<AttendanceReportRowDto>> = Load())

@HiltViewModel
class AttendanceReportViewModel @Inject constructor(private val repo: SchoolRepository) : ViewModel() {
    private val _ui = MutableStateFlow(ReportUi())
    val ui: StateFlow<ReportUi> = _ui.asStateFlow()
    private var cls: String? = null
    private var sec: String? = null

    fun load(c: String?, s: String?) {
        cls = c; sec = s
        if (c == null || s == null) return
        val month = _ui.value.month
        _ui.update { it.copy(rows = Load()) }
        viewModelScope.launch {
            val r = repo.attendanceReport(c, s, month)
            _ui.update { if (it.month != month) it else it.copy(rows = it.rows.with(r)) }
        }
    }

    fun setMonth(m: String) {
        _ui.update { it.copy(month = m) }
        load(cls, sec)
    }
}

data class MyAttendanceUi(val month: String = Dates.month(Dates.today()), val data: Load<AttendanceSummaryDto> = Load())

/** Used by students (own record) and by teachers viewing one student (`id` nav argument). */
@HiltViewModel
class MyAttendanceViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val repo: SchoolRepository,
) : ViewModel() {
    private val studentId: String? = saved["id"]
    private val _ui = MutableStateFlow(MyAttendanceUi())
    val ui: StateFlow<MyAttendanceUi> = _ui.asStateFlow()

    init { load() }

    fun load() {
        val month = _ui.value.month
        _ui.update { it.copy(data = Load(it.data.data, true)) }
        viewModelScope.launch {
            val r = if (studentId == null) repo.myAttendance(month) else repo.studentAttendance(studentId, month)
            _ui.update { if (it.month != month) it else it.copy(data = it.data.with(r)) }
        }
    }

    fun setMonth(m: String) {
        _ui.update { it.copy(month = m) }
        load()
    }
}
