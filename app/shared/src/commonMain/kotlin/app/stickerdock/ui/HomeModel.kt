package app.stickerdock.ui

import app.stickerdock.core.StickerKind
import app.stickerdock.core.Tags
import app.stickerdock.library.StickerItem

/** Stickers on Home's grid: three rows of three on a phone, two rows of five where there is room. */
internal const val HOME_COLUMNS = 3
internal const val HOME_STICKERS = 9
private const val WIDE_COLUMNS = 5

/** How many recent, liked and new stickers to consider for the ready row. */
internal const val HOME_POOL = 24

/** A handful of stickers is shown big, two to a row, so a new library does not look like a gap. */
internal fun homeColumns(stickers: Int, wide: Boolean): Int = when {
    wide -> WIDE_COLUMNS
    stickers <= 4 -> 2
    else -> HOME_COLUMNS
}

/** Whole rows only, as near to [HOME_STICKERS] as the columns allow. */
internal fun homeGridSize(columns: Int): Int = (HOME_STICKERS + columns - 1) / columns * columns

/** The big row at the top: at most this many stickers. */
internal const val HERO_STICKERS = 8

/**
 * The ready row draws from liked, moving, newest and recently used stickers. Moving stickers lead,
 * and even a library with one sticker has a row.
 */
internal fun homeHero(recent: List<StickerItem>, liked: List<StickerItem>, moving: List<StickerItem>, newest: List<StickerItem>,
                      limit: Int = HERO_STICKERS): List<StickerItem> {
    val sources = listOf(liked, moving, newest, recent)
    val pool = LinkedHashMap<String, StickerItem>()
    for (i in 0 until sources.maxOf { it.size }) sources.forEach { from -> from.getOrNull(i)?.let { pool.getOrPut(it.id) { it } } }
    if (pool.isEmpty()) return emptyList()
    return pool.values.sortedBy { if (it.kind == StickerKind.ANIMATED) 0 else 1 }.take(limit)
}

/**
 * The sticker that stands for each mood word, from the person's own [matches] for it. One with the word itself comes
 * before one that only has it inside another word or in its pack's name, then a moving one before a still one. No
 * sticker stands for two moods; a word left without one keeps its emoji.
 */
internal fun moodFaces(words: List<String>, matches: Map<String, List<StickerItem>>): Map<String, StickerItem> {
    val used = HashSet<String>()
    return buildMap {
        words.forEach { word ->
            matches[word].orEmpty().filter { it.id !in used }.minByOrNull { item ->
                val text = "${item.label} ${item.tags} ${item.autoTags} ${item.autoCaption}"
                val fit = when {
                    word.lowercase() in Tags.split(text) -> 0
                    text.contains(word, ignoreCase = true) -> 1
                    else -> 2
                }
                fit * 2 + if (item.kind == StickerKind.ANIMATED) 0 else 1
            }?.let { put(word, it); used += it.id }
        }
    }
}

/** Home stays focused on finding and sending stickers. */
internal enum class HomeSection { SEARCH, MOODS, HERO, WAITING, RESULTS, START, DISCOVER }

internal fun homeSections(loaded: Boolean, searching: Boolean, hasStickers: Boolean, discover: Boolean): List<HomeSection> = buildList {
    add(HomeSection.SEARCH)
    add(HomeSection.MOODS)
    when {
        searching -> add(HomeSection.RESULTS)
        !loaded -> add(HomeSection.WAITING)
        hasStickers -> add(HomeSection.HERO)
        else -> {
            add(HomeSection.START)
            if (discover) add(HomeSection.DISCOVER)
        }
    }
}
