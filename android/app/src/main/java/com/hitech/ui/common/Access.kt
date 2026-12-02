package com.hitech.ui.common

import androidx.compose.runtime.compositionLocalOf

/** True for admin teachers (and students never reach admin-only screens). Set once in MainShell. */
val LocalIsAdmin = compositionLocalOf { true }
