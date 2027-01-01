package com.linute.linute.Compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.autoSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider

/**
 * One line to write sentences in, the same as an EditText without its line below. An error shows as
 * a red mark, and its words in a bubble under the mark while the field is in use.
 */
@Composable
fun TaptTextField(
    state: TextFieldState,
    hint: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    error: String? = null,
    onEdit: () -> Unit = {},
) {
    val accent = MaterialTheme.colorScheme.secondary
    val style = plainText(18.sp)
    // When Android makes the screen again, the field stays in use and the keyboard open. The saver
    // keeps a copy: without it, the old screen would still change the saved value as it goes away
    var inUse by rememberSaveable(stateSaver = autoSaver()) { mutableStateOf(false) }
    val wasInUse = remember { inUse }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (wasInUse) focus.requestFocus() }

    CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(accent, accent.copy(alpha = 0.4f))) {
        BasicTextField(
            state,
            modifier
                .focusRequester(focus)
                .onFocusChanged { inUse = it.isFocused }
                .semantics { if (error != null) error(error) },
            enabled = enabled,
            inputTransformation = InputTransformation { onEdit() },
            textStyle = style.copy(color = if (enabled) TEXT else TEXT_DISABLED),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(accent),
            decorator = { field ->
                Row {
                    // As wide as there is room, so English text is on the left on a phone in Arabic
                    Box(Modifier.weight(1f), propagateMinConstraints = true) {
                        // Always there, so TalkBack has a name for the field, but only seen while it is empty
                        Text(
                            hint,
                            Modifier.drawWithContent { if (state.text.isEmpty()) drawContent() },
                            maxLines = 1,
                            softWrap = false,
                            style = style.copy(color = HINT),
                        )
                        field()
                    }
                    if (error != null) {
                        Box(Modifier.align { size, space -> (space - size) / 2 }) {
                            ErrorMark()
                            if (inUse) ErrorBubble(error)
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun ErrorMark() = Canvas(Modifier.size(20.dp)) {
    drawCircle(RED, 9.8.dp.toPx())
    drawRect(Color.White, Offset(8.3.dp.toPx(), 4.2.dp.toPx()), Size(3.1.dp.toPx(), 6.5.dp.toPx()))
    drawRect(Color.White, Offset(8.3.dp.toPx(), 12.9.dp.toPx()), Size(3.1.dp.toPx(), 2.3.dp.toPx()))
}

@Composable
private fun ErrorBubble(text: String) {
    val density = LocalDensity.current
    Popup(remember(density) { UnderTheMark(density) }) {
        Text(
            text,
            Modifier
                .drawBehind {
                    val left = 4.dp.toPx()
                    val right = size.width - left
                    val red = 14.3.dp.toPx()
                    val dark = 16.dp.toPx()
                    val tip = if (layoutDirection == LayoutDirection.Rtl) 23.dp.toPx() else size.width - 23.dp.toPx()
                    val arrow = Path().apply {
                        moveTo(tip, 8.3.dp.toPx())
                        lineTo(tip + 5.dp.toPx(), red)
                        lineTo(tip - 5.dp.toPx(), red)
                        close()
                    }
                    drawPath(arrow, RED)
                    drawRect(RED, Offset(left, red), Size(right - left, dark - red))
                    drawRect(DARK, Offset(left, dark), Size(right - left, size.height - 6.dp.toPx() - dark))
                }
                .absolutePadding(left = 18.dp, top = 24.dp, right = 19.dp, bottom = 12.dp)
                .widthIn(max = 240.dp),
            style = plainText().copy(color = Color.White),
        )
    }
}

/** The tip of the bubble is below the middle of the mark. */
private class UnderTheMark(private val density: Density) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize,
    ): IntOffset = with(density) {
        val beside = 25.dp.roundToPx() - anchorBounds.width / 2
        val x = if (layoutDirection == LayoutDirection.Rtl) anchorBounds.left - beside
        else anchorBounds.right + beside - popupContentSize.width
        IntOffset(x, anchorBounds.bottom - 2.dp.roundToPx())
    }
}

private val TEXT = Color(0xDE000000)
private val TEXT_DISABLED = Color(0x42000000)
private val HINT = Color(0x99000000)
private val RED = Color(0xFFFF0030)
private val DARK = Color(0xE6000000)
