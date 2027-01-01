package app.stickerdock.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.vector.ImageVector
import app.stickerdock.discover.RemoteSticker
import coil3.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope

/** The side of a tile in a strip. It grows with the phone's font size like the words beside it. */
private val StripTile = 92.dp

internal val DiscoverGridMargin = 6.dp
internal val DiscoverGridGap = 3.dp
internal val DiscoverTileShape = RoundedCornerShape(Spacing.sm)
internal val DiscoverArtInset = 2.dp

@Composable
internal fun discoverTileColor(): Color = lerp(MaterialTheme.colorScheme.background, MaterialTheme.sd.tile, 0.55f)

/** The words of the wall; tests read them from here. */
internal object WallText {
    /** What TalkBack says a hold does on the wall. */
    const val PEEK = "Quick look"
    const val HINT = "Tap a sticker to open it. Hold it for a quick look."
    const val FRESH = "Fresh pack"
    const val SOUNDS = "With sound"
    const val NEW = "New today"
    const val PACKS = "Packs"
    /** The first circle: your own stickers, ready to send. */
    const val YOURS = "Yours"
    const val MORE = "More like this"
}

/** One band of the wall. [tile] draws a sticker with its gestures and is told the colour a big one glows in; [pack] draws the pack. */
@Composable
internal fun StickerBand(block: StickerBlock, columns: Int, pack: @Composable (Modifier, Color) -> Unit = { _, _ -> },
                         tile: @Composable (RemoteSticker, Modifier, Color?) -> Unit) {
    if (!block.shape.big) return WallRow(columns) { i, size -> block.stickers.getOrNull(i)?.let { tile(it, size, null) } }
    val glow = bigGlow(block.turn)
    WallBand(block.shape, block.bigIndex, columns) {
        block.stickers.forEachIndexed { i, sticker ->
            if (block.shape.pack && i == block.bigIndex) pack(Modifier.fillMaxSize(), glow)
            tile(sticker, Modifier.fillMaxSize(), glow.takeIf { !block.shape.pack && i == block.bigIndex })
        }
    }
}

/** What lights the big places, one after the other. Not mango, violet or magenta: those mean something in this app. */
@Composable
private fun bigGlow(turn: Int): Color = BigGlows[turn % BigGlows.size].copy(alpha = if (isDarkSd()) 0.35f else 0.25f)
private val BigGlows = listOf(Color(0xFFFF6B57), Color(0xFF19B8A6), Color(0xFF3E8BFF), Color(0xFF8BC34A))

/** Light from the middle of a big tile that is gone before its edge. */
internal fun Modifier.glowing(color: Color?): Modifier =
    if (color == null) this else background(Brush.radialGradient(0f to color, 1f to color.copy(alpha = 0f)))

/** The wall's outline while it loads, in the shapes that will fill it. */
@Composable
internal fun BandPlaceholder(index: Int, columns: Int, mixed: Boolean, compact: Boolean = true) {
    val shape = if (mixed) WALL_PATTERN[index % WALL_PATTERN.size] else BlockShape.ROW
    val quiet = if (compact) Modifier.clip(DiscoverTileShape).background(discoverTileColor())
        else Modifier.clip(TileShape).background(MaterialTheme.sd.tile)
    val margin = if (compact) DiscoverGridMargin else Spacing.md
    val gap = if (compact) DiscoverGridGap else TileGap
    if (!shape.big) WallRow(columns, margin, gap) { _, size -> Box(size.then(quiet)) }
    else WallBand(shape, if (shape.left) 0 else columns - 2, columns) { repeat(1 + 2 * (columns - 2)) { Box(quiet) } }
}

/** Two rows high: its children as they are read, the one at [bigIndex] four times the size at its side. */
@Composable
private fun WallBand(shape: BlockShape, bigIndex: Int, columns: Int, content: @Composable () -> Unit) {
    Layout(content, Modifier.fillMaxWidth().padding(horizontal = DiscoverGridMargin)) { measurables, constraints ->
        val gap = DiscoverGridGap.roundToPx()
        val width = constraints.maxWidth
        // Edges are rounded one by one, so the last column ends exactly where the rows above and below it do.
        fun x(column: Int) = (width + gap) * column / columns
        val row = (width + gap) / columns
        val bigColumn = if (shape.left) 0 else columns - 2
        val free = (0 until columns * 2).filter { it % columns !in bigColumn..bigColumn + 1 }.iterator()
        val places = measurables.mapIndexed { i, measurable ->
            val span = if (i == bigIndex) 2 else 1
            val cell = if (i == bigIndex) bigColumn else free.next()
            val left = x(cell % columns)
            Triple(measurable.measure(Constraints.fixed(x(cell % columns + span) - gap - left, row * span - gap)), left, cell / columns * row)
        }
        layout(width, row * 2 - gap) { places.forEach { (tile, left, top) -> tile.place(left, top) } }
    }
}

/** [columns] equal squares beside each other, with the page's side margins. */
@Composable
internal fun WallRow(columns: Int, margin: Dp = DiscoverGridMargin, gap: Dp = DiscoverGridGap, tile: @Composable (Int, Modifier) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = margin), horizontalArrangement = Arrangement.spacedBy(gap)) {
        repeat(columns) { i -> Box(Modifier.weight(1f).aspectRatio(1f)) { tile(i, Modifier.fillMaxSize()) } }
    }
}

/** A strip's heading. With [onClick] the whole line leads to all of it. */
@Composable
internal fun StripHead(title: String, sub: String? = null, icon: ImageVector? = null, tint: Color = MaterialTheme.colorScheme.onSurface,
                      onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = "See all", onClick = onClick) else Modifier)
        .semantics(mergeDescendants = true) { heading() }.heightIn(min = if (onClick != null) 48.dp else 40.dp).padding(horizontal = Spacing.md),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = tint)
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        Text(sub.orEmpty(), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (onClick != null) Icon(DockIcons.ChevronRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A heading over one row of stickers that slides sideways. [ranked] numbers them. */
@Composable
private fun StickerStrip(stickers: List<RemoteSticker>, ranked: Boolean, head: @Composable () -> Unit,
                         tile: @Composable (RemoteSticker, Modifier) -> Unit) {
    val side = StripTile * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) {
        head()
        LazyRow(contentPadding = PaddingValues(horizontal = Spacing.md), horizontalArrangement = Arrangement.spacedBy(TileGap)) {
            itemsIndexed(stickers, key = { _, sticker -> sticker.id }) { index, sticker ->
                Box(Modifier.size(side)) {
                    tile(sticker, Modifier.fillMaxSize())
                    if (ranked) PlaceBadge(index + 1, Modifier.align(Alignment.TopStart).padding(Spacing.xs))
                }
            }
        }
    }
}

/** Discover stickers for your words, in the violet that marks what is made for you. */
@Composable
internal fun ForYouStrip(pick: ForYouPick, stickers: List<RemoteSticker>, onSeeAll: () -> Unit, tile: @Composable (RemoteSticker, Modifier) -> Unit) =
    StickerStrip(stickers, ranked = false, head = { StripHead(ForYouText.TITLE, ForYouText.from(pick.terms), DockIcons.Sparkle, MaterialTheme.sd.pop, onSeeAll) }, tile)

/** The stickers people used and liked most, each with its number. */
@Composable
internal fun TopStickersStrip(days: Int, stickers: List<RemoteSticker>, tile: @Composable (RemoteSticker, Modifier) -> Unit) =
    StickerStrip(stickers, ranked = true, head = { StripHead(TopText.stickers(days)) }, tile)

/** What was published in the last day, newest first. */
@Composable
internal fun NewStrip(stickers: List<RemoteSticker>, tile: @Composable (RemoteSticker, Modifier) -> Unit) =
    StickerStrip(stickers, ranked = false, head = { StripHead(WallText.NEW) }, tile)

/** The stickers people can hear in WhatsApp. The heading carries the same speaker as the tiles, so the mark explains itself. */
@Composable
internal fun SoundStrip(stickers: List<RemoteSticker>, onSeeAll: () -> Unit, tile: @Composable (RemoteSticker, Modifier) -> Unit) =
    StickerStrip(stickers, ranked = false, head = { StripHead(WallText.SOUNDS, icon = DockIcons.Sound, onClick = onSeeAll) }, tile)

/**
 * A held sticker, large and playing, with the same actions as its page: Like, Send, Save, and under them the rest. It stays when the finger
 * lifts, until something is done, Back, or a tap beside it. One with a sound plays it on a tap; the others open their page.
 * [onVoice] is null where the phone can't make sounds.
 */
@Composable
internal fun StickerPeek(app: AppModel, sticker: RemoteSticker, scope: CoroutineScope, onOpen: () -> Unit, onSave: () -> Unit,
                         onReport: () -> Unit, onDismiss: () -> Unit, onVoice: (() -> Unit)? = null) {
    val reduceMotion = LocalReduceMotion.current
    val grow = remember { Animatable(if (reduceMotion) 1f else 0.88f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 700f)) }
    val low = isLowAndWide()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        DialogBars(isDarkSd())
        val whole = Modifier.graphicsLayer { scaleX = grow.value; scaleY = grow.value }.padding(vertical = Spacing.lg)
            .clip(RoundedCornerShape(Radius.xl)).background(MaterialTheme.colorScheme.surface)
        if (low) Row(whole, verticalAlignment = Alignment.CenterVertically) {
            PeekPicture(app, sticker, onOpen, onReport, Modifier.width(260.dp))
            PeekActions(app, sticker, scope, onOpen, onSave, onVoice, onDismiss, Modifier.width(300.dp))
        } else Column(whole.fillMaxWidth(0.9f).widthIn(max = 420.dp)) {
            // The picture gives way on a small screen; the actions never do.
            PeekPicture(app, sticker, onOpen, onReport, Modifier.weight(1f, fill = false).fillMaxWidth())
            PeekActions(app, sticker, scope, onOpen, onSave, onVoice, onDismiss, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun PeekPicture(app: AppModel, sticker: RemoteSticker, onOpen: () -> Unit, onReport: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val listen = rememberListen(app, sticker)
    var menu by remember { mutableStateOf(false) }
    Column(modifier) {
        // The menu floats on the picture's corner: a row of its own stood empty above most stickers.
        Box(Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 380.dp).aspectRatio(1f, matchHeightConstraintsFirst = true)
            ) {
            Box(Modifier.fillMaxSize().clickable(role = Role.Button, onClickLabel = if (listen != null) ListenText.LISTEN else StickerGestures.OPEN,
                onClick = listen?.toggle ?: onOpen).padding(Spacing.sm),
                contentAlignment = Alignment.Center) {
                AsyncImage(rememberArt(app.discover.imageUrl(sticker.filePath), play = !LocalReduceMotion.current), sticker.spokenName(),
                    Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                if (listen != null) ListenPill(listen, sticker.soundMs, Modifier.align(Alignment.BottomCenter))
            }
            Box(Modifier.align(Alignment.TopEnd)) {
                IconButton({ menu = true }) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.sd.tile), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.MoreVert, "More", Modifier.size(20.dp), tint = colors.onSurface)
                    }
                }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text("Report this sticker") }, { menu = false; onReport() })
                }
            }
        }
        if (sticker.aiGenerated) Text("AI-generated", Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun PeekActions(app: AppModel, sticker: RemoteSticker, scope: CoroutineScope, onOpen: () -> Unit, onSave: () -> Unit,
                        onVoice: (() -> Unit)?, onDismiss: () -> Unit, modifier: Modifier) {
    val snackbar = LocalSnackbar.current
    var sending by remember { mutableStateOf(false) }
    val saved = remoteStickerSaved(app, sticker)
    Column(modifier.verticalScroll(rememberScrollState()).padding(Spacing.lg), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        // It stays while the sticker downloads, so "Getting it…" is seen, and goes when the share sheet comes.
        StickerActions(app, sticker, null, saved, saving = false, sending, onSave = { onSave(); onDismiss() },
            onSend = { SendFirst.sendRemote(app, sticker, scope, snackbar) { busy -> sending = busy; if (!busy) onDismiss() } })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally)) {
            QuietButton(WallText.MORE, DockIcons.Similar, onClick = onOpen)
            if (onVoice != null) QuietButton(SoundText.ADD, DockIcons.Mic, onClick = onVoice)
        }
    }
}
