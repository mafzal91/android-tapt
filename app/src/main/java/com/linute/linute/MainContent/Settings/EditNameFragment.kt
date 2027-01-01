package com.linute.linute.MainContent.Settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linute.linute.Compose.SmallWheel
import com.linute.linute.Compose.TaptTextField
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.Utils

class EditNameFragment : EditProfilePage("Name", isShownElsewhere = true) {

    @Composable
    override fun Page(isSaving: Boolean) = NamePage(name("firstName"), name("lastName"), isSaving, ::save)

    private fun name(key: String) = saved.getString(key, "")!!

    private fun save(first: String, last: String) = save(mapOf("firstName" to first, "lastName" to last)) {
        putString("firstName", it.firstName)
        putString("lastName", it.lastName)
    }
}

private const val MAX_LETTERS = 16

@Composable
private fun NamePage(savedFirst: String, savedLast: String, isSaving: Boolean, onSave: (String, String) -> Unit) {
    val context = LocalContext.current
    val first = rememberTextFieldState(savedFirst.take(MAX_LETTERS))
    val last = rememberTextFieldState(savedLast.take(MAX_LETTERS))
    var isFirstMissing by rememberSaveable { mutableStateOf(false) }
    var isLastMissing by rememberSaveable { mutableStateOf(false) }
    val firstFocus = remember { FocusRequester() }
    val lastFocus = remember { FocusRequester() }

    fun save() {
        val newFirst = first.text.trim { it <= ' ' }.toString()
        val newLast = last.text.trim { it <= ' ' }.toString()
        // Without a change, it just says so
        if (newFirst == savedFirst && newLast == savedLast) return Utils.showSavedToast(context)

        if (newLast.isEmpty()) {
            isLastMissing = true
            lastFocus.requestFocus()
        }
        if (newFirst.isEmpty()) {
            isFirstMissing = true
            firstFocus.requestFocus()
        }
        if (!isFirstMissing && !isLastMissing) onSave(newFirst, newLast)
    }

    Box(Modifier.fillMaxSize()) {
        Row(Modifier.padding(16.dp)) {
            NameField(first, R.string.first_name_hint, firstFocus, isSaving, isFirstMissing, startsInUse = true) { isFirstMissing = false }
            NameField(last, R.string.last_name_hint, lastFocus, isSaving, isLastMissing) { isLastMissing = false }
        }
        if (isSaving) SmallWheel(Modifier.align(Alignment.BottomCenter)) else SaveButton(::save)
    }
}

@Composable
private fun RowScope.NameField(
    name: TextFieldState,
    hint: Int,
    focus: FocusRequester,
    isSaving: Boolean,
    isMissing: Boolean,
    startsInUse: Boolean = false,
    onEdit: () -> Unit,
) = TaptTextField(
    name,
    stringResource(hint),
    Modifier.weight(1f).focusRequester(focus),
    isLocked = isSaving,
    startsInUse = startsInUse,
    error = if (isMissing) stringResource(R.string.error_field_required) else null,
    size = 16.sp,
    lines = 1,
    maxLetters = MAX_LETTERS,
    capitals = KeyboardCapitalization.Words,
    line = MaterialTheme.colorScheme.secondary,
    onEdit = onEdit,
)

@Preview(showBackground = true, heightDp = 300)
@Composable
private fun NamePreview() {
    TaptTheme { NamePage("Jo", "", isSaving = false) { _, _ -> } }
}
