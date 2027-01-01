package app.stickerdock.ui

import app.stickerdock.discover.RemotePack
import app.stickerdock.discover.RemoteSticker

/** One row of Discover's sticker wall. [stickers] stand in the order the eye reads them, which is also the order a sticker's page swipes through. */
internal data class StickerBlock(val stickers: List<RemoteSticker>) {
    val key get() = "block-${stickers.first().id}"
}

/** Columns of the wall on a phone held upright. */
internal const val WALL_COLUMNS = 3
private const val MAX_WALL_COLUMNS = 8
/** A strip shows five of a pack's stickers, so one that can fill them is picked first. */
private const val FEATURED_STICKERS = 5

/** As many tiles of at least [TileMin] as fit beside each other: a wider screen shows more stickers, never bigger ones. */
internal fun wallColumns(widthDp: Float): Int =
    ((widthDp - 2 * Spacing.md.value + TileGap.value) / (TileMin + TileGap).value).toInt().coerceIn(WALL_COLUMNS, MAX_WALL_COLUMNS)

/**
 * The sticker wall: rows of equal tiles, best first. Loading another page only adds rows. While there is [more] to
 * load, a row that is not full yet is kept back, so nothing on screen changes its place when the rest arrives.
 */
internal fun stickerBlocks(stickers: List<RemoteSticker>, columns: Int = WALL_COLUMNS, more: Boolean = false): List<StickerBlock> {
    val rows = stickers.chunked(columns)
    return rows.filterIndexed { i, row -> !more || i == 0 || row.size == columns }.map(::StickerBlock)
}

/** Which stickers of the wall play by themselves: the first moving one of every [ROWS_PER_PLAYING] rows, so two or three on a screen. */
internal fun wallPlaying(rows: List<StickerBlock>): Set<String> =
    rows.chunked(ROWS_PER_PLAYING).mapNotNullTo(HashSet()) { part -> part.firstNotNullOfOrNull { row -> row.stickers.firstOrNull { it.animated } }?.id }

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
    data class Wall(val block: StickerBlock) : DiscoverItem { override val key get() = block.key }
    /** One pack as a slim strip. One from the ranking alone ([ranked]) has its own key: the list may bring the same pack later. */
    data class Pack(val pack: RemotePack, val ranked: Boolean = false) : DiscoverItem {
        override val key get() = if (ranked) "top-pack-${pack.id}" else "pack-${pack.id}"
    }
}

/** Rows of the wall before each strip: twelve stickers on a phone. */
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
 * Browse: the wall starts at once and runs on; from the second time on, after every [BANDS_PER_STRIP] rows comes one strip: "For you", what is
 * ranked, or one pack, [featured] first. Every strip has its own place in the wall, so one that arrives late, or not at
 * all, never moves the others. When the wall has ended the strips left over follow it. The row of stickers with [sounds]
 * comes before all of them, after [BANDS_BEFORE_SOUNDS] rows, and the row of [new] ones after [BANDS_BEFORE_NEW].
 * A search leads with the best packs it found.
 */
internal fun discoverItems(packs: List<RemotePack>, stickers: List<RemoteSticker>, searching: Boolean, featured: RemotePack?,
                           forYou: Boolean, topStickers: Boolean = false, topPacks: List<RemotePack> = emptyList(), hint: Boolean = false,
                           columns: Int = WALL_COLUMNS, more: Boolean = false, sounds: Boolean = false, new: Boolean = false): List<DiscoverItem> = buildList {
    val wall = stickerBlocks(stickers, columns, more).map { DiscoverItem.Wall(it) }
    if (searching) {
        packs.take(FOUND_PACKS).forEach { add(DiscoverItem.Pack(it)) }
        addAll(wall)
        return@buildList
    }
    val queue = ArrayDeque(listOfNotNull(featured) + packs.filter { it.id != featured?.id })
    // Judged by the first page of packs only: more of them arriving must not take a ranked pack out of its place.
    val listed = packs.take(FIRST_PACKS).map { it.id }
    val unlisted = topPacks.filter { it.id !in listed }
    fun strip(i: Int): DiscoverItem? = when (i) {
        FOR_YOU_STRIP -> DiscoverItem.ForYou.takeIf { forYou }
        TOP_STICKERS_STRIP -> DiscoverItem.TopStickers.takeIf { topStickers }
        in TOP_PACK_STRIPS -> unlisted.getOrNull(TOP_PACK_STRIPS.indexOf(i))?.let { DiscoverItem.Pack(it, ranked = true) }
        else -> queue.removeFirstOrNull()?.let { DiscoverItem.Pack(it) }
    }
    val places = (wall.size / BANDS_PER_STRIP - 1).coerceAtLeast(0)
    wall.forEachIndexed { i, band ->
        add(band)
        if (hint && i + 1 == minOf(BANDS_BEFORE_HINT, wall.size)) add(DiscoverItem.Hint)
        if (sounds && i + 1 == minOf(BANDS_BEFORE_SOUNDS, wall.size)) add(DiscoverItem.Sounds)
        if (new && i + 1 == BANDS_BEFORE_NEW) add(DiscoverItem.New)
        if (i >= BANDS_PER_STRIP && (i + 1) % BANDS_PER_STRIP == 0) strip(i / BANDS_PER_STRIP - 1)?.let(::add)
    }
    if (!more || wall.isEmpty()) {
        val last = maxOf(TOP_PACK_STRIPS.last(), places) + packs.size + 1
        addAll((places..last).mapNotNull(::strip).take(STRIPS_AT_THE_END))
    }
}
