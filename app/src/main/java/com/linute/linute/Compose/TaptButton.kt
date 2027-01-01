package com.linute.linute.Compose

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/** The gray button with capital letters that an old screen gets from a plain Button. */
@Composable
fun TaptButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val height by animateDpAsState(if (!enabled) 0.dp else if (pressed) 6.dp else 2.dp, tween(100))

    Box(
        modifier
            .defaultMinSize(88.dp, 48.dp)
            .clickable(interactions, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp.wholePixels())
            .shadow(height, RoundedCornerShape(2.dp), clip = true)
            .background(Color(0xFFD6D7D7))
            .indication(interactions, ripple(color = Color.Black))
            .padding(horizontal = 8.dp, vertical = 4.dp.wholePixels()),
        // The same as a TextView, which takes an even width to find the middle
        contentAlignment = { size, space, _ ->
            IntOffset((space.width - (size.width - 1) / 2 * 2) / 2, (space.height - size.height) / 2)
        },
    ) {
        Text(
            text.toUpperCase(Locale.current),
            // TalkBack would spell some words in capital letters
            Modifier.clearAndSetSemantics { this.text = AnnotatedString(text) },
            style = plainText().copy(
                color = if (enabled) Color(0xDE000000) else Color(0x42000000),
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}

/** The old views leave out what is less than a pixel. */
@Composable
internal fun Dp.wholePixels() = with(LocalDensity.current) { toPx().toInt().toDp() }
