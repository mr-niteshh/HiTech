package com.hitech.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hitech.ui.theme.B
import com.hitech.ui.theme.BDim
import com.hitech.ui.theme.BType
import kotlinx.coroutines.delay

/** Slim greeting strip that slides in under the header and hides itself after a few seconds. */
@Composable
fun WelcomeBanner(title: String, subtitle: String, visible: Boolean, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    LaunchedEffect(visible) {
        if (visible) {
            delay(3500)
            onDismiss()
        }
    }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
    ) {
        Row(
            Modifier
                .padding(start = 12.dp, end = 12.dp + BDim.shadow, top = 8.dp, bottom = BDim.shadow)
                .brutalBox(B.c.surface, B.c.ink, radius = 12.dp, border = 2.dp, shadow = 3.dp)
                .clickable(onClick = onDismiss)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("👋", style = BType.h2)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                BText(title, style = BType.bodyBold, maxLines = 1)
                BText(subtitle, style = BType.small, color = B.c.muted, maxLines = 1)
            }
            Text("✕", style = BType.label, color = B.c.muted)
        }
    }
}
