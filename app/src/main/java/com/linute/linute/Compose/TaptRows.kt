package com.linute.linute.Compose

import android.annotation.SuppressLint
import android.os.SystemClock
import android.view.View
import android.widget.Switch
import androidx.appcompat.R
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

// A page of rows, which looks like Android's old preferences

@Composable
fun TaptRows(scroll: ScrollState = rememberScrollState(), rows: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalTaps provides remember { Taps() }) {
        Column(Modifier.fillMaxWidth().scrollBar(scroll).verticalScroll(scroll), content = rows)
    }
}

/** Two quick taps in one list count once, also when they are on different rows. */
private class Taps {
    private var last = -PAUSE

    fun once(action: () -> Unit) {
        val now = SystemClock.uptimeMillis()
        val isTooSoon = now - last < PAUSE
        last = now
        if (!isTooSoon) action()
    }
}

private const val PAUSE = 200L

private val LocalTaps = staticCompositionLocalOf { Taps() }

/** The blue words above some rows. */
@Composable
fun RowHeading(text: String) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(start = margin(), top = 16.dp, end = margin()),
        style = plainText().copy(color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Medium),
    )
    RowGap()
}

/** Goes between two rows. */
@Composable
fun RowLine() = Box(Modifier.fillMaxWidth().height(1.dp).background(LINE))

/** As high as the line, where there is none: around a heading. */
@Composable
fun RowGap() = Spacer(Modifier.height(1.dp))

@Composable
fun TaptRow(title: String, onClick: () -> Unit, note: String? = null, color: Color = BLACK) {
    val taps = LocalTaps.current
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(interactionSource = null, indication = ripple(color = Color.Black), onClick = { taps.once(onClick) })
            .padding(horizontal = margin(), vertical = 16.dp),
    ) { RowWords(title, note, color) }
}

/** The whole row is the switch, so TalkBack reads its words with it. */
@Composable
fun SwitchRow(isOn: Boolean, onChange: (Boolean) -> Unit, title: String? = null, note: String? = null) {
    val taps = LocalTaps.current
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(
                isOn,
                interactionSource = null,
                indication = ripple(color = Color.Black),
                role = Role.Switch,
                onValueChange = { taps.once { onChange(it) } },
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = margin()),
        verticalAlignment = CenterOfARow,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 16.dp)) { RowWords(title, note) }
        AndroidSwitch(isOn, Modifier.padding(start = 16.dp))
    }
}

/** Wider on a tablet. */
@Composable
private fun margin() = dimensionResource(R.dimen.abc_list_item_padding_horizontal_material)

@Composable
private fun RowWords(title: String?, note: String?, color: Color = BLACK) {
    if (title != null) {
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = plainText(16.sp).copy(color = color))
    }
    if (note != null) {
        Text(note, maxLines = 10, overflow = TextOverflow.Ellipsis, style = plainText().copy(color = GRAY))
    }
}

/** Android's own switch, because Material 3 only has a bigger one. It just shows the state. */
@SuppressLint("UseSwitchCompatOrMaterialCode") // the same one as before
@Composable
private fun AndroidSwitch(isOn: Boolean, modifier: Modifier) {
    AndroidView(
        factory = { context ->
            Switch(context).apply {
                background = null
                isClickable = false
                isFocusable = false
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO // the row says on or off
            }
        },
        modifier,
        update = { it.isChecked = isOn },
    )
}

private val BLACK = Color(0xDE000000)
private val GRAY = Color(0x99000000)
private val LINE = Color(0x1F000000)
