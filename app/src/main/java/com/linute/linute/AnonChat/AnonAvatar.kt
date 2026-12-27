package com.linute.linute.AnonChat

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.model.GlideUrl
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.ProfileImageView
import com.linute.linute.UtilsAndHelpers.Utils

/** Glide logs what it couldn't load, and the address of a photo says whose it is. */
private class QuietUrl(url: String) : GlideUrl(url) {
    override fun toString() = "picture of an anonymous chat"
}

/** Their mask, or their photo once they are revealed. TalkBack skips it, since the name is beside it. */
@Composable
internal fun AnonAvatar(side: AnonChatSide, size: Dp, modifier: Modifier = Modifier) {
    val user = side.user
    val picture = if (user != null) Utils.getImageUrlOfUser(user.profileImage) else Utils.getAnonImageUrl(side.image)
    AndroidView(
        factory = ::ProfileImageView,
        modifier = modifier.size(size).clearAndSetSemantics {},
        onRelease = { Glide.with(it.context.applicationContext).clear(it) },
        update = {
            Glide.with(it.context.applicationContext)
                .load(QuietUrl(picture))
                .dontAnimate()
                .placeholder(R.color.seperator_color)
                // The masks are the same for everyone. A photo would show who I talked to.
                .diskCacheStrategy(if (user != null) DiskCacheStrategy.NONE else DiskCacheStrategy.AUTOMATIC)
                .into(it)
        },
    )
}
