package com.linute.linute.MainContent.Settings

import android.view.View
import android.widget.DatePicker
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import com.linute.linute.UtilsAndHelpers.Utils
import java.text.ParseException
import java.util.Calendar
import java.util.Locale

class EditBirthdayFragment : EditProfilePage("Birthday", isShownElsewhere = false) {

    @Composable
    override fun Page(isSaving: Boolean) = BirthdayPage(saved.getString("dob", "")!!, isSaving) { day ->
        save(mapOf("dob" to day)) { putString("dob", it.dob) }
    }
}

@Composable
private fun BirthdayPage(savedDay: String, isSaving: Boolean, onSave: (String) -> Unit) {
    val context = LocalContext.current
    // Android's own wheels. There are none for Compose
    val picker = remember {
        (View.inflate(context, R.layout.birthday_picker, null) as DatePicker).apply {
            val start = dayOrToday(savedDay)
            updateDate(start[Calendar.YEAR], start[Calendar.MONTH], start[Calendar.DAY_OF_MONTH])
        }
    }
    val before = remember { picker.day() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = CenterOfAPage) {
            AndroidView({ picker }, Modifier.padding(16.dp))
            if (isSaving) SmallWheel(Modifier.padding(top = 35.dp))
        }
        if (!isSaving) SaveButton { if (picker.day() != before) onSave(picker.day()) }
    }
}

private fun dayOrToday(saved: String): Calendar = try {
    val day = Utils.getDateFormat().parse(saved)!!
    Calendar.getInstance(Utils.zoneOfBirthday(day)).apply { time = day }
} catch (e: ParseException) {
    Calendar.getInstance()
}

/** As the server reads it, which knows only these digits. */
private fun DatePicker.day() = "%d-%02d-%02d".format(Locale.ROOT, year, month + 1, dayOfMonth)

@Preview(showBackground = true, heightDp = 400)
@Composable
private fun BirthdayPreview() {
    TaptTheme { BirthdayPage("1999-05-17T00:00:00.000Z", isSaving = false) {} }
}
