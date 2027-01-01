package app.stickerdock.ui

import androidx.compose.ui.unit.Dp
import app.stickerdock.discover.RemotePack
import app.stickerdock.discover.RemoteSticker

/** One band of Discover's sticker wall: a row of equal tiles, or two rows with one big place, for a sticker or a pack, at a side. */
internal enum class BlockShape(val big: Boolean = true, val pack: Boolean = false, val left: Boolean = true) {
    ROW(big = false), BIG_LEFT, BIG_RIGHT(left = false), PACK_LEFT(pack = true), PACK_RIGHT(pack = true, left = false)
}

/** [stickers] stand in the order the eye reads them, which is also the order a sticker's page swipes through. [turn] counts the big places. */
internal data class StickerBlock(val stickers: List<RemoteSticker>, val shape: BlockShape = BlockShape.ROW, val turn: Int = 0, val packPlace: Int = -1) {
    val key get() = "block-${stickers.first().id}"

    /** Where the big place is among the tiles: at the head on the left; on the right, after the small ones of the upper row. */
    val bigIndex get() = if (!shape.big) -1 else if (shape.left) 0 else (if (shape.pack) stickers.size else stickers.size - 1) / 2
    val big get() = if (shape.big && !shape.pack) stickers[bigIndex] else null
}

/** Columns of the wall on a phone held upright. */
internal const val WALL_COLUMNS = 3
private const val MAX_WALL_COLUMNS = 8
/** A strip shows five of a pack's stickers, so one that can fill them is picked first. */
private const val FEATURED_STICKERS = 5

/** As many tiles of at least [TileMin] as fit beside each other: a wider screen shows more stickers, never bigger ones. */
internal fun wallColumns(widthDp: Float, margin: Dp = DiscoverGridMargin, gap: Dp = DiscoverGridGap): Int =
    ((widthDp - 2 * margin.value + gap.value) / (TileMin + gap).value).toInt().coerceIn(WALL_COLUMNS, MAX_WALL_COLUMNS)

/** The wall's rhythm: a big sticker, a pack, each time on the other side, with a plain row to rest the eye in between. */
internal val WALL_PATTERN = listOf(BlockShape.BIG_LEFT, BlockShape.ROW, BlockShape.PACK_RIGHT, BlockShape.ROW,
    BlockShape.BIG_RIGHT, BlockShape.ROW, BlockShape.PACK_LEFT, BlockShape.ROW)

/** How many stickers the wall shows for every pack in it. */
internal fun stickersPerPack(columns: Int): Int = 6 * columns - 7

/**
 * The sticker wall, best first. [mixed] follows [WALL_PATTERN]; without it every tile is equal, which is quicker to
 * compare in a search. A big place goes to the first moving sticker of its band, because that one plays by itself.
 * There are [packs] to fill the packs' places. While [morePacks] are on their way a place beyond them is kept free;
 * when none will come a big sticker takes it.
 *
 * Another page only adds bands. While there is [more] to load, stickers that don't fill a band yet are kept back, so
 * nothing on screen changes its place when the rest arrives.
 */
internal fun stickerBlocks(stickers: List<RemoteSticker>, columns: Int = WALL_COLUMNS, more: Boolean = false, mixed: Boolean = false,
                           packs: Int = 0, morePacks: Boolean = false): List<StickerBlock> = buildList {
    val small = 2 * (columns - 2)                       // beside a big place: two rows of what it leaves
    var at = 0
    var turn = 0
    var place = 0
    while (at < stickers.size) {
        var shape = if (mixed) WALL_PATTERN[size % WALL_PATTERN.size] else BlockShape.ROW
        if (shape.pack && place >= packs && !morePacks) shape = if (shape.left) BlockShape.BIG_LEFT else BlockShape.BIG_RIGHT
        val need = if (!shape.big) columns else if (shape.pack) small else small + 1
        val part = stickers.subList(at, minOf(at + need, stickers.size))
        if (part.size < need) {
            if (!more || isEmpty()) part.chunked(columns).forEach { add(StickerBlock(it)) }
            break
        }
        at += need
        add(when {
            !shape.big -> StickerBlock(part)
            shape.pack -> StickerBlock(part, shape, turn++, place++)
            else -> {
                val big = part.firstOrNull { it.animated } ?: part.first()
                val rest = part.filter { it !== big }
                val before = if (shape.left) 0 else small / 2
                StickerBlock(rest.take(before) + big + rest.drop(before), shape, turn++)
            }
        })
    }
}

/** Which stickers of the wall play by themselves: every big one that moves, and where there is none the first moving one of [ROWS_PER_PLAYING] bands. */
internal fun wallPlaying(rows: List<StickerBlock>): Set<String> = rows.chunked(ROWS_PER_PLAYING).flatMapTo(HashSet()) { part ->
    part.mapNotNull { it.big?.takeIf { big -> big.animated } }
        .ifEmpty { listOfNotNull(part.firstNotNullOfOrNull { row -> row.stickers.firstOrNull { it.animated } }) }.map { it.id }
}

private const val ROWS_PER_PLAYING = 3

/**
 * A picture for each of [topics]: the first sticker of the loaded ones that belongs to it. [WITHOUT_FACE] keep their
 * sign: "Cute" can show a child, and its circle stands in one row with the word "18+".
 */
internal fun topicFaces(stickers: List<RemoteSticker>, topics: List<String>): Map<String, RemoteSticker> = buildMap {
    for (sticker in stickers) {
        val topic = sticker.category ?: continue
        if (!sticker.adult && topic in topics && topic !in WITHOUT_FACE) getOrPut(topic) { sticker }
    }
}

private val WITHOUT_FACE = setOf("baby", "adult")

/**
 * The first pack Discover shows: the newest one the person does not have yet. An 18+ pack leads only its
 * own topic, never the general page (contracts/RULES.md). Null when every loaded pack is already theirs.
 */
internal fun featuredPack(packs: List<RemotePack>, category: String?, owned: (RemotePack) -> Boolean): RemotePack? {
    val fresh = packs.filter { (!it.adult || category == "adult") && !owned(it) }
    return fresh.firstOrNull { it.stickerCount >= FEATURED_STICKERS } ?: fresh.firstOrNull()
}

/** What Discover's Browse page is made of, in order: bands of the wall, and the slim strips between them. */
internal sealed interface DiscoverItem {
    val key: String

    data object Hint : DiscoverItem { override val key get() = "hint" }
    data object ForYou : DiscoverItem { override val key get() = "for-you" }
    data object TopStickers : DiscoverItem { override val key get() = "top-stickers" }
    data object New : DiscoverItem { override val key get() = "new-today" }
    data object Sounds : DiscoverItem { override val key get() = "sounds" }
    /** [pack] stands in the band's big place. */
    data class Wall(val block: StickerBlock, val pack: RemotePack? = null) : DiscoverItem { override val key get() = block.key }
    /** One pack as a slim strip, in a search and after the wall. One from the ranking alone ([ranked]) has its own key: the list may bring the same pack later. */
    data class Pack(val pack: RemotePack, val ranked: Boolean = false) : DiscoverItem {
        override val key get() = if (ranked) "top-pack-${pack.id}" else "pack-${pack.id}"
    }
}

/** Bands of the wall before each strip: a big sticker, a pack and two plain rows. */
internal const val BANDS_PER_STRIP = 4
/** The first screen is stickers only; then comes the line about tapping and holding, and the stickers with sound. */
private const val BANDS_BEFORE_HINT = 4
private const val BANDS_BEFORE_SOUNDS = 4
/** What came in today stands between the stickers with sound and "For you". */
private const val BANDS_BEFORE_NEW = 6
/** Which strip of the wall is not a pack of the list: "For you", the ranked stickers, and ranked packs the list lacks. */
private const val FOR_YOU_STRIP = 0
private const val TOP_STICKERS_STRIP = 2
private val TOP_PACK_STRIPS = listOf(5, 9, 13)
private const val FIRST_PACKS = 20
/** Strips under a wall that has ended, or under none. */
private const val STRIPS_AT_THE_END = 10
/** Packs a search shows above its stickers; its Packs tab has them all. */
private const val FOUND_PACKS = 2

/**
 * Browse: the wall starts at once and runs on, with the packs in its big places, [featured] first. From the second time
 * on, after every [BANDS_PER_STRIP] bands there is room for one strip: "For you", or what is ranked. Every strip has its own place in the wall, so one that arrives late, or not at
 * all, never moves the others. When the wall has ended the strips and packs left over follow it. The row of stickers with [sounds]
 * comes before all of them, after [BANDS_BEFORE_SOUNDS] rows, and the row of [new] ones after [BANDS_BEFORE_NEW].
 * A search leads with the best packs it found.
 */
internal fun discoverItems(packs: List<RemotePack>, stickers: List<RemoteSticker>, searching: Boolean, featured: RemotePack?,
                           forYou: Boolean, topStickers: Boolean = false, topPacks: List<RemotePack> = emptyList(), hint: Boolean = false,
                           columns: Int = WALL_COLUMNS, more: Boolean = false, sounds: Boolean = false, new: Boolean = false,
                           morePacks: Boolean = false): List<DiscoverItem> = buildList {
    if (searching) {
        packs.take(FOUND_PACKS).forEach { add(DiscoverItem.Pack(it)) }
        stickerBlocks(stickers, columns, more).forEach { add(DiscoverItem.Wall(it)) }
        return@buildList
    }
    val queue = listOfNotNull(featured) + packs.filter { it.id != featured?.id }
    val wall = stickerBlocks(stickers, columns, more, mixed = true, queue.size, morePacks).map { DiscoverItem.Wall(it, queue.getOrNull(it.packPlace)) }
    val left = ArrayDeque(queue.drop(wall.count { it.pack != null }))
    // Judged by the first page of packs only: more of them arriving must not take a ranked pack out of its place.
    val listed = packs.take(FIRST_PACKS).map { it.id }
    val unlisted = topPacks.filter { it.id !in listed }
    fun strip(i: Int, ended: Boolean): DiscoverItem? = when (i) {
        FOR_YOU_STRIP -> DiscoverItem.ForYou.takeIf { forYou }
        TOP_STICKERS_STRIP -> DiscoverItem.TopStickers.takeIf { topStickers }
        in TOP_PACK_STRIPS -> unlisted.getOrNull(TOP_PACK_STRIPS.indexOf(i))?.let { DiscoverItem.Pack(it, ranked = true) }
        else -> if (ended) left.removeFirstOrNull()?.let { DiscoverItem.Pack(it) } else null
    }
    val places = (wall.size / BANDS_PER_STRIP - 1).coerceAtLeast(0)
    wall.forEachIndexed { i, band ->
        add(band)
        if (hint && i + 1 == minOf(BANDS_BEFORE_HINT, wall.size)) add(DiscoverItem.Hint)
        if (sounds && i + 1 == minOf(BANDS_BEFORE_SOUNDS, wall.size)) add(DiscoverItem.Sounds)
        if (new && i + 1 == BANDS_BEFORE_NEW) add(DiscoverItem.New)
        if (i >= BANDS_PER_STRIP && (i + 1) % BANDS_PER_STRIP == 0) strip(i / BANDS_PER_STRIP - 1, ended = false)?.let(::add)
    }
    if (!more || wall.isEmpty()) {
        val last = maxOf(TOP_PACK_STRIPS.last(), places) + packs.size + 1
        addAll((places..last).mapNotNull { strip(it, ended = true) }.take(STRIPS_AT_THE_END))
    }
}
