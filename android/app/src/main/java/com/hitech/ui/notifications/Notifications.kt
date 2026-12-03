package com.hitech.ui.notifications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hitech.data.remote.NotificationDto
import com.hitech.data.remote.NotificationListDto
import com.hitech.data.remote.NotifyPrefsDto
import com.hitech.data.repository.SchoolRepository
import com.hitech.domain.Resource
import com.hitech.ui.common.*
import com.hitech.ui.theme.B
import com.hitech.ui.theme.BDim
import com.hitech.ui.theme.BType
import com.hitech.utils.Dates
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

val KINDS = listOf(null to "All", "homework" to "Homework", "attendance" to "Attendance", "notice" to "Notices", "fees" to "Fees")

private fun kindColor(kind: String) = when (kind) {
    "homework" -> B.c.blue
    "attendance" -> B.c.red
    "notice" -> B.c.pink
    else -> B.c.yellow
}

// ------------------------------------------------------------------ bell (unread count)

@HiltViewModel
class BellViewModel @Inject constructor(private val repo: SchoolRepository) : ViewModel() {
    private val _unread = MutableStateFlow(0)
    val unread: StateFlow<Int> = _unread.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            (repo.notifications(null, true, 1) as? Resource.Success)?.let { r -> _unread.value = r.data.unread }
        }
    }
}

@Composable
fun NotificationBell(onClick: () -> Unit, vm: BellViewModel = hiltViewModel()) {
    val unread by vm.unread.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }
    Box(Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 2.dp)) {
        Text("🔔", style = BType.h3)
        if (unread > 0) {
            Box(Modifier.align(Alignment.TopEnd).size(11.dp).background(B.c.red, CircleShape).border(1.5.dp, B.c.ink, CircleShape))
        }
    }
}

// ------------------------------------------------------------------ center

data class NotifUi(
    val data: Load<NotificationListDto> = Load(),
    val kind: String? = null,
    val prefs: NotifyPrefsDto? = null,
    val message: String? = null,
)

@HiltViewModel
class NotificationsViewModel @Inject constructor(private val repo: SchoolRepository) : ViewModel() {
    private val _ui = MutableStateFlow(NotifUi())
    val ui: StateFlow<NotifUi> = _ui.asStateFlow()

    init { load(markRead = true); loadPrefs() }

    fun load(markRead: Boolean = false) {
        val kind = _ui.value.kind
        _ui.update { it.copy(data = it.data.copy(loading = it.data.data == null)) }
        viewModelScope.launch {
            val r = repo.notifications(kind, false)
            _ui.update { if (it.kind != kind) it else it.copy(data = it.data.with(r)) }
            if (markRead && r is Resource.Success && r.data.unread > 0) repo.markNotificationsRead()
        }
    }

    fun setKind(k: String?) { _ui.update { it.copy(kind = k) }; load() }

    private fun loadPrefs() {
        viewModelScope.launch { (repo.notifyPrefs() as? Resource.Success)?.let { r -> _ui.update { it.copy(prefs = r.data) } } }
    }

    fun toggle(kind: String) {
        val p = _ui.value.prefs ?: return
        val n = when (kind) {
            "homework" -> p.copy(homework = !p.homework)
            "attendance" -> p.copy(attendance = !p.attendance)
            "notice" -> p.copy(notice = !p.notice)
            else -> p.copy(fees = !p.fees)
        }
        _ui.update { it.copy(prefs = n) }
        viewModelScope.launch {
            if (repo.saveNotifyPrefs(n) is Resource.Error) _ui.update { it.copy(prefs = p, message = "Could not save") }
        }
    }

    fun consumeMessage() = _ui.update { it.copy(message = null) }
}

@Composable
fun NotificationsScreen(onBack: () -> Unit, vm: NotificationsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    BScreen("Notifications", onBack = onBack, snackbar = { Toast(ui.message, vm::consumeMessage) }) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = BDim.gutter),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                LazyRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(KINDS) { (k, label) -> BChip(label, ui.kind == k, { vm.setKind(k) }) }
                }
            }
            item {
                LoadView(ui.data, { vm.load() }) { d ->
                    if (d.items.isEmpty()) EmptyBox("No notifications yet.")
                    else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        d.items.forEachIndexed { i, n -> NotificationCard(n, Modifier.rise(i)) }
                    }
                }
            }
            item {
                BSectionTitle("Alerts")
                ui.prefs?.let { p ->
                    BCard(padding = 12.dp) {
                        PrefRow("Homework alerts", p.homework) { vm.toggle("homework") }
                        PrefRow("Attendance alerts", p.attendance) { vm.toggle("attendance") }
                        PrefRow("Notices", p.notice) { vm.toggle("notice") }
                        PrefRow("Fee updates", p.fees) { vm.toggle("fees") }
                    }
                }
                androidx.compose.foundation.layout.Spacer(Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun NotificationCard(n: NotificationDto, modifier: Modifier = Modifier) {
    BCard(modifier, fill = B.c.surface, padding = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BTag(n.kind.uppercase(), kindColor(n.kind))
            BLabel(Dates.short(n.createdAt.take(10)), Modifier.weight(1f))
            if (!n.read) Box(Modifier.size(10.dp).background(B.c.red, CircleShape).border(1.5.dp, B.c.ink, CircleShape))
        }
        BText(n.title, Modifier.padding(top = 6.dp), style = BType.bodyBold)
        if (n.body.isNotBlank()) BText(n.body, style = BType.small, color = B.c.muted)
    }
}

@Composable
private fun PrefRow(label: String, on: Boolean, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        BText(label, Modifier.weight(1f), style = BType.bodyBold)
        BChip(if (on) "ON" else "OFF", on, onToggle, fill = B.c.green)
    }
}
