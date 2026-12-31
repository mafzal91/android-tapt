package com.linute.linute.Compose

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt

/**
 * The thin gray bar of Android's ScrollView, which Compose doesn't draw. It shows when the screen
 * opens and while it scrolls, and then fades. Goes before verticalScroll().
 */
@Composable
fun Modifier.scrollBar(state: ScrollState): Modifier {
    val alpha = remember { Animatable(1f) }
    LaunchedEffect(state) {
        var shownFor = 1600L // four times as long when the screen opens
        snapshotFlow { state.value }.collectLatest {
            alpha.snapTo(1f)
            delay(shownFor)
            shownFor = 400L
            alpha.animateTo(0f, tween(250, easing = LinearEasing))
        }
    }
    return drawWithContent {
        drawContent()
        val hidden = state.maxValue
        if (hidden == 0 || hidden == Int.MAX_VALUE) return@drawWithContent
        val width = 4.dp.toPx()
        val length = (size.height * size.height / (size.height + hidden)).roundToInt().toFloat()
        val top = ((size.height - length) * state.value / hidden).roundToInt().toFloat()
        val left = if (layoutDirection == LayoutDirection.Rtl) 0f else size.width - width.roundToInt()
        drawRect(BAR, Offset(left, top), Size(width.roundToInt().toFloat(), length), alpha.value)
    }
}

private val BAR = Color(0x4F000000)
