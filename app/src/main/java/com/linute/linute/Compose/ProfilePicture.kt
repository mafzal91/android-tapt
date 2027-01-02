package com.linute.linute.Compose

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.viewinterop.AndroidView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.signature.ObjectKey
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import com.linute.linute.UtilsAndHelpers.ProfileImageView
import com.linute.linute.UtilsAndHelpers.Utils

/**
 * The round picture of a user, gray until it is there. It is the same view as on the older screens,
 * loaded in the same way, so both share what is saved on the phone. TalkBack skips it, since the
 * name is beside it.
 *
 * @param name how the server calls the picture
 */
@Composable
fun ProfilePicture(name: String?, modifier: Modifier = Modifier) = Face(Utils.getImageUrlOfUser(name), modifier)

/** The same for someone who stays anonymous. The name is of one of our own pictures. */
@Composable
fun AnonymousPicture(name: String?, modifier: Modifier = Modifier) =
    Face(if (name.isNullOrEmpty()) R.drawable.profile_picture_placeholder else Utils.getAnonImageUrl(name), modifier)

/** @param picture a whole address, or a picture of the app */
@Composable
fun Face(picture: Any, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val pictures = remember(context) { Glide.with(context) }
    // Changes when I change my own picture
    val version = context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
        .getString("imageSigniture", "000")!!

    AndroidView(
        factory = ::ProfileImageView,
        modifier = modifier.clearAndSetSemantics {},
        onReset = {}, // a list uses the view again for someone else
        onRelease = { pictures.clear(it) },
        update = {
            pictures.load(picture)
                .dontAnimate()
                .placeholder(R.drawable.image_loading_background)
                .signature(ObjectKey(version))
                .diskCacheStrategy(DiskCacheStrategy.RESOURCE) // only the small one
                .into(it)
        },
    )
}
