package com.hitech.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.hitech.ui.theme.B
import com.hitech.ui.theme.BDim
import com.hitech.ui.theme.BType
import kotlin.math.roundToInt

/** Thick ink border + hard offset shadow, the signature Neo-Brutalist box. */
fun Modifier.brutalBox(
    fill: Color,
    ink: Color,
    radius: Dp = BDim.radius,
    border: Dp = BDim.border,
    shadow: Dp = BDim.shadow,
): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .drawBehind {
            if (shadow > 0.dp) {
                drawRoundRect(
                    color = ink,
                    topLeft = Offset(shadow.toPx(), shadow.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(radius.toPx()),
                )
            }
        }
        .background(fill, shape)
        .border(border, ink, shape)
}

// ---------------------------------------------------------------- cards / text

@Composable
fun BCard(
    modifier: Modifier = Modifier,
    fill: Color = B.c.surface,
    onClick: (() -> Unit)? = null,
    padding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ink = B.c.ink
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press = onClick != null && pressed
    val sink by animateDpAsState(if (press) 3.dp else 0.dp, tween(80), label = "cardPress")
    val base = modifier
        .fillMaxWidth()
        .padding(end = BDim.shadow, bottom = BDim.shadow) // room for the shadow
        .offset { IntOffset(sink.roundToPx(), sink.roundToPx()) }
        .brutalBox(fill, ink, shadow = BDim.shadow - sink)
    val clickable = if (onClick != null) {
        base.clickable(interactionSource = source, indication = null, onClick = onClick)
    } else base
    Column(clickable.padding(padding), content = content)
}

@Composable
fun BText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = BType.body,
    color: Color = B.c.ink,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(text, modifier = modifier, style = style, color = color, textAlign = align, maxLines = maxLines)
}

/** Small mono uppercase label. */
@Composable
fun BLabel(text: String, modifier: Modifier = Modifier, color: Color = B.c.muted) {
    Text(text.uppercase(), modifier = modifier, style = BType.label, color = color)
}

@Composable
fun BTag(text: String, fill: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(fill, RoundedCornerShape(6.dp))
            .border(2.dp, B.c.ink, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) { Text(text.uppercase(), style = BType.label, color = B.c.onAccent) }
}

// ---------------------------------------------------------------- buttons

@Composable
fun BButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = B.c.yellow,
    enabled: Boolean = true,
    loading: Boolean = false,
    flat: Boolean = false, // no shadow: used inside a BDock
) {
    val ink = B.c.ink
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press = pressed && enabled && !loading && !flat
    val sink by animateDpAsState(if (press) 4.dp else 0.dp, tween(80), label = "btnPress")
    val bg = if (enabled) fill else B.c.muted.copy(alpha = 0.35f)
    val room = if (flat) 0.dp else BDim.shadow
    Box(
        modifier
            .padding(end = room, bottom = room)
            .offset { IntOffset(sink.roundToPx(), sink.roundToPx()) }
            .brutalBox(bg, ink, shadow = if (flat) 0.dp else BDim.shadow - sink)
            .clickable(
                interactionSource = source, indication = null, enabled = enabled && !loading, onClick = onClick,
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 3.dp, color = B.c.onAccent)
        } else {
            Text(text.uppercase(), style = BType.button, color = B.c.onAccent, textAlign = TextAlign.Center)
        }
    }
}

/** Floating bottom bar for a screen's main action (e.g. Save): clear of the gesture bar, shadow fully visible. */
@Composable
fun BDock(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Box(modifier.fillMaxWidth().padding(top = 6.dp, end = BDim.shadow, bottom = BDim.shadow)) {
        Row(
            Modifier.fillMaxWidth().brutalBox(B.c.surface, B.c.ink, radius = 16.dp).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

/** Compact bordered button without a shadow, for inline use inside cards. */
@Composable
fun BSmallButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, fill: Color = B.c.surface, enabled: Boolean = true) {
    Box(
        modifier
            .background(if (enabled) fill else B.c.muted.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
            .border(2.dp, B.c.ink, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 36.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = BType.bodyBold, color = if (fill == B.c.surface) B.c.ink else B.c.onAccent, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
}

@Composable
fun BChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, fill: Color = B.c.yellow) {
    val bg = if (selected) fill else B.c.surface
    Box(
        modifier
            .background(bg, RoundedCornerShape(50))
            .border(2.dp, B.c.ink, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .heightIn(min = 36.dp)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = BType.bodyBold, color = if (selected) B.c.onAccent else B.c.ink) }
}

// ---------------------------------------------------------------- inputs

@Composable
fun BField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    enabled: Boolean = true,
    placeholder: String = "",
    imeAction: ImeAction = ImeAction.Next,
    onDone: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(modifier) {
        BLabel(label, Modifier.padding(bottom = 4.dp), color = B.c.ink)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            enabled = enabled,
            singleLine = singleLine,
            minLines = minLines,
            textStyle = BType.body.copy(color = B.c.ink),
            cursorBrush = SolidColor(B.c.ink),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = imeAction),
            keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(B.c.surface, RoundedCornerShape(8.dp))
                        .border(BDim.border, B.c.ink, RoundedCornerShape(8.dp))
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(placeholder, style = BType.body, color = B.c.muted)
                        }
                        inner()
                    }
                    if (trailing != null) trailing()
                }
            },
        )
    }
}

// ---------------------------------------------------------------- layout

/** Centers content and caps its width so phones, foldables and tablets all look right. */
@Composable
fun CenteredContent(modifier: Modifier = Modifier, fillHeight: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val inner = Modifier.widthIn(max = BDim.maxContent).fillMaxWidth()
        Box(if (fillHeight) inner.fillMaxHeight() else inner, content = content)
    }
}

@Composable
fun BTopBar(title: String, onBack: (() -> Unit)? = null, actions: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().background(B.c.header)) {
        CenteredContent(Modifier.fillMaxWidth().heightIn(min = 38.dp), fillHeight = false) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = BDim.gutter, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) BBackButton(onBack, Modifier.padding(end = 10.dp))
                Text(
                    title.uppercase(), style = BType.h3.copy(fontSize = 14.sp, lineHeight = 18.sp), color = B.c.onHeader, maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                if (actions != null) actions()
            }
        }
        Box(Modifier.fillMaxWidth().height(BDim.border).background(B.c.ink))
    }
}

/** Round back button with a chevron, hard shadow and ink border. */
@Composable
fun BBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ink = B.c.ink
    Box(
        modifier
            .size(32.dp)
            .drawBehind { drawCircle(ink, radius = size.minDimension / 2f, center = Offset(size.width / 2f + 2.dp.toPx(), size.height / 2f + 2.dp.toPx())) }
            .background(B.c.surface, androidx.compose.foundation.shape.CircleShape)
            .border(2.dp, ink, androidx.compose.foundation.shape.CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text("‹", style = BType.h2.copy(fontSize = 22.sp, lineHeight = 22.sp), color = B.c.ink, modifier = Modifier.padding(bottom = 2.dp)) }
}

/** Standard screen: yellow title bar + scrollable-by-caller content, width capped on big screens. */
@Composable
fun BScreen(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
    snackbar: (@Composable () -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Column(modifier.fillMaxSize().background(B.c.bg)) {
        BTopBar(title, onBack, actions)
        val hasBar = LocalHasBottomBar.current
        Box(
            Modifier.weight(1f).fillMaxWidth()
                .then(if (hasBar) Modifier else Modifier.navigationBarsPadding().padding(bottom = 10.dp)),
        ) {
            CenteredContent(Modifier.fillMaxSize(), content = content)
            if (snackbar != null) Box(Modifier.align(Alignment.BottomCenter).padding(12.dp)) { snackbar() }
        }
    }
}

@Composable
fun BProgress(fraction: Float, modifier: Modifier = Modifier, fill: Color = B.c.green) {
    val f = animatedNumber(fraction.coerceIn(0f, 1f))
    Box(
        modifier
            .fillMaxWidth()
            .height(18.dp)
            .background(B.c.surface, RoundedCornerShape(9.dp))
            .border(2.dp, B.c.ink, RoundedCornerShape(9.dp))
            .padding(2.dp),
    ) {
        if (f > 0.01f) {
            Box(Modifier.fillMaxWidth(f).fillMaxSize().background(fill, RoundedCornerShape(6.dp)))
        }
    }
}

@Composable
fun BStat(label: String, value: String, fill: Color, modifier: Modifier = Modifier) {
    BCard(modifier, fill = fill) {
        Text(value, style = BType.h1, color = B.c.onAccent)
        BLabel(label, color = B.c.onAccent)
    }
}

@Composable
fun BSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = BType.h3.copy(fontSize = 13.sp, letterSpacing = 0.4.sp), color = B.c.ink, modifier = modifier.padding(top = 6.dp, bottom = 2.dp))
}

// ---------------------------------------------------------------- states

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = B.c.ink, strokeWidth = 4.dp)
    }
}

@Composable
fun ErrorBox(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BCard(fill = B.c.red) {
            Text(message, style = BType.bodyBold, color = B.c.onAccent, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(16.dp))
        BButton("Retry", onRetry)
    }
}

@Composable
fun EmptyBox(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        BCard(fill = B.c.surface) {
            Text(text, style = BType.body, color = B.c.ink, textAlign = TextAlign.Center)
        }
    }
}

/** Renders loading / error / content for a [Load] state. */
@Composable
fun <T> LoadView(state: Load<T>, onRetry: () -> Unit, content: @Composable (T) -> Unit) {
    val d = state.data
    when {
        d != null -> content(d)
        state.loading -> LoadingBox()
        else -> ErrorBox(state.error ?: "Something went wrong", onRetry)
    }
}

// ---------------------------------------------------------------- dialogs

@Composable
fun BDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmText: String? = null,
    onConfirm: (() -> Unit)? = null,
    dismissText: String = "Cancel",
    confirmEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Box(Modifier.padding(end = BDim.shadow, bottom = BDim.shadow)) {
            Column(
                Modifier
                    .widthIn(max = 420.dp)
                    .brutalBox(B.c.surface, B.c.ink)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(title.uppercase(), style = BType.h3, color = B.c.ink)
                content()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                    BSmallButton(dismissText, onDismiss)
                    if (confirmText != null && onConfirm != null) {
                        BSmallButton(confirmText, onConfirm, fill = B.c.yellow, enabled = confirmEnabled)
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    BDialog(title, onDismiss, confirmText, onConfirm) { BText(message) }
}

@Composable
fun BSnackbar(message: String) {
    Box(Modifier.padding(end = BDim.shadow, bottom = BDim.shadow)) {
        Box(Modifier.brutalBox(B.c.ink, B.c.ink, shadow = 3.dp).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(message, style = BType.bodyBold, color = B.c.bg)
        }
    }
}

/** Keeps the page above the keyboard. */
fun Modifier.keyboardSafe(): Modifier = this.imePadding()
