package com.linute.linute.MainContent.Settings

import android.graphics.Paint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linute.linute.Compose.SmallWheel
import com.linute.linute.Compose.TaptTextField
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.Compose.plainText
import com.linute.linute.R
import kotlin.math.roundToInt

/** The page for the bio, which the server calls status. */
class EditStatusFragment : EditProfilePage("Bio", isShownElsewhere = true) {

    @Composable
    override fun Page(isSaving: Boolean) = BioPage(saved.getString("status", "")!!, isSaving) { bio ->
        save(mapOf("status" to bio)) { putString("status", it.status) }
    }
}

private const val MAX_LETTERS = 200
private const val MAX_LINES = 5

@Composable
private fun BioPage(savedBio: String, isSaving: Boolean, onSave: (String) -> Unit) {
    val bio = rememberTextFieldState(savedBio)
    val isTooLong = bio.text.length > MAX_LETTERS
    var lines by remember { mutableIntStateOf(1) } // on this screen, with this font
    var isRefused by rememberSaveable { mutableStateOf(false) }
    var inUse by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val color = if (isTooLong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary

    fun save() {
        val text = bio.text.toString()
        if (isTooLong || lines > MAX_LINES) isRefused = true
        else if (text != savedBio) onSave(text)
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.padding(16.dp)) {
            val hint = stringResource(R.string.bio_hint)
            val isHintAbove = inUse || bio.text.isNotEmpty()
            Label(if (isHintAbove) hint else "", if (inUse || isTooLong) color else GRAY)
            TaptTextField(
                bio,
                hint,
                Modifier
                    .fillMaxWidth()
                    .onFocusChanged { inUse = it.isFocused }
                    // The one of a real keyboard. On the screen it writes a new line
                    .onPreviewKeyEvent { event -> (event.key == Key.Enter).also { if (it) keyboard?.hide() } },
                isLocked = isSaving,
                startsInUse = true,
                error = if (isRefused) "Must be less than 5 lines and less than 200 characters" else null,
                size = 14.sp,
                lines = 3,
                line = color,
                showsHint = !isHintAbove,
                onLines = { lines = it },
                onEdit = { isRefused = false },
            )
            val isLargeFont = LocalDensity.current.fontScale >= 1.3f
            Text(
                "%d/%d".format(bio.text.length, MAX_LETTERS),
                Modifier.align(Alignment.End).padding(horizontal = if (isLargeFont) 12.dp else 4.dp)
                    .padding(top = if (isLargeFont) 8.dp else 4.dp),
                style = plainText(if (isTooLong) 16.sp else 12.sp).copy(color = if (isTooLong) color else GRAY),
            )
        }
        if (isSaving) SmallWheel(Modifier.align(Alignment.BottomCenter)) else SaveButton(::save)
    }
}

/** Stands on the field: what is below the line of the letters reaches into it. */
@Composable
private fun Label(text: String, color: Color) = Text(
    text,
    Modifier
        .fillMaxWidth()
        .padding(horizontal = 4.dp)
        // The field has the same words for TalkBack
        .clearAndSetSemantics {}
        .layout { measurable, constraints ->
            val label = measurable.measure(constraints)
            val letters = -Paint().apply { textSize = 12.sp.toPx() }.ascent()
            layout(label.width, letters.toInt()) { label.place(0, letters.roundToInt() - label[FirstBaseline]) }
        },
    maxLines = 1,
    style = plainText(12.sp).copy(color = color),
)

private val GRAY = Color(0x99000000)

@Preview(showBackground = true, heightDp = 300)
@Composable
private fun BioPreview() {
    TaptTheme { BioPage("Hi there", isSaving = false) {} }
}
