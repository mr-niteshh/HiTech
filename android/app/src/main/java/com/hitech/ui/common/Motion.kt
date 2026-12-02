package com.hitech.ui.common

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** True while a bottom nav bar is visible (MainShell sets it); screens then skip the system-bar inset. */
val LocalHasBottomBar = compositionLocalOf { false }

/** Respects the system "remove animations" setting. */
@Composable
fun motionOn(): Boolean {
    val ctx = LocalContext.current
    return remember {
        runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
            .getOrDefault(true)
    }
}

/** List entrance: fades in and rises, staggered by [index] (only the first few items animate). */
@Composable
fun Modifier.rise(index: Int = 0): Modifier {
    if (index >= 8) return this
    val on = motionOn()
    var go by remember { mutableStateOf(!on) }
    LaunchedEffect(Unit) {
        if (on) { delay(index * 55L); go = true }
    }
    val a by animateFloatAsState(if (go) 1f else 0f, tween(if (on) 320 else 0, easing = FastOutSlowInEasing), label = "rise")
    return this.graphicsLayer { alpha = a; translationY = (1f - a) * 18.dp.toPx() }
}

/** Tile entrance: small springy scale-in, staggered by [index]. */
@Composable
fun Modifier.pop(index: Int = 0): Modifier {
    val on = motionOn()
    var go by remember { mutableStateOf(!on) }
    LaunchedEffect(Unit) {
        if (on) { delay(index * 50L); go = true }
    }
    val s by animateFloatAsState(
        if (go) 1f else 0.9f,
        if (on) spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium) else tween(0),
        label = "pop",
    )
    val a by animateFloatAsState(if (go) 1f else 0f, tween(if (on) 220 else 0), label = "popA")
    return this.graphicsLayer { scaleX = s; scaleY = s; alpha = a }
}

/** Animates from 0 to [target] the first time it is shown, then follows changes. */
@Composable
fun animatedNumber(target: Float): Float {
    val on = motionOn()
    var t by remember { mutableFloatStateOf(if (on) 0f else target) }
    LaunchedEffect(target) { t = target }
    val v by animateFloatAsState(t, tween(if (on) 900 else 0, easing = FastOutSlowInEasing), label = "num")
    return v
}
