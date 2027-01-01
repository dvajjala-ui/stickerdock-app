package app.stickerdock.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import app.stickerdock.core.Rating
import app.stickerdock.discover.RemoteSticker
import kotlinx.coroutines.delay

internal fun toggleRemoteLike(app: AppModel, sticker: RemoteSticker) {
    if (sticker.adult && !app.adultEnabled) return
    app.library.toggleDiscoverLike(sticker.id, sticker.sha256, if (sticker.adult) Rating.ADULT else Rating.GENERAL)
}

/** For a tap or a hold on the sticker itself: it likes, and never takes a like away. The heart button undoes it. */
internal fun likeRemote(app: AppModel, sticker: RemoteSticker) {
    if (sticker.adult && !app.adultEnabled) return
    app.library.likeDiscover(sticker.id, sticker.sha256, if (sticker.adult) Rating.ADULT else Rating.GENERAL)
}

/** The heart that swells over a sticker each time [likes] goes up, then fades. With Reduce motion it only shows and goes. */
@Composable
internal fun LikeBurst(likes: Int, modifier: Modifier = Modifier) {
    val still = LocalReduceMotion.current
    val size = remember { Animatable(0f) }
    val shade = remember { Animatable(0f) }
    LaunchedEffect(likes) {
        if (likes == 0) return@LaunchedEffect
        size.snapTo(if (still) 1f else 0.4f)
        shade.snapTo(1f)
        if (!still) size.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 500f))
        delay(LIKE_BURST_MS)
        shade.animateTo(0f, tween(180))
    }
    if (shade.value > 0f) Box(modifier.graphicsLayer { scaleX = size.value; scaleY = size.value; alpha = shade.value }, contentAlignment = Alignment.Center) {
        // An ink heart behind the bright one keeps it in sight on any picture.
        Icon(DockIcons.HeartFilled, null, Modifier.size(104.dp), tint = MaterialTheme.sd.ink)
        Icon(DockIcons.HeartFilled, null, Modifier.size(88.dp), tint = MaterialTheme.sd.volt)
    }
}

private const val LIKE_BURST_MS = 280L

@Composable
internal fun RemoteLikeButton(app: AppModel, sticker: RemoteSticker) {
    val rating = if (sticker.adult) Rating.ADULT else Rating.GENERAL
    val state by remember(app.library, sticker.id, sticker.sha256, rating) {
        app.library.discoverLikedFlow(sticker.id, sticker.sha256, rating)
    }.collectAsState(null)
    val liked = state == true
    IconToggleButton(checked = liked, enabled = state != null, onCheckedChange = { toggleRemoteLike(app, sticker) }) {
        Icon(if (liked) DockIcons.HeartFilled else DockIcons.Heart, if (liked) "Unlike sticker" else "Like sticker",
            tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
