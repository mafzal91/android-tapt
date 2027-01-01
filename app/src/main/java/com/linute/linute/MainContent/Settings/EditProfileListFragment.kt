@file:Suppress("DEPRECATION") // the platform's own fragments, as long as the photo page is one

package com.linute.linute.MainContent.Settings

import android.app.Fragment
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.tooling.preview.Preview
import com.linute.linute.Compose.RowGap
import com.linute.linute.Compose.RowHeading
import com.linute.linute.Compose.RowLine
import com.linute.linute.Compose.TaptRow
import com.linute.linute.Compose.TaptRows
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import com.linute.linute.UtilsAndHelpers.Utils

/** What can be changed in the profile, and how it is now. */
class EditProfileListFragment : Fragment() {

    private var profile by mutableStateOf(Profile())

    /** Here and not in the list, which goes away while a page is open. */
    private lateinit var scroll: ScrollState

    private val screen get() = activity as EditProfileInfoActivity

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scroll = ScrollState(savedInstanceState?.getInt("scroll") ?: 0)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("scroll", scroll.value)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        load() // before it is drawn: with fewer lines, the list would lose its place
        return ComposeView(screen).apply {
            setContent { TaptTheme { EditProfileList(profile, scroll) { screen.addFragmentToStack(it) } } }
        }
    }

    override fun onResume() {
        super.onResume()
        screen.setTitle("Edit Profile")
        load()
    }

    private fun load() {
        profile = Profile(screen.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE))
    }
}

/** The words below each row. */
private class Profile(
    val name: String = "",
    val bio: String = "",
    val birthday: String = "",
    val sex: String = "",
) {
    constructor(saved: SharedPreferences) : this(
        name = saved.getString("firstName", " ") + " " + saved.getString("lastName", " "),
        bio = saved.getString("status", "")!!.ifEmpty { "Tell us about yourself" },
        birthday = saved.getString("dob", "")!!.let {
            if (it.isEmpty() || it == "null") "Tell us your birthday" else Utils.formatDateToReadableString(it)
        },
        sex = EditGenderFragment.getGenderFromIndex(saved.getInt("sex", 0)),
    )
}

@Composable
private fun EditProfileList(profile: Profile, scroll: ScrollState, onOpen: (Fragment) -> Unit) {
    TaptRows(scroll) {
        RowHeading("Public Info")
        TaptRow("Name", { onOpen(EditNameFragment()) }, note = profile.name)
        RowLine()
        TaptRow("Bio", { onOpen(EditStatusFragment()) }, note = profile.bio)
        RowLine()
        TaptRow("Photo", { onOpen(ChangeProfileImageFragment()) }, note = "Change your profile picture")
        RowGap()
        RowHeading("Private Info")
        // Without a note when the saved one is no date
        TaptRow("Birthday", { onOpen(EditBirthdayFragment()) }, note = profile.birthday.ifEmpty { null })
        RowLine()
        TaptRow("Sex", { onOpen(EditGenderFragment()) }, note = profile.sex)
    }
}

@Preview(showBackground = true)
@Composable
private fun EditProfilePreview() {
    TaptTheme {
        EditProfileList(Profile("Jo Doe", "Hi there", "May 17, 1999", "Not Specified"), rememberScrollState()) {}
    }
}
