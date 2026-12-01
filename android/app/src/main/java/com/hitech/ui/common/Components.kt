package com.hitech.ui.common

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hitech.domain.model.Credentials
import com.hitech.ui.theme.B
import com.hitech.ui.theme.BType

/** Shown once after creating a student / resetting a password (the server never stores plain text). */
@Composable
fun CredentialsDialog(title: String, credentials: Credentials, onDismiss: () -> Unit) {
    val context = LocalContext.current
    BDialog(title = title, onDismiss = onDismiss, confirmText = "Done", onConfirm = onDismiss, dismissText = "Close") {
        BCard(fill = B.c.yellow) {
            BLabel("Username", color = B.c.onAccent)
            BText(credentials.username, style = BType.h3, color = B.c.onAccent)
            BLabel("Password", Modifier.padding(top = 8.dp), color = B.c.onAccent)
            BText(credentials.password, style = BType.h3, color = B.c.onAccent)
        }
        BText(
            "Copy or write this down now. For safety the password cannot be shown again; you can only reset it.",
            style = BType.small, color = B.c.muted,
        )
        BSmallButton("Copy to clipboard", onClick = {
            val text = "Username: ${credentials.username}\nPassword: ${credentials.password}"
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("credentials", text))
        })
    }
}

