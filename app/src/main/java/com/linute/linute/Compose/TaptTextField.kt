package com.linute.linute.Compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.delete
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
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * A place to write in, the same as an EditText. A text that is higher than the field scrolls. An
 * error shows as a red mark, and its words in a bubble under the mark while the field is in use.
 *
 * @param isLocked nothing can be written for now, but it looks as before
 * @param startsInUse the cursor is in it from the start, but the keyboard waits for a tap
 * @param lines how many lines it is high, with the text in the middle. Without it, the text starts at the top
 * @param maxLetters what comes after that is left out
 * @param line the color of the line below while the field is in use. Without one it has no line and
 *   no space around the text
 * @param showsHint for a field that has its hint above it
 */
@Composable
fun TaptTextField(
    state: TextFieldState,
    hint: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLocked: Boolean = false,
    startsInUse: Boolean = false,
    error: String? = null,
    size: TextUnit = 18.sp,
    lines: Int? = null,
    maxLetters: Int = Int.MAX_VALUE,
    capitals: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    line: Color? = null,
    showsHint: Boolean = true,
    onLines: (Int) -> Unit = {},
    onEdit: () -> Unit = {},
) {
    val accent = MaterialTheme.colorScheme.secondary
    val style = plainText(size)
    // When Android makes the screen again, the field stays in use and the keyboard open. The saver
    // keeps a copy: without it, the old screen would still change the saved value as it goes away
    var inUse by rememberSaveable(stateSaver = autoSaver()) { mutableStateOf(false) }
    val wasInUse = remember { inUse }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (wasInUse || startsInUse) focus.requestFocus() }

    val touches = remember { MutableInteractionSource() }
    var wasTapped by rememberSaveable { mutableStateOf(false) }
    var keyboardWaits by remember { mutableStateOf(startsInUse && !wasTapped) }
    LaunchedEffect(touches) { touches.interactions.collect { if (it is PressInteraction) wasTapped = true } }

    CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(accent, accent.copy(alpha = 0.4f))) {
        BasicTextField(
            state,
            modifier
                .focusRequester(focus)
                .onFocusChanged {
                    if (inUse && !it.isFocused) keyboardWaits = false
                    inUse = it.isFocused
                }
                .semantics {
                    if (error != null) error(error)
                    // A tap with TalkBack doesn't open a keyboard that waits
                    if (keyboardWaits) onClick { keyboardWaits = false; focus.requestFocus() }
                },
            enabled = enabled && !isLocked,
            inputTransformation = InputTransformation { cutTo(maxLetters); onEdit() },
            textStyle = style.copy(color = if (enabled) TEXT else TEXT_DISABLED),
            keyboardOptions = KeyboardOptions(
                capitalization = capitals,
                autoCorrectEnabled = false,
                imeAction = if (lines == 1) ImeAction.Done else ImeAction.Unspecified,
                showKeyboardOnFocus = !keyboardWaits,
            ),
            lineLimits = when (lines) {
                null -> TextFieldLineLimits.Default
                1 -> TextFieldLineLimits.SingleLine
                else -> TextFieldLineLimits.MultiLine(maxHeightInLines = lines)
            },
            onTextLayout = { layout -> layout()?.let { onLines(it.lineCount) } },
            interactionSource = touches,
            cursorBrush = SolidColor(accent),
            decorator = { field ->
                Row(if (line != null) Modifier.line(if (inUse) line else HINT, if (inUse) 2.dp else 1.dp) else Modifier) {
                    // As wide as there is room, so English text is on the left on a phone in Arabic
                    Box(Modifier.weight(1f), if (lines == null) Alignment.TopStart else Middle, propagateMinConstraints = lines == null) {
                        // Makes room for all lines
                        if (lines != null) Text("\n".repeat(lines - 1), Modifier.clearAndSetSemantics {}, style = style)
                        // Always there, so TalkBack has a name for the field, but only seen while it is empty
                        Text(
                            hint,
                            Modifier.fillMaxWidth().drawWithContent { if (showsHint && state.text.isEmpty()) drawContent() },
                            maxLines = lines ?: Int.MAX_VALUE,
                            style = style.copy(color = HINT),
                        )
                        Box(Modifier.fillMaxWidth(), propagateMinConstraints = true) { field() }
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

/** As many of the new letters as there is room for, also in the middle of the text. The cursor is behind them. */
private fun TextFieldBuffer.cutTo(max: Int) {
    if (length <= max) return
    val end = selection.end
    var start = (end - (length - max)).coerceAtLeast(0)
    if (start > 0 && charAt(start - 1).isHighSurrogate()) start-- // not half an emoji
    delete(start, end)
}

/** The line of an EditText, and the space it keeps around the text. */
@Composable
private fun Modifier.line(color: Color, thickness: Dp) = this
    .drawBehind {
        val side = 4.dp.toPx().roundToInt().toFloat()
        val top = size.height - 7.dp.toPx().toInt() - 2.dp.toPx()
        drawRect(color, Offset(side, top), Size(size.width - 2 * side, thickness.toPx()))
    }
    .padding(start = 4.dp, top = 10.dp.wholePixels(), end = 4.dp, bottom = 11.dp.wholePixels())

/** Android leaves out half a pixel, Compose would go up. */
private val Middle = Alignment { size, space, _ -> IntOffset(0, (space.height - size.height) / 2) }

@Composable
private fun ErrorMark() = Canvas(Modifier.size(20.dp)) {
    drawCircle(RED, 9.8.dp.toPx())
    drawRect(Color.White, Offset(8.3.dp.toPx(), 4.2.dp.toPx()), Size(3.1.dp.toPx(), 6.5.dp.toPx()))
    drawRect(Color.White, Offset(8.3.dp.toPx(), 12.9.dp.toPx()), Size(3.1.dp.toPx(), 2.3.dp.toPx()))
}

@Composable
private fun ErrorBubble(text: String) {
    val density = LocalDensity.current
    val style = plainText().copy(color = Color.White)
    val simple = style.copy(lineBreak = LineBreak.Simple)
    // Only as wide as the longest line, and the space at its end
    val measurer = rememberTextMeasurer()
    val words = measurer.measure(text, simple, constraints = Constraints(maxWidth = with(density) { 240.dp.roundToPx() }))
    val longest = (0 until words.lineCount).maxOf { words.getLineRight(it) - words.getLineLeft(it) }
    val width = ceil(longest) + if (words.lineCount > 1) measurer.measure(" ", style).size.width else 0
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
                .width(with(density) { width.toDp() }),
            style = style,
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
