package com.hitech.ui.teacher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hitech.ui.common.CredentialsDialog
import com.hitech.ui.common.ErrorBox
import com.hitech.ui.common.HiTechTopBar
import com.hitech.ui.common.LoadingBox

/** Used for both "add student" and "edit student" (decided by the nav argument `id`). */
@Composable
fun StudentFormScreen(onBack: () -> Unit, vm: StudentFormViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val f = ui.form
    LaunchedEffect(ui.done) { if (ui.done) onBack() }

    Scaffold(topBar = { HiTechTopBar(if (ui.isEdit) "Edit student" else "Add student", onBack) }) { padding ->
        when {
            ui.loading -> LoadingBox(Modifier.padding(padding))
            ui.isEdit && f.username.isEmpty() && ui.error != null ->
                ErrorBox(ui.error!!, vm::load, Modifier.padding(padding))
            else -> Column(
                Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Field("Full name", f.fullName) { v -> vm.change { it.copy(fullName = v) } }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Field("Class", f.className, Modifier.weight(1f)) { v -> vm.change { it.copy(className = v) } }
                    Field("Section", f.section, Modifier.weight(1f)) { v -> vm.change { it.copy(section = v) } }
                    Field("Roll no", f.rollNo, Modifier.weight(1f)) { v -> vm.change { it.copy(rollNo = v) } }
                }
                Field("Parent phone", f.parentPhone, keyboard = KeyboardType.Phone) { v ->
                    vm.change { it.copy(parentPhone = v) }
                }

                if (ui.isEdit) {
                    Text("Username: ${f.username} (cannot be changed)", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Field("Username (letters, digits, . _)", f.username, keyboard = KeyboardType.Ascii) { v ->
                        vm.change { it.copy(username = v) }
                    }
                    Field("Password (leave empty to auto-generate)", f.password, keyboard = KeyboardType.Ascii) { v ->
                        vm.change { it.copy(password = v) }
                    }
                }

                ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = vm::save, enabled = !ui.saving, modifier = Modifier.fillMaxWidth()) {
                    if (ui.saving) CircularProgressIndicator(strokeWidth = 2.dp)
                    else Text(if (ui.isEdit) "Save changes" else "Create student")
                }
            }
        }
    }

    ui.credentials?.let {
        CredentialsDialog("Student created", it, onDismiss = vm::credentialsShown)
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    keyboard: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = modifier,
    )
}
