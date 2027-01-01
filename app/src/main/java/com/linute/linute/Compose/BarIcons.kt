package com.linute.linute.Compose

import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.linute.linute.R

/** What the icon that opens the menu looks like. */
internal enum class Menu(@DrawableRes val icon: Int) {
    PLAIN(R.drawable.ic_action_navigation_menu),
    WITH_NEWS(R.drawable.nav_icon),
}

/** Android's own view, since Compose can't draw the one with the dot. */
@Composable
internal fun MenuIcon(menu: Menu) = AndroidView(::ImageView) { it.setImageResource(menu.icon) }

/**
 * At the end of the bar: the chats, or Updates.
 *
 * @param new how many are new, or null for no number
 */
@Composable
internal fun BarIcon(@DrawableRes picture: Int, new: Int?, onClick: () -> Unit) {
    Box(
        Modifier
            .size(dimensionResource(androidx.appcompat.R.dimen.abc_action_bar_default_height_material))
            .clickable(interactionSource = null, indication = ripple(bounded = false, color = Color.White), onClick = onClick),
    ) {
        Image(painterResource(picture), null, Modifier.align(CenterOfAPlace).size(28.dp))
        if (new != null) {
            val side = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1.dp else 0.dp
            NewOnes(
                if (new < 100) "$new" else "+",
                Modifier.align(AbsoluteAlignment.TopRight).absolutePadding(top = 12.dp, right = 12.dp + side),
            )
        }
    }
}

/** A white ring, blue inside, with the number on it. */
@Composable
private fun NewOnes(number: String, modifier: Modifier) {
    val blue = MaterialTheme.colorScheme.secondary
    val ring = with(LocalDensity.current) { 2.dp.roundToPx().toDp() }
    Box(modifier.size(16.dp), CenterOfAPlace) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(blue, (size.width - ring.toPx()) / 2)
            drawCircle(Color.White, (size.width - ring.toPx()) / 2, style = Stroke(ring.toPx()))
        }
        // As large as the ring allows, whatever the font size of the phone
        val size = with(LocalDensity.current) { 10.dp.toSp() }
        Text(number, style = plainText(size).copy(color = Color.White, fontWeight = FontWeight.Bold))
    }
}
