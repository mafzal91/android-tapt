package com.linute.linute.MainContent.Settings

import android.R.layout
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Spinner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.linute.linute.Compose.CenterOfAPage
import com.linute.linute.Compose.SmallWheel
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.R

class EditGenderFragment : EditProfilePage("Sex", isShownElsewhere = false) {

    @Composable
    override fun Page(isSaving: Boolean) = SexPage(saved.getInt("sex", 0), isSaving) { sex ->
        save(mapOf("sex" to "$sex")) { putInt("sex", it.sex) }
    }

    companion object {
        fun getGenderFromIndex(position: Int): String = SEXES.getOrElse(position) { SEXES[0] }
    }
}

/** In the order of their numbers on the server. */
private val SEXES = listOf("Not Specified", "Male", "Female")

@Composable
private fun SexPage(savedSex: Int, isSaving: Boolean, onSave: (Int) -> Unit) {
    val context = LocalContext.current
    // Android's own one. The menu of Material 3 looks different
    val spinner = remember {
        (View.inflate(context, R.layout.sex_spinner, null) as Spinner).apply {
            adapter = ArrayAdapter(context, layout.simple_spinner_item, SEXES)
                .apply { setDropDownViewResource(layout.simple_spinner_dropdown_item) }
            setSelection(savedSex)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = CenterOfAPage) {
            AndroidView({ spinner }, Modifier.padding(32.dp))
            if (isSaving) SmallWheel(Modifier.fillMaxHeight())
        }
        if (!isSaving) SaveButton { spinner.selectedItemPosition.let { if (it != savedSex) onSave(it) } }
    }
}

@Preview(showBackground = true, heightDp = 300)
@Composable
private fun SexPreview() {
    TaptTheme { SexPage(savedSex = 0, isSaving = false) {} }
}
