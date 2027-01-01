package app.stickerdock

import app.stickerdock.core.Rating
import app.stickerdock.core.StickerKind
import app.stickerdock.discover.RemotePack
import app.stickerdock.discover.RemoteSticker
import app.stickerdock.library.StickerItem
import app.stickerdock.ui.DiscoverItem
import app.stickerdock.ui.HERO_STICKERS
import app.stickerdock.ui.HomeSection
import app.stickerdock.ui.LikeText
import app.stickerdock.ui.discoverItems
import app.stickerdock.ui.featuredPack
import app.stickerdock.ui.homeHero
import app.stickerdock.ui.homeSections
import app.stickerdock.ui.moodFaces
import app.stickerdock.ui.playingIds
import app.stickerdock.ui.BlockShape
import app.stickerdock.ui.WALL_PATTERN
import app.stickerdock.ui.stickersPerPack
import app.stickerdock.ui.stickerBlocks
import app.stickerdock.ui.topicFaces
import app.stickerdock.ui.wallPlaying
import app.stickerdock.ui.wallColumns
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** What Reply and Discover show and in what order, so the two keep their different jobs. */
class HomeAndDiscoverModelTest {
    private fun stickers(count: Int) = (1..count).map { RemoteSticker("s$it", filePath = "$it.webp") }
    private fun pack(id: String, count: Int = 12, rating: String = "general") = RemotePack(id, id, stickerCount = count, rating = rating)

    @Test fun replyShowsMoodsFirstAndKeepsEmptyAndSearchStatesDistinct() {
        assertEquals(listOf(HomeSection.MOODS, HomeSection.HERO), homeSections(true, false, true, true))
        assertEquals(listOf(HomeSection.MOODS, HomeSection.START, HomeSection.DISCOVER), homeSections(true, false, false, true))
        assertEquals(listOf(HomeSection.MOODS, HomeSection.WAITING), homeSections(false, false, false, true))
        assertEquals(listOf(HomeSection.MOODS, HomeSection.RESULTS), homeSections(true, true, true, true))
    }

    private fun own(id: String, moving: Boolean = false, label: String = id, tags: String = "") = StickerItem(id, id,
        if (moving) StickerKind.ANIMATED else StickerKind.STATIC, Rating.GENERAL, false, 1, 1, label, tags, "", "IMPORT", null, false, 0)

    @Test fun theBigRowLeadsWithMovingStickersAndLeavesSmallLibrariesToTheGrid() {
        val still = (1..9).map { own("s$it") }
        val moving = listOf(own("m1", moving = true), own("m2", moving = true))
        val hero = homeHero(recent = still.take(2), liked = listOf(still[4]), moving = moving, newest = still)
        assertEquals(listOf("m1", "m2", "s5", "s1", "s2", "s3", "s4", "s6"), hero.map { it.id }, "moving first, then a turn from each source, none twice")
        assertEquals(5, homeHero(emptyList(), emptyList(), moving, still.take(3)).size, "small libraries have a ready row too")
        assertEquals(HERO_STICKERS, homeHero(emptyList(), emptyList(), emptyList(), (1..40).map { own("n$it") }).size)
    }

    @Test fun aMoodIsShownByTheStickerThatSaysItBest() {
        val packOnly = own("pack", moving = true, label = "Holi")
        val inside = own("inside", moving = true, label = "Lollipop")
        val word = own("word", label = "Itna lol")
        val moving = own("moving", moving = true, tags = "sad lol")
        val faces = moodFaces(listOf("lol", "sad", "party"), mapOf("lol" to listOf(packOnly, inside, word, moving), "sad" to listOf(moving)))
        assertEquals(mapOf("lol" to moving), faces, "one sticker stands for one mood; the others keep their emoji")
        assertEquals(word, moodFaces(listOf("lol"), mapOf("lol" to listOf(packOnly, inside, word)))["lol"])
        assertEquals(inside, moodFaces(listOf("lol"), mapOf("lol" to listOf(packOnly, inside)))["lol"])
    }

    @Test fun onlyTheFirstMovingOnesPlay() {
        assertEquals(setOf("a", "c"), playingIds(listOf(own("a", true), own("b"), own("c", true), own("d", true)), 2))
    }

    @Test fun theWallIsRowsOfEqualTilesInTheirOrder() {
        val wall = stickerBlocks(stickers(14))
        assertEquals(listOf(3, 3, 3, 3, 2), wall.map { it.stickers.size })
        assertEquals(stickers(14), wall.flatMap { it.stickers }, "every sticker once, in the order it came")
        assertEquals(wall.take(4), stickerBlocks(stickers(40)).take(4))
    }

    @Test fun twoOrThreeMovingStickersPlayOnAScreen() {
        val list = stickers(18).map { if (it.id in listOf("s4", "s6", "s11")) it.copy(kind = "animated") else it }
        assertEquals(setOf("s4", "s11"), wallPlaying(stickerBlocks(list)), "the first moving one of every three rows")
        assertEquals(setOf("s4"), wallPlaying(stickerBlocks(list.take(8))), "more rows never stop one that plays")
    }

    @Test fun nothingAlreadyOnTheWallMovesWhenAnotherPageArrives() {
        val list = stickers(120)
        val first = stickerBlocks(list.take(58), more = true)
        assertEquals(57, first.sumOf { it.stickers.size }, "a row that is not full waits")
        assertEquals(first, stickerBlocks(list).take(first.size))
        assertEquals(58, stickerBlocks(list.take(58), more = false).sumOf { it.stickers.size }, "at the end everything is shown")
        assertEquals(2, stickerBlocks(stickers(2), more = true).sumOf { it.stickers.size }, "and a lone short page is never hidden")
    }

    @Test fun aWiderScreenGetsMoreColumnsNotGiantTiles() {
        assertEquals(listOf(3, 3, 3, 4, 6, 8, 8), listOf(320f, 360f, 384f, 411f, 600f, 840f, 1200f).map { wallColumns(it) })
        assertEquals(listOf(4, 4, 4, 4, 2), stickerBlocks(stickers(18), columns = 4).map { it.stickers.size })
    }

    @Test fun aTopicIsShownByAStickerOfItButNeverByAnAdultOneOrAChild() {
        val list = listOf("office", "baby", "adult", "office", "dark", "unknown").mapIndexed { i, topic -> stickers(6)[i].copy(category = topic) }
        assertEquals(mapOf("office" to "s1", "dark" to "s5"), topicFaces(list, listOf("office", "baby", "dark", "adult")).mapValues { it.value.id })
        assertEquals(emptyMap(), topicFaces(list.map { it.copy(rating = "adult") }, listOf("office", "dark")))
    }

    private fun keys(packs: List<RemotePack>, count: Int, forYou: Boolean = false, topStickers: Boolean = false, topPacks: List<RemotePack> = emptyList(),
                     featured: RemotePack? = null, hint: Boolean = false, more: Boolean = false) =
        discoverItems(packs, stickers(count), false, featured, forYou, topStickers, topPacks, hint, more = more).map { it.key }

    @Test fun theWallMixesBigStickersAndPacksAndKeepsTheReadingOrder() {
        val list = stickers(40).map { if (it.id in listOf("s3", "s14")) it.copy(kind = "animated") else it }
        val wall = stickerBlocks(list, mixed = true, packs = 1, morePacks = false)
        assertEquals(listOf(BlockShape.BIG_LEFT, BlockShape.ROW, BlockShape.PACK_RIGHT, BlockShape.ROW, BlockShape.BIG_RIGHT, BlockShape.ROW, BlockShape.BIG_LEFT, BlockShape.ROW),
            wall.take(8).map { it.shape }, "where no pack is left a big sticker takes its place")
        assertEquals("s3", wall[0].big?.id, "the moving one of the band is the big one")
        assertEquals("s14" to 1, wall[4].big?.id to wall[4].bigIndex, "at the right it is read after the small one of the upper row")
        assertEquals(list.map { it.id }.toSet(), wall.flatMap { it.stickers }.map { it.id }.toSet())
        assertEquals(40, wall.sumOf { it.stickers.size }, "every sticker once")
        assertEquals(setOf("s3", "s14"), wallPlaying(wall))
        // Across a wider screen the big places leave two rows of small ones beside them.
        assertEquals(listOf(13, 8, 12, 8), stickerBlocks(stickers(60), columns = 8, mixed = true, packs = 9).take(4).map { it.stickers.size })
        listOf(3, 5, 8).forEach { columns ->
            val two = stickerBlocks(stickers(400), columns, mixed = true, packs = 99).take(WALL_PATTERN.size)
            assertEquals(two.sumOf { it.stickers.size }, 2 * stickersPerPack(columns))
        }
    }

    @Test fun aPackThatArrivesLateFindsItsPlaceKeptFree() {
        val few = stickerBlocks(stickers(120), mixed = true, packs = 1, morePacks = true)
        assertEquals(few, stickerBlocks(stickers(120), mixed = true, packs = 20), "nothing moves when the other packs come")
        val first = stickerBlocks(stickers(58), mixed = true, packs = 20, more = true)
        assertEquals(first, stickerBlocks(stickers(120), mixed = true, packs = 20).take(first.size), "nor when more stickers do")
        assertEquals(58, stickerBlocks(stickers(58), mixed = true, packs = 20).sumOf { it.stickers.size }, "at the end everything is shown")
    }

    @Test fun browsePutsTheFreshPackFirstAndWhatIsLeftAfterTheWall() {
        val packs = listOf(pack("a"), pack("b"), pack("c"))
        fun items(count: Int) = discoverItems(packs, stickers(count), false, packs[1], forYou = true, hint = true)
        fun inside(count: Int) = items(count).filterIsInstance<DiscoverItem.Wall>().mapNotNull { it.pack?.id }
        assertEquals(listOf("b", "a"), inside(22), "the fresh pack leads")
        assertEquals(List(4) { "wall" } + "hint" + List(4) { "wall" } + listOf("for-you", "pack-c"),
            items(22).map { if (it is DiscoverItem.Wall) "wall" else it.key }, "no pack twice")
        // Only packs, or only stickers, is still a page.
        assertEquals(listOf("pack-a", "pack-b", "pack-c"), keys(packs, 0, featured = packs[0]))
        assertEquals(listOf("block-s1"), keys(emptyList(), 2))
    }

    @Test fun stickersWithSoundStandAfterTheFirstPackAndMoveNoStrip() {
        fun items(sounds: Boolean, count: Int = 24) = discoverItems(listOf(pack("a")), stickers(count), false, null, forYou = true, hint = true, sounds = sounds)
            .map { it.key }.map { if (it.startsWith("block")) "wall" else it }
        assertEquals(List(4) { "wall" } + listOf("hint", "sounds", "wall"), items(sounds = true).take(7))
        assertEquals(items(sounds = false), items(sounds = true) - "sounds", "without it nothing else changes")
        assertEquals(listOf("wall", "hint", "sounds"), items(sounds = true, count = 2).take(3), "a short wall still has the row")
        assertFalse("sounds" in discoverItems(emptyList(), stickers(9), searching = true, featured = null, forYou = false, sounds = true).map { it.key })
    }

    @Test fun whatIsNewTodayStandsBeforeForYouAndMovesNothing() {
        fun items(new: Boolean, count: Int = 60) = discoverItems(listOf(pack("a")), stickers(count), false, null, forYou = true, new = new, more = true).map { it.key }
        val all = items(new = true)
        assertEquals(listOf("new-today", "for-you"), all.filterNot { it.startsWith("block") })
        assertEquals(6, all.takeWhile { it != "new-today" }.count { it.startsWith("block") })
        assertEquals(items(new = false), all - "new-today")
        assertFalse("new-today" in items(new = true, count = 9), "a short wall is new enough by itself")
        assertFalse("new-today" in discoverItems(emptyList(), stickers(60), searching = true, featured = null, forYou = false, new = true).map { it.key })
    }

    @Test fun aStripThatArrivesLateMovesNoOtherStrip() {
        val packs = (1..20).map { pack("p$it") }
        fun places(forYou: Boolean, top: Boolean) = keys(packs, 160, forYou, top, if (top) listOf(pack("p2"), pack("x"), pack("y")) else emptyList(), more = true)
            .let { all -> all.filterNot { it.startsWith("block") }.associateWith { key -> all.takeWhile { it != key }.count { it.startsWith("block") } } }
        val all = places(forYou = true, top = true)
        assertEquals(mapOf("for-you" to 8, "top-stickers" to 16, "top-pack-x" to 28, "top-pack-y" to 44), all)
        assertEquals(all - "for-you", places(forYou = false, top = true))
        assertEquals(all.filterKeys { it == "for-you" }, places(forYou = true, top = false))
    }

    @Test fun rankedPacksTheListLacksGetTheirOwnPlace() {
        val all = keys(listOf(pack("a")), 9, forYou = true, topStickers = true, topPacks = listOf(pack("a"), pack("x"), pack("y")))
        assertEquals(listOf("for-you", "top-stickers", "top-pack-x", "top-pack-y"), all.filterNot { it.startsWith("block") })
        assertFalse(discoverItems(listOf(pack("a")), stickers(9), searching = true, featured = null, forYou = false, topStickers = true, topPacks = listOf(pack("x")))
            .any { it.key.startsWith("top-") }, "a search answers the search")
    }

    @Test fun likeCountsAreShortAndHiddenWhileLow() {
        assertNull(LikeText.count(null))
        assertNull(LikeText.count(2))
        assertEquals(listOf("3", "999", "1k", "1.2k", "9.9k", "12k"), listOf(3, 999, 1_050, 1_234, 9_999, 12_345).map(LikeText::count))
    }

    @Test fun aSearchListsFoundPacksThenStickers() {
        val items = discoverItems(listOf(pack("a")), stickers(6), searching = true, featured = null, forYou = false)
        assertEquals(listOf("pack-a", "block-s1", "block-s4"), items.map { it.key })
    }

    @Test fun theFeaturedPackIsNewToYouAndAnAdultOneOnlyLeadsItsOwnTopic() {
        val packs = listOf(pack("adult", rating = "adult"), pack("mine"), pack("small", count = 3), pack("full"))
        assertEquals("full", featuredPack(packs, null) { it.id == "mine" }?.id)
        assertEquals("adult", featuredPack(packs, "adult") { false }?.id)
        assertEquals("small", featuredPack(packs.take(3), null) { it.id == "mine" }?.id)
        assertNull(featuredPack(packs, null) { true })
    }
}
