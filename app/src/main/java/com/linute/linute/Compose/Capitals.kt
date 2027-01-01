package com.linute.linute.Compose

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow

/** Seen in capitals, and read aloud as it was written. */
@Composable
internal fun Capitals(words: String, style: TextStyle, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    Text(
        words.uppercase(LocalConfiguration.current.locales[0]),
        modifier.clearAndSetSemantics { text = AnnotatedString(words) },
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = style,
    )
}
