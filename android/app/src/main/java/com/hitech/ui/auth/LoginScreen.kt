package com.hitech.ui.auth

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hitech.ui.common.BButton
import com.hitech.ui.common.BCard
import com.hitech.ui.common.BChip
import com.hitech.ui.common.BField
import com.hitech.ui.common.BLabel
import com.hitech.ui.common.BSmallButton
import com.hitech.ui.common.BText
import com.hitech.ui.theme.B
import com.hitech.ui.theme.BType

@Composable
fun LoginScreen(vm: LoginViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var showPassword by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(B.c.bg).statusBarsPadding(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BCard(fill = B.c.yellow, padding = 18.dp) {
                BLabel("School management", color = B.c.onAccent)
                BText("HiTech\nSchool", style = BType.big, color = B.c.onAccent)
            }
            BText("Sign in with the account your teacher created.", style = BType.small, color = B.c.muted)

            BField(
                value = ui.username, onChange = vm::onUsername, label = "Username",
                keyboard = KeyboardType.Ascii, enabled = !ui.loading,
            )
            BField(
                value = ui.password, onChange = vm::onPassword, label = "Password",
                keyboard = KeyboardType.Password, password = !showPassword, enabled = !ui.loading,
                imeAction = ImeAction.Done, onDone = { vm.login() },
                trailing = { BSmallButton(if (showPassword) "Hide" else "Show", { showPassword = !showPassword }) },
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BChip(if (ui.remember) "✓ Remember me" else "Remember me", ui.remember, { vm.onRemember(!ui.remember) }, fill = B.c.green)
            }
            if (ui.error != null) {
                BCard(fill = B.c.red, padding = 10.dp) { BText(ui.error!!, style = BType.bodyBold, color = B.c.onAccent) }
            }
            Spacer(Modifier.height(4.dp))
            BButton("Log in", vm::login, Modifier.fillMaxWidth(), loading = ui.loading)
        }
    }
}
