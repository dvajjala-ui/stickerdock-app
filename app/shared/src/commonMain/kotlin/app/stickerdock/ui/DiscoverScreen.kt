package app.stickerdock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import app.stickerdock.core.DeepLinkInbox
import app.stickerdock.core.DeepLinks
import app.stickerdock.discover.DiscoverRules
import app.stickerdock.discover.FeedPager
import app.stickerdock.discover.ForYou
import app.stickerdock.discover.MotionFilter
import app.stickerdock.discover.PackSort
import app.stickerdock.discover.RemotePack
import app.stickerdock.discover.RemoteSticker
import app.stickerdock.discover.SearchText
import app.stickerdock.library.StickerItem
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val DISCOVER_PAGE = 60
private const val PACK_PAGE = 20
/** Pack search answers in one go (the search function takes no offset). */
private const val PACK_SEARCH_ROWS = 40
private const val PLACEHOLDER_BANDS = 4
/** Rows left below the screen when the next page is asked for. */
private const val LOAD_AHEAD = 8
/** From further down than this, going to the top jumps here and glides the rest. */
private const val TOP_GLIDE = 6
private const val LIST_MAX_AGE_MS = 10 * 60_000L
private const val SUGGESTED_STICKERS = 12

private enum class DiscoverTab { BROWSE, PACKS }

/**
 * Discover: find something new to add. It opens on Browse ([discoverItems]): a slim search and filter head, then the
 * sticker wall from edge to edge, with slim strips (with sound, "For you", a pack, what is ranked) between its bands. Topics
 * and the type filter narrow all of it, and search too. The full pack list is behind "Packs". A pack opens its page;
 * a sticker opens its page on a tap and is held up large, with Send first, when held.
 */
@Composable
@OptIn(ExperimentalComposeUiApi::class)
fun DiscoverScreen(app: AppModel, modifier: Modifier, scope: CoroutineScope, onOpenPack: (RemotePack) -> Unit,
                   onOpenSticker: (RemoteSticker) -> Unit) = BoxWithConstraints(modifier.fillMaxSize()) {
    val client = app.discover
    val ui = app.discoverUi
    val snackbar = LocalSnackbar.current
    if (!client.configured) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState("Discover is warming up",
                "Fresh AI-made reaction stickers and packs appear here once the StickerDock feed is connected. " +
                    "Everything else works offline.")
        }
        return@BoxWithConstraints
    }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var motion by rememberSaveable { mutableStateOf(MotionFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    /** Your own stickers instead of everyone's: the first circle. */
    var yours by rememberSaveable { mutableStateOf(false) }
    var tabChoice by rememberSaveable { mutableStateOf<DiscoverTab?>(null) }
    var packSort by rememberSaveable { mutableStateOf(PackSort.BEST) }
    var focused by remember { mutableStateOf(false) }
    var askAge by remember { mutableStateOf(false) }
    // What the user was doing when the 18+ gate appeared; it runs once they confirm, so the gate costs no extra tap.
    var afterAge by remember { mutableStateOf<(() -> Unit)?>(null) }
    /** The sticker being held up for a quick look, and the row it stands in. */
    var peek by remember { mutableStateOf<Pair<RemoteSticker, List<RemoteSticker>>?>(null) }
    var report by remember { mutableStateOf<RemoteSticker?>(null) }
    var refreshKey by remember { mutableStateOf(0) }
    var pulling by remember { mutableStateOf(false) }
    val adult = app.adultEnabled
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    // 18+ can be switched off in Settings while its chip is selected here: leave the 18+ category with it.
    LaunchedEffect(adult) { if (!adult && category == "adult") category = null }
    // Typing settles for 350 ms before the list switches, so results don't blank out on every keystroke. What is sent
    // is trimmed and capped; a blank field is never a search.
    var search by remember { mutableStateOf(SearchText.clean(query)) }
    LaunchedEffect(query) { if (query.isNotBlank()) delay(350); search = SearchText.clean(query) }
    val searching = search.isNotEmpty()

    /** Runs [text] as a search right away (a recent search, a mood, a tag) and remembers it. */
    fun runSearch(text: String) {
        query = text.take(SearchText.MAX)
        search = SearchText.clean(text)
        keyboard?.hide(); focus.clearFocus()
        if (search.isNotEmpty()) ui.noteSearch(search)
    }
    /** A search that led somewhere (opened, sent, saved) is worth remembering even if Search was never pressed. */
    fun noteUse() { if (searching) ui.noteSearch(search) }

    // A tag or a category another screen asked for (sticker page tags, a pack page's "More in …").
    val request = ui.request
    LaunchedEffect(request) {
        if (request == null) return@LaunchedEffect
        ui.request = null
        yours = false
        category = request.category?.takeIf { it != "adult" || adult }
        motion = MotionFilter.ALL
        query = request.query.take(SearchText.MAX)
        search = SearchText.clean(request.query)
        if (search.isNotEmpty()) { ui.noteSearch(search); tabChoice = DiscoverTab.BROWSE } else tabChoice = null
    }

    // One pager per list and filter set, kept in DiscoverUi so a pack page or another tab doesn't lose your place.
    // A pager outlives this screen, so it holds the filter values it was made for, not this screen's state.
    val filters = listOf(category, motion, search, adult)
    val includeAdultInFeed = adult && category == "adult"
    val pager = remember(filters) {
        val (inCategory, inMotion, words) = Triple(category, motion, search)
        ui.stickerPager(filters) {
            FeedPager<RemoteSticker>(DISCOVER_PAGE, { it.id }) { offset, limit ->
                if (words.isNotEmpty()) ui.search.searchStickers(words, includeAdultInFeed, inCategory, inMotion, offset, limit)
                else ui.search.feed(includeAdultInFeed, inCategory, inMotion, offset, limit)
            }
        }
    }
    val feed by pager.state.collectAsState()
    val packPager = remember(filters) {
        val (inCategory, inMotion, words) = Triple(category, motion, search)
        ui.packPager(filters) {
            FeedPager<RemotePack>(PACK_PAGE, { it.id }) { offset, limit ->
                when {
                    words.isEmpty() -> ui.search.packs(includeAdultInFeed, inCategory, inMotion, offset, limit)
                    offset > 0 -> emptyList()
                    else -> ui.search.searchPacks(words, includeAdultInFeed, inCategory, inMotion, PACK_SEARCH_ROWS)
                }
            }
        }
    }
    val packFeed by packPager.state.collectAsState()
    LaunchedEffect(packFeed.items, adult) { ui.loadPreviews(packFeed.items, adult) }
    val tab = tabChoice ?: DiscoverTab.BROWSE
    // Your own stickers, so the app can open here and still have them one tap away. A search is about Discover alone.
    val ready = rememberReady(app, HOME_POOL).orEmpty()
    val own = yours && ready.isNotEmpty() && !searching && tab == DiscoverTab.BROWSE
    // The phone's Back undoes the search, then what was chosen, before it leaves Discover.
    BackHandler(enabled = query.isNotBlank() || own || tab == DiscoverTab.PACKS || category != null || motion != MotionFilter.ALL) {
        if (query.isNotBlank()) { query = ""; search = "" } else { category = null; motion = MotionFilter.ALL; yours = false }
        tabChoice = null
    }
    // Searching must not reuse the browse offset. Keep the browse and pack positions when clearing the query,
    // and start at the top when the user asks for a different set of results.
    // Everything keeps its own place, so leaving a topic leads back to where the person was.
    val everything = key(adult) { rememberLazyListState() }
    val browseList = if (category == null && motion == MotionFilter.ALL) everything else key(category, motion, adult) { rememberLazyListState() }
    val packList = key(category, motion, adult) { rememberLazyListState() }
    val searchStickers = key(category, motion, adult, search) { rememberLazyListState() }
    val searchPacks = key(category, motion, adult, search) { rememberLazyListState() }
    val ownList = rememberLazyListState()
    val list = when {
        own -> ownList
        tab == DiscoverTab.PACKS -> if (searching) searchPacks else packList
        searching -> searchStickers
        else -> browseList
    }

    // "For you" (TODO 13): stickers like the ones this person sends, likes and saves, and the moods picked on the
    // first-run page, chosen on the phone. "Top this week" is the same for everyone. Both only on the unfiltered page.
    LaunchedEffect(adult, refreshKey) {
        val fresh = pulling
        launch { ui.loadTop(adult, app.library.nowMillis(), LIST_MAX_AGE_MS, fresh) }
        launch { ui.loadSounds(app.library.nowMillis(), LIST_MAX_AGE_MS, fresh) }
        launch { ui.loadNew(app.library.nowMillis(), LIST_MAX_AGE_MS, fresh) }
        val taste = withContext(Dispatchers.Default) { TasteSource.read(app, adult = false) }
        ui.loadForYou(taste.chosen, false, ForYou.day(app.library.nowMillis()), fresh, taste::signals, taste::owns)
    }

    LaunchedEffect(pager, packPager, refreshKey) {
        // A list that is already there stays (coming back from a page); a pull, a first visit, a failed load or a
        // list older than ten minutes fetches.
        val now = app.library.nowMillis()
        val fresh = pulling || now - ui.listsLoadedAt(filters) > LIST_MAX_AGE_MS
        fun <T> stale(state: FeedPager.State<T>) = fresh || !state.loaded || (state.error != null && state.items.isEmpty())
        val packsStale = stale(packPager.state.value)
        val stickersStale = stale(pager.state.value)
        if (packsStale || stickersStale) ui.noteListsLoaded(filters, now)
        launch { if (packsStale) packPager.refresh() }
        if (stickersStale) { ui.forgetWallLikes(); pager.refresh() }
        pulling = false
    }
    // Discover's tab tapped while Discover is open: back to the top, then what is new (task 32). Far down it jumps close first, so it is always quick.
    val reduceMotion = LocalReduceMotion.current
    val toTopBefore = remember { ui.toTop }
    LaunchedEffect(ui.toTop) {
        if (ui.toTop == toTopBefore) return@LaunchedEffect
        if (own) { yours = false; return@LaunchedEffect }
        if (reduceMotion || list.firstVisibleItemIndex > TOP_GLIDE) list.scrollToItem(if (reduceMotion) 0 else TOP_GLIDE)
        if (!reduceMotion) list.animateScrollToItem(0)
        if (!pulling) { pulling = true; refreshKey++ }
    }
    val columns = wallColumns(maxWidth.value)
    // Packs the person hid stay out of the lists, but a search still finds them.
    val packs = remember(packFeed.items, searching, app.hiddenPackIds) {
        if (searching) packFeed.items else packFeed.items.filter { it.id !in app.hiddenPackIds }
    }
    val nearEnd by remember(list) { derivedStateOf {
        val info = list.layoutInfo
        (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - LOAD_AHEAD
    } }
    LaunchedEffect(pager, packPager, tab, own, nearEnd, columns, feed.items.size, packFeed.items.size, packs.size) {
        if (!nearEnd || own) return@LaunchedEffect
        // The wall has packs in its big places, so a long scroll needs more packs as well.
        if (tab == DiscoverTab.PACKS || feed.items.size / stickersPerPack(columns) >= packs.size) packPager.loadMore()
        if (tab == DiscoverTab.BROWSE) pager.loadMore()
    }

    LaunchedEffect(feed.items, ui.likesTurn) { ui.loadWallLikes(feed.items.map { it.id }) }

    val packsEmpty = packFeed.loaded && !packFeed.loading && packFeed.error == null && packFeed.items.isEmpty()
    val stickersEmpty = feed.loaded && !feed.loading && feed.error == null && feed.items.isEmpty()
    val narrowed = searching || category != null || motion != MotionFilter.ALL
    LaunchedEffect(feed.items, narrowed) {
        if (!narrowed) ui.topicFaces = topicFaces(feed.items, DISCOVER_CATEGORIES.mapNotNull { it.first }) + ui.topicFaces
    }
    val deadEnd = narrowed && packsEmpty && (tab == DiscoverTab.PACKS || stickersEmpty)
    // Never a dead end: under "nothing for …" come the moods and the newest stickers.
    var newest by remember { mutableStateOf(emptyList<RemoteSticker>()) }
    LaunchedEffect(deadEnd, adult) {
        if (!deadEnd) return@LaunchedEffect
        newest = try {
            ui.search.feed(adult, limit = SUGGESTED_STICKERS)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
    }
    val suggested = if (deadEnd) DiscoverRules.stickers(newest, adult) else emptyList()

    fun gated(sticker: RemoteSticker, action: () -> Unit) {
        if (sticker.adult && !adult) { afterAge = action; askAge = true } else action()
    }
    fun save(sticker: RemoteSticker) = gated(sticker) { noteUse(); SendFirst.saveRemote(app, sticker, scope, snackbar) }
    /** Opens [sticker]; its page swipes on through [row], the wall or strip it stands in, in the order shown there. */
    fun open(sticker: RemoteSticker, row: List<RemoteSticker>) = gated(sticker) { noteUse(); ui.keep(sticker, row); onOpenSticker(sticker) }
    /** "Not for me" on a row; null in a search, where hiding changes nothing. */
    fun hide(pack: RemotePack): (() -> Unit)? = if (searching) null else { { scope.hidePack(app, snackbar, pack.id) } }
    fun openPack(pack: RemotePack) { noteUse(); ui.keep(pack); onOpenPack(pack) }
    @Composable
    fun WallTile(sticker: RemoteSticker, size: Modifier, row: List<RemoteSticker>, play: Boolean = false, glow: Color? = null) = Box(size) {
        // Tap = the sticker's page, hold = a quick look, Save (a TalkBack action too). 18+ asks for age first. Only a
        // few of the wall play ([wallPlaying]), and none does with Reduce motion on.
        StickerTile(rememberArt(client.imageUrl(sticker.filePath), play = play && !reduceMotion), sticker.spokenName(),
            Modifier.fillMaxSize(), animated = sticker.animated, sound = sticker.hasSound, blurred = sticker.adult && !adult, square = false, glow = glow,
            shape = CompactTileShape, tint = compactTileColor(), artPadding = if (glow == null) CompactArtInset else Spacing.sm,
            onClickLabel = StickerGestures.OPEN, onLongClickLabel = WallText.PEEK,
            onSave = { save(sticker) }, onClick = { open(sticker, row) },
            onLongClick = { gated(sticker) { ui.notePeeked(); peek = sticker to row } })
        LikeCount(ui.likes[sticker.id], Modifier.align(Alignment.BottomStart).padding(Spacing.xs))
    }
    fun tabLabel(t: DiscoverTab): String {
        val label = if (t == DiscoverTab.PACKS) WallText.PACKS else "Stickers"
        if (!searching) return label
        val state: FeedPager.State<*> = if (t == DiscoverTab.PACKS) packFeed else feed
        if (!state.loaded || state.error != null) return label
        return "$label · ${state.items.size}${if (state.end) "" else "+"}"
    }

    // Chosen once per list, so a pack does not leave its place at the head of the strip while it is being added.
    val featured = remember(packPager, packs.firstOrNull()?.id, category, app.hiddenPackIds) {
        featuredPack(packs, category) { app.library.packByRemote(it.id) != null }
    }
    val forYou = ui.forYou
    // Filtered again when drawn: turning 18+ off must clear the row before the new one arrives.
    val mine = if (category == null && motion == MotionFilter.ALL) DiscoverRules.stickers(forYou?.stickers.orEmpty(), false) else emptyList()
    val top = ui.top?.takeIf { category == null && motion == MotionFilter.ALL }
    val topStickers = DiscoverRules.stickers(top?.stickers?.rows.orEmpty(), false).takeIf { it.size >= TOP_MIN }.orEmpty()
    val topPacks = remember(top, app.hiddenPackIds) {
        DiscoverRules.packs(top?.packs?.rows.orEmpty(), false).filter { it.id !in app.hiddenPackIds }.takeIf { it.size >= TOP_MIN }.orEmpty()
    }
    val withSound = if (category == null && motion == MotionFilter.ALL) DiscoverRules.stickers(ui.sounds, false, motion = MotionFilter.SOUND) else emptyList()
    val newToday = if (category == null && motion == MotionFilter.ALL) DiscoverRules.stickers(ui.newToday, false) else emptyList()
    // Shown until the first quick look; it stays for this visit, so nothing moves under the finger that is holding.
    val hint = remember { !ui.peeked }
    val morePacks = !packFeed.end && packFeed.error == null
    val browse = remember(packs, morePacks, feed.items, feed.end, searching, featured, mine.isEmpty(), topStickers.isEmpty(), topPacks, columns, withSound.isEmpty(), newToday.isEmpty()) {
        discoverItems(packs, feed.items, searching, featured, forYou = mine.isNotEmpty(),
            topStickers = topStickers.isNotEmpty(), topPacks = topPacks, hint = hint, columns = columns, more = !feed.end,
            sounds = withSound.isNotEmpty(), new = newToday.isNotEmpty(), morePacks = morePacks)
    }
    /** Why a pack stands where it does. */
    fun packNote(pack: RemotePack): String? {
        val place = topPacks.indexOfFirst { it.id == pack.id } + 1
        return if (searching) null else if (pack.id == featured?.id) WallText.FRESH else if (place > 0) TopText.pack(place, top?.packs?.days ?: 7) else null
    }
    /** The wall as it is read, which is the order a sticker's page swipes through. */
    val wall = remember(browse) { browse.filterIsInstance<DiscoverItem.Wall>().flatMap { it.block.stickers } }
    val playing = remember(browse, searching) { if (searching) emptySet() else wallPlaying(browse.filterIsInstance<DiscoverItem.Wall>().map { it.block }) }
    val openOwn = rememberStickerOpener(app)
    val ownPlaying = remember(ready) { playingIds(ready, OWN_PLAYING) }
    val packsWaiting = packFeed.items.isEmpty() && packFeed.error == null && (packFeed.loading || !packFeed.loaded)
    val stickersWaiting = feed.items.isEmpty() && feed.error == null && (feed.loading || !feed.loaded)

    PullToRefreshBox(pulling, onRefresh = { pulling = true; refreshKey++ }, modifier = Modifier.fillMaxSize()
        // Behind a sticker held up, the wall steps back. Android before 12 draws no blur; the dialog's shade is enough there.
        .then(if (peek != null) Modifier.blur(20.dp) else Modifier)) {
    LazyColumn(Modifier.fillMaxSize(), state = list,
        contentPadding = PaddingValues(bottom = Spacing.xl + LocalDockSpace.current), verticalArrangement = Arrangement.spacedBy(CompactGridGap)) {
        item(key = "header") {
            val side = Modifier.padding(horizontal = Spacing.md)
            Column {
                // The field and what it offers are one focus area. With a mouse or a keyboard a press moves the focus
                // to what was pressed; watching the field alone closed the recent searches under the pointer, before
                // the press on one of them (or on its ×) could count.
                Column(Modifier.onFocusChanged { focused = it.hasFocus }) {
                    SearchPill(query, { typed ->
                        // A pasted pack link or pack code opens that pack instead of searching for it.
                        val link = DeepLinks.fromSearch(typed)
                        if (link != null) { query = ""; DeepLinkInbox.open(link) } else query = typed.take(SearchText.MAX)
                    }, "Search, or paste a pack code", onSearch = { runSearch(query) }, modifier = side)
                    // In the field with nothing typed: what you searched before, then moods to try. Never a blank start,
                    // and — like Sticker.ly's Recent + Suggested — the moods stay reachable even once there is a history.
                    if (focused && query.isBlank()) {
                        if (ui.history.isNotEmpty()) {
                            RecentSearches(ui.history, onPick = ::runSearch, onRemove = ui::forgetSearch,
                                onClear = ui::clearHistory)
                            SectionTitle("Suggested")
                        }
                        MoodChips(::runSearch)
                    }
                }
                val suggesting = focused && query.isBlank()
                // While a search runs the circles make room, unless one of them narrows it.
                if (!suggesting && (!searching || category != null)) TopicCircles(app, ready.firstOrNull(), own, category, packs = tab == DiscoverTab.PACKS && !searching,
                    loaded = feed.loaded || feed.error != null, onYours = { yours = !own; category = null; motion = MotionFilter.ALL; tabChoice = null },
                    onPacks = { yours = false; tabChoice = if (tab == DiscoverTab.PACKS) null else DiscoverTab.PACKS },
                    onTopic = { key ->
                        yours = false
                        if (key == "adult" && !adult) askAge = true else category = key.takeIf { it != category }
                    })
                // One row of filters, once something is chosen or searched for: stickers or packs, then the type.
                if (narrowed || tab == DiscoverTab.PACKS) ChipRow(MotionFilter.entries - MotionFilter.ALL, selected = { motion == it }, label = { it.label },
                    onClick = { motion = if (motion == it) MotionFilter.ALL else it }, contentPadding = PaddingValues(horizontal = Spacing.md),
                    lead = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            DiscoverTab.entries.forEach { DockChip(tabLabel(it), tab == it, { tabChoice = it }) }
                            Box(Modifier.size(1.dp, 20.dp).background(MaterialTheme.colorScheme.outline))
                        }
                    })
                if (searching && tab == DiscoverTab.PACKS && packs.size > 1) PackSortChip(packSort, { packSort = it }, side)
                val packsFailed = packFeed.error != null && packFeed.items.isEmpty()
                val stickersFailed = feed.error != null && feed.items.isEmpty()
                // One tap retries whatever failed, so the other half is not still broken afterwards.
                val retry = {
                    if (packFeed.error != null) scope.launch { packPager.retry() }
                    if (feed.error != null) scope.launch { pager.retry() }
                    Unit
                }
                Box(side) { when {
                    packsFailed && (stickersFailed || tab == DiscoverTab.PACKS) -> LoadFailed(retry)
                    tab == DiscoverTab.BROWSE && stickersFailed -> LoadFailed(retry, text = "Couldn't load stickers. Check your connection.")
                    tab == DiscoverTab.BROWSE && packsFailed -> LoadFailed(retry, text = "Couldn't load packs. Check your connection.")
                    deadEnd -> NothingFound(
                        what = if (tab == DiscoverTab.PACKS) "packs" else "stickers", search = search,
                        filtered = category != null || motion != MotionFilter.ALL,
                        onClearFilters = { category = null; motion = MotionFilter.ALL },
                        // The other tab may have what this one lacks.
                        other = if (tab == DiscoverTab.PACKS && feed.items.isNotEmpty())
                            "See stickers" to { tabChoice = DiscoverTab.BROWSE } else null,
                        onMood = ::runSearch, hasNewest = suggested.isNotEmpty())
                    tab == DiscoverTab.PACKS && packsEmpty -> Text("No packs here yet. New ones are built from fresh stickers every day.",
                        Modifier.padding(vertical = Spacing.sm), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    tab == DiscoverTab.BROWSE && stickersEmpty && !packsWaiting -> Text(when {
                        searching -> "No stickers for “$search” yet, only packs."
                        packsEmpty -> "Nothing here yet. New stickers arrive every day."
                        else -> "Only packs here so far. New stickers arrive every day."
                    }, Modifier.padding(vertical = Spacing.sm), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } }
            }
        }
        if (own) {
            items(ready.chunked(columns), key = { "own-${it.first().id}" }) { row ->
                WallRow(columns) { i, size -> row.getOrNull(i)?.let { item ->
                    HomeSticker(app, item, size, item.id in ownPlaying, MaterialTheme.sd.tile, inset = 6.dp) { openOwn(item.id) }
                } }
            }
            if (mine.isNotEmpty()) item(key = "own-for-you") { forYou?.let { pick ->
                ForYouStrip(pick, mine, onSeeAll = { pick.terms.firstOrNull()?.let(::runSearch) }) { sticker, size -> WallTile(sticker, size, mine) }
            } }
        } else if (tab == DiscoverTab.PACKS) {
            // Placeholder rows while the first page is on its way.
            if (packsWaiting) items(3, key = { "pack-wait-$it" }) { PackRowPlaceholder() }
            items(if (searching) packSort.sort(packs) else packs, key = { "pack-${it.id}" }) { pack ->
                DiscoverPackRow(app, pack, scope, blurred = pack.adult && !adult, divider = true, onHide = hide(pack)) { openPack(pack) }
            }
            if (packFeed.items.isNotEmpty()) item(key = "pack-footer") {
                ListFooter(packFeed, onRetry = { scope.launch { packPager.retry() } },
                    end = if (searching) "That's every pack for “$search”." else "That's every pack for now. Pull down for new ones.")
            }
        } else {
            // Strips wait for the wall they belong in; a search's packs lead, so they need not.
            items(if (stickersWaiting && !searching) emptyList() else browse, key = { it.key }, contentType = { it::class }) { item ->
                when (item) {
                    is DiscoverItem.Wall -> StickerBand(item.block, columns, pack = { size, glow ->
                        PackHand(app, item.pack, size, glow, blurred = item.pack?.adult == true && !adult, note = item.pack?.let(::packNote),
                            onHide = item.pack?.let(::hide)) { item.pack?.let(::openPack) }
                    }) { sticker, size, glow -> WallTile(sticker, size, wall, sticker.id in playing, glow) }
                    DiscoverItem.Hint -> Text(WallText.HINT, Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xs),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    DiscoverItem.ForYou -> forYou?.let { pick ->
                        ForYouStrip(pick, mine, onSeeAll = { pick.terms.firstOrNull()?.let(::runSearch) }) { sticker, size -> WallTile(sticker, size, mine) }
                    }
                    DiscoverItem.Sounds -> SoundStrip(withSound, onSeeAll = { motion = MotionFilter.SOUND }) { sticker, size -> WallTile(sticker, size, withSound) }
                    DiscoverItem.New -> NewStrip(newToday) { sticker, size -> WallTile(sticker, size, newToday) }
                    is DiscoverItem.Pack -> {
                        DiscoverPackRow(app, item.pack, scope, blurred = item.pack.adult && !adult, onHide = hide(item.pack), note = packNote(item.pack)) { openPack(item.pack) }
                    }
                    DiscoverItem.TopStickers -> TopStickersStrip(top?.stickers?.days ?: 7, topStickers) { sticker, size -> WallTile(sticker, size, topStickers) }
                }
            }
            if (stickersWaiting) items(PLACEHOLDER_BANDS, key = { "wait-$it" }) { BandPlaceholder(it, columns, mixed = !searching) }
            if (feed.items.isNotEmpty()) item(key = "feed-footer") {
                ListFooter(feed, onRetry = { scope.launch { pager.retry() } },
                    end = if (searching) "That's everything for “$search”." else "You've seen everything here. Pull down for new ones.")
            }
        }
        // Shown under "nothing found" on either tab; these are stickers, so they open and share like the rest.
        if (!own) items(stickerBlocks(suggested, columns), key = { "new-${it.key}" }) { block ->
            StickerBand(block, columns) { sticker, size, _ -> WallTile(sticker, size, suggested) }
        }
    }
    }

    val voice = rememberVoice(app)
    peek?.let { held ->
        val (sticker, row) = held
        StickerPeek(app, sticker, scope, onOpen = { peek = null; open(sticker, row) }, onSave = { save(sticker) },
            onReport = { peek = null; report = sticker }, onDismiss = { if (peek === held) peek = null },
            onVoice = voice?.let { add -> { peek = null; add(sticker) } })
    }
    report?.let { ReportDialog(app, "sticker", it.id, onDismiss = { report = null }) }
    if (askAge) AgeGateDialog(
        onConfirm = {
            app.setAdult(true); askAge = false
            val resume = afterAge; afterAge = null
            if (resume != null) resume() else category = "adult"
        },
        onDismiss = { askAge = false; afterAge = null })
}

/**
 * What to look at, as round pictures with a word: your own stickers first, then packs, then the topics, each shown by a sticker
 * of it. A tap chooses, a second tap goes back to everything. Until the first stickers are [loaded] the circles stay empty instead of showing
 * a sign that turns into a sticker.
 */
@Composable
private fun TopicCircles(app: AppModel, mine: StickerItem?, yours: Boolean, category: String?, packs: Boolean, loaded: Boolean,
                         onYours: () -> Unit, onPacks: () -> Unit, onTopic: (String) -> Unit) {
    val faces = app.discoverUi.topicFaces
    val topics = DISCOVER_CATEGORIES.drop(1)
    val row = rememberLazyListState()
    val lead = if (mine == null) 1 else 2
    // Your own arrive a moment after the row and stand first. A row nobody has moved shows them, instead of keeping its place.
    var hadYours by remember { mutableStateOf(mine != null) }
    SideEffect {
        if (mine != null && !hadYours) {
            hadYours = true
            if (row.firstVisibleItemIndex == 0 && row.firstVisibleItemScrollOffset == 0) row.requestScrollToItem(0)
        }
    }
    // A topic chosen on another page ("More in Office") may stand further along the row.
    LaunchedEffect(category, lead) {
        val at = topics.indexOfFirst { it.first == category }
        if (at >= 0 && row.layoutInfo.visibleItemsInfo.none { it.index == at + lead }) row.animateScrollToItem(at + lead)
    }
    LazyRow(Modifier.fillMaxWidth().padding(bottom = Spacing.xs), row, contentPadding = PaddingValues(horizontal = Spacing.sm)) {
        if (mine != null) item(key = "yours") {
            RoundPick(WallText.YOURS, yours, onPick = onYours, diameter = CompactPickDiameter) {
                LiveSticker(app, mine, Modifier.fillMaxSize(), false, round = true)
            }
        }
        item(key = "packs") {
            RoundPick(WallText.PACKS, packs, onPick = onPacks, diameter = CompactPickDiameter) { Icon(DockIcons.Library, null, Modifier.size(24.dp)) }
        }
        items(topics, key = { it.first!! }) { (key, word) ->
            RoundPick(word, category == key, onPick = { onTopic(key!!) }, diameter = CompactPickDiameter) {
                val face = faces[key]
                if (face != null) AsyncImage(rememberArt(app.discover.imageUrl(face.filePath), play = false), null,
                    Modifier.fillMaxSize().padding(Spacing.xs), contentScale = ContentScale.Fit)
                else if (loaded) RoundSign(TOPIC_SIGNS[key] ?: word.take(1))
            }
        }
    }
}

private const val OWN_PLAYING = 3

/** The no-results block: says what was not found, then offers ways on (fewer filters, the other tab, moods, new stickers). */
@Composable
private fun NothingFound(what: String, search: String, filtered: Boolean, onClearFilters: () -> Unit,
                         other: Pair<String, () -> Unit>?, onMood: (String) -> Unit, hasNewest: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(if (search.isNotEmpty()) "No $what for “$search” yet." else "No $what here yet.",
            style = MaterialTheme.typography.titleMedium)
        if (filtered || other != null) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (filtered) OutlinedButton(onClearFilters, Modifier.heightIn(min = 48.dp)) { Text("Clear filters") }
            other?.let { (label, action) -> OutlinedButton(action, Modifier.heightIn(min = 48.dp)) { Text(label) } }
        }
        Text("Try a mood", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MoodChips(onMood, Modifier.bleed(Spacing.md))
        if (hasNewest) Text("Newest stickers", Modifier.padding(top = Spacing.sm), style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The end of a loaded list: loading more, a retry, or that this was all. */
@Composable
private fun ListFooter(state: FeedPager.State<*>, onRetry: () -> Unit, end: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = Spacing.md), contentAlignment = Alignment.Center) {
        when {
            state.error != null -> TextButton(onRetry, Modifier.heightIn(min = 48.dp)) { Text("Couldn't load more · Try again") }
            state.loading -> CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
            state.end -> Text(end, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun AgeGateDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(onDismiss,
        title = { Text("18+ stickers") },
        text = {
            Text("This section has adult humour, with double meanings and savage, dark jokes. No nudity. " +
                "Confirm you are 18 or older to see it. You can turn it off any time in Settings.")
        },
        confirmButton = { TextButton(onConfirm) { Text("I'm 18 or older") } },
        dismissButton = { TextButton(onDismiss) { Text("Not now") } })
}
