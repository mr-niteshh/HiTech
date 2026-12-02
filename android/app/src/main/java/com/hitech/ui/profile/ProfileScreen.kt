package com.hitech.ui.profile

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

import com.hitech.utils.classLabel

/** Shared by teachers and students: profile details, change password, logout. */
@Composable
fun ProfileScreen(onLogout: () -> Unit, vm: ProfileViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var old by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var confirmLogout by remember { mutableStateOf(false) }

    BScreen("Profile") {
        val user = ui.user
        when {
            ui.loading -> LoadingBox()
            user == null -> ErrorBox(ui.error ?: "Could not load profile", vm::load)
            else -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(BDim.gutter),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                BCard(fill = B.c.pink) {
                    BText(user.fullName, style = BType.h2, color = B.c.onAccent)
                    BLabel("@${user.username} · ${user.role}", color = B.c.onAccent)
                    val label = user.classLabel()
                    if (label.isNotEmpty()) BText(label, style = BType.small, color = B.c.onAccent, modifier = Modifier.padding(top = 4.dp))
                    user.parentPhone?.let { BText("Parent phone: $it", style = BType.small, color = B.c.onAccent) }
                }

                BSectionTitle("Theme")
                val themeVm: com.hitech.ui.theme.ThemeViewModel = hiltViewModel()
                val themeId by themeVm.theme.collectAsStateWithLifecycle()
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(com.hitech.ui.theme.ThemeOptions) { t ->
                        val sw = com.hitech.ui.theme.paletteFor(t.id, false).header
                        BChip(t.label, themeId == t.id, { themeVm.set(t.id) }, fill = if (t.id == "classic") B.c.yellow else sw)
                    }
                }

                BSectionTitle("Change password")
                BField(old, { old = it }, "Current password", password = true)
                BField(new, { new = it }, "New password", password = true)
                BField(confirm, { confirm = it }, "Confirm new password", password = true)
                ui.formError?.let { BCard(fill = B.c.red, padding = 10.dp) { BText(it, style = BType.bodyBold, color = B.c.onAccent) } }
                ui.success?.let { BCard(fill = B.c.green, padding = 10.dp) { BText(it, style = BType.bodyBold, color = B.c.onAccent) } }
                BButton("Update password", { vm.changePassword(old, new, confirm) { old = ""; new = ""; confirm = "" } }, Modifier.fillMaxWidth(), loading = ui.saving)

                Spacer(Modifier.height(8.dp))
                BButton("Log out", { confirmLogout = true }, Modifier.fillMaxWidth(), fill = B.c.red)
            }
        }
    }

    if (confirmLogout) {
        ConfirmDialog("Log out?", "You will need your username and password to sign in again.", "Log out",
            onConfirm = { confirmLogout = false; onLogout() }, onDismiss = { confirmLogout = false })
    }
}
