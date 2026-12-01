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

/** Used for both "add student" and "edit student" (decided by the nav argument `id`). */
@Composable
fun StudentFormScreen(onBack: () -> Unit, vm: StudentFormViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val f = ui.form
    LaunchedEffect(ui.done) { if (ui.done) onBack() }

    BScreen(if (ui.isEdit) "Edit student" else "Add student", onBack = onBack) {
        when {
            ui.loading -> LoadingBox()
            ui.isEdit && f.username.isEmpty() && ui.error != null -> ErrorBox(ui.error!!, vm::load)
            else -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(BDim.gutter),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                BField(f.fullName, { v -> vm.change { it.copy(fullName = v) } }, "Full name")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BField(f.className, { v -> vm.change { it.copy(className = v) } }, "Class", Modifier.weight(1f))
                    BField(f.section, { v -> vm.change { it.copy(section = v) } }, "Section", Modifier.weight(1f))
                    BField(f.rollNo, { v -> vm.change { it.copy(rollNo = v) } }, "Roll no", Modifier.weight(1f))
                }
                BField(f.parentPhone, { v -> vm.change { it.copy(parentPhone = v) } }, "Parent phone", keyboard = KeyboardType.Phone)
                if (ui.isEdit) {
                    BText("Username: ${f.username} (cannot be changed)", style = BType.small, color = B.c.muted)
                } else {
                    BField(f.username, { v -> vm.change { it.copy(username = v) } }, "Username (letters, digits, . _)", keyboard = KeyboardType.Ascii)
                    BField(f.password, { v -> vm.change { it.copy(password = v) } }, "Password (empty = auto-generate)", keyboard = KeyboardType.Ascii)
                }
                ui.error?.let { BCard(fill = B.c.red, padding = 10.dp) { BText(it, style = BType.bodyBold, color = B.c.onAccent) } }
                BButton(if (ui.isEdit) "Save changes" else "Create student", vm::save, Modifier.fillMaxWidth(), loading = ui.saving)
            }
        }
    }

    ui.credentials?.let { CredentialsDialog("Student created", it, onDismiss = vm::credentialsShown) }
}
