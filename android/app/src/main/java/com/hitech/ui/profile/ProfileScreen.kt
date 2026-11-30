package com.hitech.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hitech.ui.common.ConfirmDialog
import com.hitech.ui.common.ErrorBox
import com.hitech.ui.common.HiTechTopBar
import com.hitech.ui.common.LoadingBox
import com.hitech.utils.classLabel

/** Shared by teachers and students: profile details, change password, logout. */
@Composable
fun ProfileScreen(onLogout: () -> Unit, vm: ProfileViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var old by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var confirmLogout by remember { mutableStateOf(false) }

    Scaffold(topBar = { HiTechTopBar("Profile") }) { padding ->
        val user = ui.user
        when {
            ui.loading -> LoadingBox(Modifier.padding(padding))
            user == null -> ErrorBox(ui.error ?: "Could not load profile", vm::load, Modifier.padding(padding))
            else -> Column(
                Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(user.fullName, style = MaterialTheme.typography.titleLarge)
                        Text("@${user.username} • ${user.role.replaceFirstChar { it.uppercase() }}")
                        val label = user.classLabel()
                        if (label.isNotEmpty()) Text(label)
                        user.parentPhone?.let { Text("Parent phone: $it") }
                    }
                }

                Text("Change password", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(old, { old = it }, label = { Text("Current password") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(new, { new = it }, label = { Text("New password") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(confirm, { confirm = it }, label = { Text("Confirm new password") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                ui.formError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                ui.success?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                Button(
                    onClick = { vm.changePassword(old, new, confirm) { old = ""; new = ""; confirm = "" } },
                    enabled = !ui.saving,
                    modifier = Modifier.fillMaxWidth(),
                ) { if (ui.saving) CircularProgressIndicator(strokeWidth = 2.dp) else Text("Update password") }

                HorizontalDivider()
                OutlinedButton(onClick = { confirmLogout = true }, modifier = Modifier.fillMaxWidth()) { Text("Log out") }
            }
        }
    }

    if (confirmLogout) {
        ConfirmDialog("Log out?", "You will need your username and password to sign in again.", "Log out",
            onConfirm = { confirmLogout = false; onLogout() }, onDismiss = { confirmLogout = false })
    }
}
