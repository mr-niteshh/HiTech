package com.hitech.ui.fees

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
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hitech.data.remote.FeeRowDto
import com.hitech.data.remote.FeeStatusDto
import com.hitech.data.remote.PaymentDto
import com.hitech.data.remote.PaymentRequest
import com.hitech.data.repository.SchoolRepository
import com.hitech.domain.Resource
import com.hitech.ui.attendance.DateStepper
import com.hitech.ui.common.*
import com.hitech.ui.theme.B
import com.hitech.ui.theme.BDim
import com.hitech.ui.theme.BType
import com.hitech.utils.Dates
import com.hitech.utils.rupees
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OverviewUi(val rows: Load<List<FeeRowDto>> = Load(), val onlyDue: Boolean = false, val cls: String? = null, val classes: List<String> = emptyList())

@HiltViewModel
class FeeOverviewViewModel @Inject constructor(private val repo: SchoolRepository) : ViewModel() {
    private val _ui = MutableStateFlow(OverviewUi())
    val ui: StateFlow<OverviewUi> = _ui.asStateFlow()

    fun load() {
        val s = _ui.value
        viewModelScope.launch {
            (repo.classes() as? Resource.Success)?.let { c -> _ui.update { it.copy(classes = c.data) } }
            val r = repo.feeOverview(s.cls, s.onlyDue)
            _ui.update { it.copy(rows = it.rows.with(r)) }
        }
    }
    fun setCls(c: String?) { _ui.update { it.copy(cls = c) }; load() }
    fun setOnlyDue(v: Boolean) { _ui.update { it.copy(onlyDue = v) }; load() }
}

@Composable
fun FeeOverviewScreen(onBack: () -> Unit, onOpen: (String) -> Unit, vm: FeeOverviewViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.load() }
    BScreen("Fees", onBack = onBack) {
        Column(Modifier.fillMaxSize().padding(horizontal = BDim.gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.height(2.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { BChip("All classes", ui.cls == null, { vm.setCls(null) }, fill = B.c.blue) }
                items(ui.classes) { c -> BChip("Class $c", ui.cls == c, { vm.setCls(c) }, fill = B.c.blue) }
            }
            Row { BChip(if (ui.onlyDue) "Showing: dues only" else "Show dues only", ui.onlyDue, { vm.setOnlyDue(!ui.onlyDue) }, fill = B.c.red) }
            Box(Modifier.weight(1f)) {
                LoadView(ui.rows, vm::load) { rows ->
                    if (rows.isEmpty()) EmptyBox("No students found.") else
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(rows, key = { it.studentId }) { r ->
                                BCard(fill = B.c.surface, onClick = { onOpen(r.studentId) }, padding = 10.dp) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            BText(r.fullName, style = BType.bodyBold, maxLines = 1)
                                            BLabel("Class ${r.className}-${r.section} · Roll ${r.rollNo}")
                                        }
                                        BTag(if (r.due > 0) "Due ${r.due.rupees()}" else if (r.total > 0) "Paid" else "Not set", if (r.due > 0) B.c.red else if (r.total > 0) B.c.green else B.c.yellow)
                                    }
                                }
                            }
                        }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- one student's fees

data class FeeUi(val fee: Load<FeeStatusDto> = Load(), val message: String? = null)

@HiltViewModel
class FeeViewModel @Inject constructor(saved: SavedStateHandle, private val repo: SchoolRepository) : ViewModel() {
    private val id: String? = saved["id"] // null => student looking at own fees
    val teacher = id != null
    private val _ui = MutableStateFlow(FeeUi())
    val ui: StateFlow<FeeUi> = _ui.asStateFlow()
    init { load() }

    fun load() {
        viewModelScope.launch {
            val r = if (id == null) repo.myFees() else repo.studentFees(id)
            _ui.update { it.copy(fee = it.fee.with(r)) }
        }
    }

    private fun apply(r: Resource<FeeStatusDto>, ok: String) = _ui.update {
        when (r) {
            is Resource.Success -> it.copy(fee = Load(r.data, false), message = ok)
            is Resource.Error -> it.copy(message = r.message)
        }
    }

    fun setTotal(v: String) {
        val t = v.toDoubleOrNull()
        if (id == null) return
        if (t == null || t < 0) { _ui.update { it.copy(message = "Enter a valid amount") }; return }
        viewModelScope.launch { apply(repo.setFeeTotal(id, t), "Total fee updated") }
    }

    fun addPayment(amount: String, date: String, note: String) {
        val a = amount.toDoubleOrNull()
        if (id == null) return
        if (a == null || a <= 0) { _ui.update { it.copy(message = "Enter a valid amount") }; return }
        if (!Dates.isValidDate(date)) { _ui.update { it.copy(message = "Invalid date") }; return }
        viewModelScope.launch { apply(repo.addPayment(id, PaymentRequest(a, date, note.trim().ifEmpty { null })), "Payment recorded") }
    }

    fun deletePayment(p: PaymentDto) {
        if (id == null) return
        viewModelScope.launch { apply(repo.deletePayment(id, p.id), "Payment removed") }
    }

    fun consumeMessage() = _ui.update { it.copy(message = null) }
}

@Composable
fun FeeDetailScreen(onBack: () -> Unit, vm: FeeViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var showTotal by remember { mutableStateOf(false) }
    var showPay by remember { mutableStateOf(false) }
    var delPay by remember { mutableStateOf<PaymentDto?>(null) }
    var receipt by remember { mutableStateOf<Pair<FeeStatusDto, PaymentDto>?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.load() }

    BScreen("Fees", onBack = onBack, snackbar = { Toast(ui.message, vm::consumeMessage) }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(BDim.gutter), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            LoadView(ui.fee, vm::load) { f ->
                BCard(fill = B.c.blue) {
                    BText(f.student.fullName, style = BType.h2, color = B.c.onAccent)
                    BLabel("Class ${f.student.className.orEmpty()}-${f.student.section.orEmpty()}", color = B.c.onAccent)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BStat("Total", f.total.rupees(), B.c.yellow, Modifier.weight(1f))
                    BStat("Paid", f.paid.rupees(), B.c.green, Modifier.weight(1f))
                }
                BStat(if (f.due > 0) "Due" else "No dues", f.due.rupees(), if (f.due > 0) B.c.red else B.c.green, Modifier.fillMaxWidth())
                BProgress(if (f.total > 0) (f.paid / f.total).toFloat() else 0f)
                if (vm.teacher) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BButton("Set total", { showTotal = true }, Modifier.weight(1f), fill = B.c.surface)
                        BButton("+ Payment", { showPay = true }, Modifier.weight(1f))
                    }
                }
                BSectionTitle("Payment history")
                if (f.payments.isEmpty()) BCard { BText("No payments yet.") }
                f.payments.forEach { p ->
                    BCard(fill = B.c.surface, padding = 10.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                BText(p.amount.rupees(), style = BType.h3)
                                BLabel(Dates.pretty(p.date) + (p.note?.let { " · $it" } ?: ""))
                            }
                            BSmallButton("Receipt", { receipt = f to p }, fill = B.c.purple)
                            if (vm.teacher) BSmallButton("Remove", { delPay = p }, Modifier.padding(start = 6.dp), fill = B.c.red)
                        }
                    }
                }
            }
        }
    }

    if (showTotal) {
        var v by remember { mutableStateOf(ui.fee.data?.total?.toLong()?.toString().orEmpty()) }
        BDialog("Total fee", { showTotal = false }, "Save", { vm.setTotal(v); showTotal = false }) {
            BField(v, { v = it }, "Amount (₹)", keyboard = KeyboardType.Number)
        }
    }
    if (showPay) {
        var amt by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var date by remember { mutableStateOf(Dates.today()) }
        BDialog("Record payment", { showPay = false }, "Add", { vm.addPayment(amt, date, note); showPay = false }) {
            BField(amt, { amt = it }, "Amount (₹)", keyboard = KeyboardType.Number)
            DateStepper(date, { date = it })
            BField(note, { note = it }, "Note (optional)")
        }
    }
    receipt?.let { (fee, pay) ->
        BDialog("Receipt · ${pay.amount.rupees()}", { receipt = null }, "Share", {
            runCatching { com.hitech.utils.Exports.share(context, com.hitech.utils.Exports.receiptPdf(context, fee, pay), "application/pdf") }
            receipt = null
        }) {
            BText("${fee.student.fullName} · ${Dates.pretty(pay.date)}")
            BButton("Open PDF", {
                runCatching { com.hitech.utils.Exports.view(context, com.hitech.utils.Exports.receiptPdf(context, fee, pay), "application/pdf") }
                receipt = null
            }, Modifier.fillMaxWidth(), fill = B.c.green)
        }
    }
    delPay?.let { p -> ConfirmDialog("Remove payment?", "${p.amount.rupees()} on ${Dates.short(p.date)} will be deleted.", "Remove", { delPay = null; vm.deletePayment(p) }, { delPay = null }) }
}
