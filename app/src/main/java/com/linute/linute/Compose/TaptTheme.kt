package com.linute.linute.Compose

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.linute.linute.R
import kotlin.math.roundToInt

/**
 * The look of the app for screens made with Compose. The colors are the ones in colors.xml, so
 * both kinds of screens change together. There is no dark version, as in the rest of the app.
 *
 * Text uses the phone's font. Material's bodyLarge, bodyMedium and bodySmall are 16, 14 and 12sp,
 * the same as header_font_size, body_font_size and sub_font_size.
 */
@Composable
fun TaptTheme(content: @Composable () -> Unit) {
    val primary = colorResource(R.color.colorPrimary)
    val secondary = colorResource(R.color.secondaryColor)
    val white = colorResource(R.color.pure_white)
    val lightGrey = colorResource(R.color.white_pressed)
    val black = colorResource(R.color.pure_black)
    val grey = colorResource(R.color.grey_color)

    MaterialTheme(
        // Material's own colors are purple, so everything that shows a background is set here
        colorScheme = lightColorScheme(
            primary = primary,
            onPrimary = white,
            primaryContainer = primary,
            onPrimaryContainer = white,
            inversePrimary = secondary,
            secondary = secondary,
            onSecondary = primary,
            secondaryContainer = secondary,
            onSecondaryContainer = primary,
            tertiary = colorResource(R.color.colorSubPrimary),
            onTertiary = white,
            tertiaryContainer = colorResource(R.color.colorSubPrimary),
            onTertiaryContainer = white,
            background = white,
            onBackground = black,
            surface = white,
            onSurface = black,
            surfaceVariant = lightGrey,
            onSurfaceVariant = grey,
            surfaceTint = primary,
            surfaceBright = white,
            surfaceDim = lightGrey,
            surfaceContainerLowest = white,
            surfaceContainerLow = white,
            surfaceContainer = white,
            surfaceContainerHigh = white,
            surfaceContainerHighest = lightGrey,
            inverseSurface = colorResource(R.color.snackbar_background_color),
            inverseOnSurface = white,
            error = colorResource(R.color.red),
            onError = white,
            outline = colorResource(R.color.inactive_grey),
            outlineVariant = colorResource(R.color.seperator_color),
        ),
        content = content,
    )
}

/**
 * How a TextView without a style of its own looks: 14sp, black at 54%, and the same line breaks and
 * space around the text. Compose's own text styles have more space between the lines.
 */
@Composable
fun plainText(size: TextUnit = 14.sp) = TextStyle(
    color = Color(0x8A000000),
    // A TextView has no half pixels in its text size; with them, lines would break at other words.
    // The bit more is for larger fonts: 83 comes back as 82.99999, and that is narrower than 83
    fontSize = with(LocalDensity.current) { (size.toPx().roundToInt() + 0.001f).toSp() },
    lineBreak = LineBreak.Paragraph,
    // English stays on the left on a phone in Arabic
    textDirection = TextDirection.Content,
    platformStyle = PlatformTextStyle(includeFontPadding = true),
)

/** The two fonts that come with the app. */
object TaptFonts {

    /** Text on pictures and status posts. */
    @Composable
    fun veneer(): FontFamily = asset("Veneer.otf")

    /** Titles on the Global page. */
    @Composable
    fun abadi(): FontFamily = asset("AbadiMTCondensedExtraBold.ttf", FontWeight.ExtraBold)

    @Composable
    private fun asset(path: String, weight: FontWeight = FontWeight.Normal): FontFamily {
        val assets = LocalContext.current.assets
        return remember(assets, path) { FontFamily(Font(path, assets, weight)) }
    }
}
