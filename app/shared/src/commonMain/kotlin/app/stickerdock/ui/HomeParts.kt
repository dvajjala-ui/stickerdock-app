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
import androidx.compose.ui.graphics.Shape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.stickerdock.core.StickerKind
import app.stickerdock.library.StickerFilter
import androidx.compose.runtime.collectAsState
import app.stickerdock.library.StickerItem

/** Icons only Home uses, on the same 24 grid and 2 dp round stroke as [DockIcons]. */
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

    val Check: ImageVector by lazy { stroked("Check") { moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f) } }
}

/** A section's heading: an icon on a mango tile, the title, and where the rest is. */
@Composable
internal fun HomeTitle(icon: ImageVector, title: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Box(Modifier.size(28.dp).clip(RoundedCornerShape(Radius.sm)).background(MaterialTheme.sd.accent), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.sd.onAccent)
        }
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        if (action != null) Row(
            Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(Radius.pill)).clickable(role = Role.Button, onClick = onAction)
                .padding(start = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(DockIcons.ChevronRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Opens a sticker's sheet from anywhere on Home: the grid, the big row. Call the answer with the sticker's id. */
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
 * One of your stickers on Home: the picture itself, with no white card around it. A tap opens it, a hold shares it, as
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
 * One row of the ready cards Home opens with ([homeHero]). Each card has its own Send under the picture, never on it, so
 * the first sticker is one tap from a chat and its words can be read. [first] is the place of the row's first card.
 */
@Composable
internal fun HeroCards(app: AppModel, stickers: List<StickerItem>, first: Int, columns: Int, playing: Set<String>, fresh: Boolean,
                       modifier: Modifier = Modifier, onOpen: (String) -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        stickers.forEachIndexed { i, sticker ->
            Column(Modifier.weight(1f).popIn(first + i, fresh).clip(RoundedCornerShape(Radius.lg)).background(MaterialTheme.sd.tile)) {
                HomeSticker(app, sticker, Modifier.fillMaxWidth().aspectRatio(1f), sticker.id in playing, inset = 10.dp) { onOpen(sticker.id) }
                SendButton(spokenName(app, sticker), Modifier.fillMaxWidth().padding(start = Spacing.sm, end = Spacing.sm, bottom = Spacing.xs)) {
                    SendFirst.sendLocal(app, sticker.id)
                }
            }
        }
        repeat(columns - stickers.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun SendButton(sticker: String, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(modifier.heightIn(min = 48.dp).widthIn(min = 48.dp)
        .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = HomeText.send(sticker) }, contentAlignment = Alignment.Center) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 40.dp).pressScale(interaction).clip(RoundedCornerShape(Radius.pill))
                .background(MaterialTheme.colorScheme.primary).padding(horizontal = Spacing.md, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
        ) {
            val onPrimary = MaterialTheme.colorScheme.onPrimary
            Icon(HomeIcons.Send, null, Modifier.size(16.dp), tint = onPrimary)
            Text("Send", Modifier.clearAndSetSemantics {}, color = onPrimary, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * The moods, each shown by a sticker of your own that says it ([moodFaces]); the emoji stands in where you have none.
 * [faces] is null until the library has answered, and the tiles stay empty until then instead of showing an emoji that
 * turns into a sticker. A tap fills Home with your stickers for that word; a second tap goes back.
 */
@Composable
internal fun MoodRail(app: AppModel, moods: List<Pair<String, String>>, faces: Map<String, StickerItem>?, selected: String, fresh: Boolean,
                      onPick: (String) -> Unit) {
    val row = rememberLazyListState()
    val moving = remember(faces) { faces.orEmpty().filterValues { it.kind == StickerKind.ANIMATED }.keys }
    val playing by rememberPlaying(row, moving, HomeMotion.MOODS)
    // Sized in dp: the emoji must stay inside its tile whatever the phone's font size is. The word below does scale.
    val emojiSize = with(LocalDensity.current) { 34.dp.toSp() }
    LazyRow(Modifier.fillMaxWidth(), row, contentPadding = PaddingValues(horizontal = Spacing.md)) {
        itemsIndexed(moods, key = { _, it -> it.second }) { index, (emoji, word) ->
            val on = word == selected
            val interaction = remember { MutableInteractionSource() }
            val shape = CircleShape
            Column(
                Modifier.popIn(index, fresh).widthIn(min = 76.dp)
                    .selectable(selected = on, interactionSource = interaction, indication = null, role = Role.Tab) { onPick(word) }
                    .padding(horizontal = Spacing.xs, vertical = Spacing.xs),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Box(Modifier.pressScale(interaction).size(64.dp).clip(shape)
                    .background(if (on) MaterialTheme.sd.accent else MaterialTheme.sd.tile)
                    .then(if (on) Modifier.border(2.5.dp, MaterialTheme.sd.ink, shape) else Modifier),
                    contentAlignment = Alignment.Center) {
                    val face = faces?.get(word)
                    // The word says it; a screen reader need not name the picture too.
                    // A photo fills the disc and a cut-out sits whole inside it. The picked one leaves its ring in sight.
                    if (face != null) LiveSticker(app, face, Modifier.fillMaxSize().padding(if (on) 5.dp else 0.dp).clip(shape), word in playing, round = true)
                    else if (faces != null) Text(emoji, Modifier.clearAndSetSemantics {}, fontSize = emojiSize)
                }
                Text(word, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                    color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** What is ready to send, kept up to date; null until the library has answered. For Home's cards and Discover's first row. */
@Composable
internal fun rememberReady(app: AppModel): List<StickerItem>? {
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
        homeHero(recent ?: return@remember null, liked ?: return@remember null, moving ?: return@remember null, newest ?: return@remember null)
    }
}

/**
 * Your own stickers as one row on top of Discover, so opening the app there never puts sending further away. A tap opens
 * one with Send first, a hold sends it, as everywhere. Two play at most: the wall below has its own moving ones.
 */
@Composable
internal fun ReadyRow(app: AppModel, stickers: List<StickerItem>, modifier: Modifier = Modifier) {
    val open = rememberStickerOpener(app)
    val row = rememberLazyListState()
    val moving = remember(stickers) { stickers.filter { it.kind == StickerKind.ANIMATED }.map { it.id }.toSet() }
    val playing by rememberPlaying(row, moving, READY_PLAYING)
    Column(modifier.fillMaxWidth()) {
        Text(HomeText.HERO_TITLE, Modifier.padding(start = Spacing.lg, top = Spacing.sm, bottom = Spacing.xs).semantics { heading() },
            style = MaterialTheme.typography.titleMedium)
        LazyRow(Modifier.fillMaxWidth(), row, contentPadding = PaddingValues(horizontal = Spacing.lg), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            itemsIndexed(stickers, key = { _, it -> it.id }) { _, sticker ->
                HomeSticker(app, sticker, Modifier.size(80.dp), sticker.id in playing, MaterialTheme.sd.tile, inset = 5.dp) { open(sticker.id) }
            }
        }
    }
}

private const val READY_PLAYING = 2
