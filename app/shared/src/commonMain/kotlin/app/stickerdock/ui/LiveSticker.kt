package app.stickerdock.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.stickerdock.core.StickerKind
import app.stickerdock.library.StickerItem
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.Image
import coil3.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Makes a request for a moving sticker draw its first frame and stand still. */
internal expect fun ImageRequest.Builder.firstFrameOnly(): ImageRequest.Builder

/**
 * How many stickers Home plays at the same time. A moving sticker is decoded frame by frame for as long as it is on
 * screen, so a page full of them costs battery and smooth scrolling. The rest show their first frame.
 */
internal object HomeMotion {
    /** The ready cards on one screen. */
    const val HERO = 4
    /** Every circle in sight (owner, TODO: the stickers at the top of Home move). Search results show no cards, so at most nine play. */
    const val MOODS = 5
    const val GRID = 4
    /** In each pack row; by the time those are on screen the big row and the moods have scrolled away. */
    const val PACK = 1

    /** For the tests: the layer that plays. */
    const val PLAYING_TAG = "playing"
}

/** The first [limit] moving ones of [stickers], by id. */
internal fun playingIds(stickers: List<StickerItem>, limit: Int): Set<String> =
    stickers.asSequence().filter { it.kind == StickerKind.ANIMATED }.take(limit).mapTo(LinkedHashSet()) { it.id }

/**
 * A sticker picture that moves only when [playing], and never with Reduce motion on. The first frame stays underneath
 * until the moving one is ready and comes back when it stops, so starting and stopping never shows a gap. The picture
 * has no description: the tile around it says what it is. In a [round] tile it is drawn to suit the circle ([inCircle]),
 * and it stays hidden for the moment that takes, so it never jumps.
 */
@Composable
internal fun LiveSticker(app: AppModel, item: StickerItem, modifier: Modifier = Modifier, playing: Boolean = false, round: Boolean = false) {
    val model = remember(item.id) { app.model(item) }
    val moving = item.kind == StickerKind.ANIMATED
    val play = playing && moving && !LocalReduceMotion.current
    val context = LocalPlatformContext.current
    val still = remember(model, moving, context, round) {
        if (!moving && !round) model
        else ImageRequest.Builder(context).data(model).apply { if (moving) firstFrameOnly(); if (round) size(ROUND_PX) }.build()
    }
    val film = remember(model, context, round) { if (round) ImageRequest.Builder(context).data(model).size(ROUND_PX).build() else model }
    var live by remember(model, play) { mutableStateOf(false) }
    var failed by remember(model) { mutableStateOf(false) }
    var fit by remember(item.id, round) { mutableStateOf(if (round) CircleFits[item.id] else CircleFit.PLAIN) }
    var loaded by remember(model) { mutableStateOf<Image?>(null) }
    LaunchedEffect(loaded, fit) {
        val image = loaded
        if (fit == null && image != null) {
            val found = withContext(Dispatchers.Default) {
                runCatching { alphaOf(image)?.let { artFrame(image.width, image.height, it) }?.inCircle() }.getOrNull()
            } ?: CircleFit.PLAIN
            CircleFits[item.id] = found
            fit = found
        }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            val place = fit
            alpha = if (place == null) 0f else 1f
            if (place != null) {
                scaleX = place.scale; scaleY = place.scale
                translationX = place.x * size.width; translationY = place.y * size.height
            }
        }) {
            AsyncImage(still, null, Modifier.fillMaxSize().graphicsLayer { alpha = if (live) 0f else 1f },
                contentScale = ContentScale.Fit, onSuccess = { failed = false; if (round) loaded = it.result.image }, onError = { failed = true })
            if (play) AsyncImage(film, null, Modifier.fillMaxSize().testTag(HomeMotion.PLAYING_TAG),
                contentScale = ContentScale.Fit, onSuccess = { live = true })
        }
        if (failed && !live) Icon(DockIcons.Picture, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A round tile's picture is loaded larger than the tile, because a wide photo is drawn two times as large in it or more. */
private const val ROUND_PX = 320

internal fun heroKey(row: Int) = "hero-$row"

/** The first [limit] moving stickers on Home's ready cards that are in sight; each of the list's rows holds some of them. */
@Composable
internal fun rememberPlayingCards(state: LazyListState, rows: List<List<StickerItem>>, limit: Int): State<Set<String>> =
    remember(state, rows, limit) {
        derivedStateOf {
            val list = state.layoutInfo
            val inSight = list.visibleItemsInfo.filter {
                val middle = it.offset + it.size / 2
                middle >= list.viewportStartOffset && middle <= list.viewportEndOffset
            }.mapTo(HashSet()) { it.key }
            playingIds(rows.filterIndexed { i, _ -> heroKey(i) in inSight }.flatten(), limit)
        }
    }

/** The keys of the first [limit] items in a sideways row that are wholly on screen and [moving]. */
@Composable
internal fun rememberPlaying(state: LazyListState, moving: Set<String>, limit: Int): State<Set<String>> =
    remember(state, moving, limit) {
        derivedStateOf {
            val row = state.layoutInfo
            row.visibleItemsInfo.asSequence()
                .filter { it.offset >= row.viewportStartOffset && it.offset + it.size <= row.viewportEndOffset }
                .mapNotNull { it.key as? String }.filter { it in moving }.take(limit).toSet()
        }
    }

/** A tile springs up to its size, one after another by [order], the first time Home opens; [enabled] off leaves it as is. */
@Composable
internal fun Modifier.popIn(order: Int, enabled: Boolean): Modifier {
    val start = enabled && !LocalReduceMotion.current
    val size = remember { Animatable(if (start) 0.8f else 1f) }
    LaunchedEffect(Unit) {
        if (size.value < 1f) {
            delay(order * 45L)
            size.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 380f))
        }
    }
    return graphicsLayer {
        scaleX = size.value
        scaleY = size.value
        alpha = ((size.value - 0.8f) * 5f).coerceIn(0f, 1f)
    }
}
