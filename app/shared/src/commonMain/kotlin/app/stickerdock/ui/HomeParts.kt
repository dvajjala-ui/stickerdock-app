package app.stickerdock.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.stickerdock.core.StickerKind
import app.stickerdock.library.StickerFilter
import app.stickerdock.library.StickerItem

/** Icons only Reply uses, on the same 24 grid and 2 dp round stroke as [DockIcons]. */
internal object HomeIcons {
    private fun stroked(name: String, block: PathBuilder.() -> Unit) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round, pathBuilder = block)
    }.build()

    /** A paper plane: this sticker goes to a chat. */
    val Send: ImageVector by lazy {
        stroked("Send") {
            moveTo(20.5f, 3.5f); lineTo(14.5f, 20.5f); lineTo(10.8f, 13.2f); lineTo(3.5f, 9.5f); close()
            moveTo(20.5f, 3.5f); lineTo(10.8f, 13.2f)
        }
    }
}

/** Opens a sticker's sheet from anywhere in Reply and Discover. Call the answer with the sticker's id. */
@Composable
internal fun rememberStickerOpener(app: AppModel): (String) -> Unit {
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var addToPack by rememberSaveable { mutableStateOf<String?>(null) }
    openId?.let { id -> remember(id) { app.library.sticker(id) } }?.let { sticker ->
        StickerSheet(app, sticker, onDismiss = { openId = null },
            onAddToPack = { openId = null; addToPack = sticker.id }, scope = scope)
    }
    addToPack?.let { id ->
        AddToPackDialog(app, listOf(id), onDone = { message ->
            addToPack = null
            message?.let { scope.notify(snackbar, it) }
        })
    }
    return remember { { id -> openId = id } }
}

/**
 * One of your stickers in Reply: the picture itself, with no white card around it. A tap opens it, a hold shares it, as
 * everywhere ([StickerGestures]). The moving mark shows only while the sticker stands still; playing says it better.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeSticker(
    app: AppModel, item: StickerItem, modifier: Modifier, playing: Boolean, fill: Color = Color.Transparent, inset: Dp = 2.dp,
    shape: Shape = RoundedCornerShape(Radius.md), onOpen: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val heldToShare = LocalHeldToShare.current
    val name = spokenName(app, item)
    val moving = item.kind == StickerKind.ANIMATED
    val sound = item.id in LocalSoundMarks.current.stickers
    Box(
        modifier.pressScale(interaction).clip(shape).background(fill)
            .combinedClickable(interactionSource = interaction, indication = null,
                onClickLabel = StickerGestures.OPEN, onLongClickLabel = StickerGestures.SHARE, hapticFeedbackEnabled = true,
                onClick = onOpen, onLongClick = { heldToShare(); SendFirst.sendLocal(app, item.id) })
            .semantics {
                contentDescription = name
                listOfNotNull(TileBadges.SOUND.takeIf { sound }, TileBadges.MOVING.takeIf { moving }).takeIf { it.isNotEmpty() }
                    ?.let { stateDescription = it.joinToString(", ") }
            },
    ) {
        LiveSticker(app, item, Modifier.fillMaxSize().padding(inset), playing)
        Row(Modifier.align(Alignment.TopEnd).padding(Spacing.xs), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            // The state above already says both to a screen reader.
            KindMark(moving = moving && (!playing || LocalReduceMotion.current), sound = sound, Modifier.clearAndSetSemantics {})
            if (item.favorite) IconBadge(DockIcons.HeartFilled, TileBadges.LIKED, MaterialTheme.sd.accent, MaterialTheme.sd.onAccent)
        }
    }
}

/**
 * One row of what is ready to send ([homeHero]). Each sticker has its own Send under the picture, never on it, so it is one tap from a
 * chat and its words can be read. [first] is the place of the row's first card.
 */
@Composable
internal fun HeroCards(app: AppModel, stickers: List<StickerItem>, first: Int, columns: Int, playing: Set<String>, fresh: Boolean,
                       modifier: Modifier = Modifier, onOpen: (String) -> Unit) {
    val surface = compactTileColor()
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CompactGridGap)) {
        stickers.forEachIndexed { i, sticker ->
            Column(Modifier.weight(1f).popIn(first + i, fresh)) {
                HomeSticker(app, sticker, Modifier.fillMaxWidth().aspectRatio(1f), sticker.id in playing,
                    fill = surface, inset = CompactArtInset, shape = CompactTileShape) { onOpen(sticker.id) }
                SendButton(spokenName(app, sticker), Modifier.fillMaxWidth()) { SendFirst.sendLocal(app, sticker.id) }
            }
        }
        repeat(columns - stickers.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** Quiet on purpose: one stands under every sticker, so none of them may shout. */
@Composable
private fun SendButton(sticker: String, modifier: Modifier, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    Row(modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = HomeText.send(sticker) },
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        Icon(HomeIcons.Send, null, Modifier.size(16.dp), tint = ink)
        Text("Send", Modifier.clearAndSetSemantics {}, color = ink, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/**
 * The moods, each shown by a sticker of your own that says it ([moodFaces]); the emoji stands in where you have none.
 * [faces] is null until the library has answered, and the tiles stay empty until then instead of showing an emoji that
 * turns into a sticker. A tap fills Reply with your stickers for that word; a second tap goes back.
 */
@Composable
internal fun MoodRail(app: AppModel, moods: List<Pair<String, String>>, faces: Map<String, StickerItem>?, selected: String, fresh: Boolean,
                      onPick: (String) -> Unit) {
    val row = rememberLazyListState()
    val moving = remember(faces) { faces.orEmpty().filterValues { it.kind == StickerKind.ANIMATED }.keys }
    val playing by rememberPlaying(row, moving, HomeMotion.MOODS)
    LazyRow(Modifier.fillMaxWidth(), row, contentPadding = PaddingValues(horizontal = Spacing.sm)) {
        itemsIndexed(moods, key = { _, it -> it.second }) { index, (emoji, word) ->
            val on = word == selected
            RoundPick(word, on, Modifier.popIn(index, fresh), { onPick(word) }, diameter = CompactPickDiameter) {
                val face = faces?.get(word)
                if (face != null) LiveSticker(app, face, Modifier.fillMaxSize(), word in playing, round = true)
                else if (faces != null) RoundSign(emoji)
            }
        }
    }
}

/**
 * A round picture with one word under it, to choose from a row of them. The chosen one has a ring. The word says it, so
 * [picture] need not be named to a screen reader.
 */
@Composable
internal fun RoundPick(word: String, on: Boolean, modifier: Modifier = Modifier, onPick: () -> Unit, diameter: Dp = 64.dp,
                       picture: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.widthIn(min = diameter + 4.dp).selectable(selected = on, interactionSource = interaction, indication = null, role = Role.Tab, onClick = onPick)
            .padding(horizontal = 2.dp, vertical = Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(Modifier.pressScale(interaction).size(diameter).then(if (on) Modifier.border(2.dp, colors.primary, CircleShape) else Modifier)
            .padding(4.dp).clip(CircleShape).background(MaterialTheme.sd.tile), contentAlignment = Alignment.Center) { picture() }
        Text(word, style = MaterialTheme.typography.labelSmall, maxLines = 1, color = if (on) colors.onSurface else colors.onSurfaceVariant)
    }
}

/** An emoji or a short word as the picture. Sized in dp: it must stay inside the circle whatever the phone's font size is. */
@Composable
internal fun RoundSign(sign: String) {
    val size = with(LocalDensity.current) { (if (sign.any(Char::isDigit)) 18.dp else 28.dp).toSp() }
    Text(sign, Modifier.clearAndSetSemantics {}, fontSize = size, style = MaterialTheme.typography.titleMedium)
}

/** What is ready to send, at most [limit], kept up to date; null until the library has answered. For Reply's cards and Discover's "Yours". */
@Composable
internal fun rememberReady(app: AppModel, limit: Int = HERO_STICKERS): List<StickerItem>? {
    val adult = app.adultEnabled
    val recent by remember(adult) { app.library.recentFlow(HOME_POOL, adult) }.collectAsState(null)
    val liked by remember(adult) {
        app.library.stickersFlow(StickerFilter(favoritesOnly = true, includeAdult = adult, limit = HOME_POOL))
    }.collectAsState(null)
    val newest by remember(adult) {
        app.library.stickersFlow(StickerFilter(includeAdult = adult, limit = HOME_POOL))
    }.collectAsState(null)
    val moving by remember(adult) {
        app.library.stickersFlow(StickerFilter(kind = StickerKind.ANIMATED, includeAdult = adult, limit = HERO_STICKERS))
    }.collectAsState(null)
    return remember(recent, liked, moving, newest) {
        homeHero(recent ?: return@remember null, liked ?: return@remember null, moving ?: return@remember null, newest ?: return@remember null, limit)
    }
}
