package com.hitech.ui.attendance

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hitech.ui.theme.B

/** Ink border that is only visible when [visible]. */
@Composable
internal fun Modifier.androidBorder(visible: Boolean): Modifier =
    this.border(2.dp, if (visible) B.c.ink else B.c.ink.copy(alpha = 0.25f), RoundedCornerShape(8.dp))

internal fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

@Suppress("unused")
private val transparent = Color.Transparent
