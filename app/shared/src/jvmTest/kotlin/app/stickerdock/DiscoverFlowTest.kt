package app.stickerdock

import app.stickerdock.core.Rating
import app.stickerdock.library.AddResult
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.map.Mapper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.stickerdock.core.DeepLinkInbox
import app.stickerdock.core.OggOpus
import app.stickerdock.core.Sha256
import app.stickerdock.db.StickerDatabase
import app.stickerdock.discover.DiscoverClient
import app.stickerdock.discover.SearchHistory
import app.stickerdock.host.HostActions
import app.stickerdock.host.ImportProgress
import app.stickerdock.host.Prefs
import app.stickerdock.host.SoundWork
import app.stickerdock.host.TargetKind
import app.stickerdock.host.WhatsAppState
import app.stickerdock.host.WhatsAppTarget
import app.stickerdock.library.Origin
import app.stickerdock.library.Library
import app.stickerdock.library.StickerFiles
import app.stickerdock.library.StickerFilter
import app.stickerdock.library.StickerSound
import app.stickerdock.ui.HomeText
import app.stickerdock.ui.AppModel
import app.stickerdock.ui.DiscoverPackPage
import app.stickerdock.ui.DiscoverStickerPage
import app.stickerdock.ui.ListenText
import app.stickerdock.ui.MyReports
import app.stickerdock.ui.ReportDialog
import app.stickerdock.ui.ReportText
import app.stickerdock.ui.SoundText
import app.stickerdock.ui.HidePackText
import app.stickerdock.ui.StickerDockRoot
import app.stickerdock.ui.StickerDockTheme
import app.stickerdock.ui.StickerGestures
import app.stickerdock.ui.TileBadges
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import app.stickerdock.ui.TopText
import app.stickerdock.ui.WallText
import app.stickerdock.ui.DiscoverScreen
import app.stickerdock.ui.Onboarding
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.Modifier
import androidx.compose.runtime.rememberCoroutineScope
import java.io.File
import org.jetbrains.skia.Image
import org.jetbrains.skia.Surface
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Rect
import org.jetbrains.skia.EncodedImageFormat
import java.net.InetSocketAddress
import java.util.Properties
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import kotlin.math.abs
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** A topic's circle: on Discover itself, and on none of the pages opened from it. */
private const val TOPIC = "Reactions"

/**
 * Discover end to end on the desktop Compose runtime, against a local fake backend. By default the fake is the first
 * backend: the feed, packs and the first search function, and "not found" for every newer function, so those flows
 * prove the fallbacks. With `modern = true` it also has the five newer functions, as the live project does.
 *
 * Runs on the v2 test API, like UiSnapshotTest. The older runner carries the app's coroutines on after a network
 * answer on the network thread, where they write Compose state while the test thread lays out the frame: lists were
 * left half-updated and nothing further loaded. v2 queues them back to the UI thread, as the phone does.
 */
@OptIn(ExperimentalTestApi::class)
class DiscoverFlowTest {
    /** The fake backend. [down] makes every data request fail; images still load. */
    private class Feed(private val modern: Boolean) : AutoCloseable {
        @Volatile var down = false
        /** Whether enough happened to rank this week. */
        @Volatile var ranked = false
        /** "Sticker 2" is a moving one, so it plays on the wall. */
        @Volatile var moving = false
        /** More than nought: the feed holds this many stickers, "Wall 1" onwards, in pages. */
        @Volatile var wall = 0
        /** "Sticker 2" and the pack it is in have a sound. */
        @Volatile var sound = false
        /** "Sticker 2" has no words but a reaction, and "Sticker 3" has nothing of its own. */
        @Volatile var wordless = false
        /** What became of the one report this backend knows. */
        @Volatile var reportState = "open"
        /** Until when it promises an answer. */
        @Volatile var due = "2099-01-01T09:00:00+00:00"
        /** What it says instead of taking a report. */
        @Volatile var refusal: String? = null
        /** A report is only answered once this opens. */
        @Volatile var hold: CountDownLatch? = null
        /** Draws real-looking pictures, for the screenshots. */
        @Volatile var art = false
        /** Every request, as `path?query`. */
        val seen = CopyOnWriteArrayList<String>()
        /** What was posted to each function: its path and the JSON arguments. */
        val posted = CopyOnWriteArrayList<Pair<String, String>>()
        private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val url get() = "http://127.0.0.1:${server.address.port}"

        private val stickers = (1..3).joinToString(",", "[", "]") { i ->
            """{"id":"${STICKER.replace('0', '0' + i)}","file_path":"$i.webp","caption":"Sticker $i","category":"office",
                "sha256":"${app.stickerdock.core.Sha256.hex(TestWebp.vp8(salt = i))}",
                "tags":["office","monday"],"credit":{"site":"Imgflip","url":"https://imgflip.com/i/$i"}}"""
        }
        private val wordlessStickers get() = stickers.replace("\"caption\":\"Sticker 2\"", "\"caption\":null,\"reaction\":\"facepalm\"").let { rows ->
            val last = rows.lastIndexOf("{\"id\"")
            rows.take(last) + rows.drop(last).replace("\"caption\":\"Sticker 3\",\"category\":\"office\"", "\"caption\":\"\"")
                .replace("[\"office\",\"monday\"]", "[]")
        }
        private val movingStickers get() = stickers.replace("\"caption\":\"Sticker 2\"", "\"kind\":\"animated\",\"caption\":\"Sticker 2\"")

        private val sounding = Json.parseToJsonElement(stickers).jsonArray[1].jsonObject.let { row ->
            JsonObject(row + mapOf("sound_path" to JsonPrimitive("2.opus"), "sound_sha256" to JsonPrimitive(Sha256.hex(OPUS)),
                "sound_ms" to JsonPrimitive(920), "sound_format" to JsonPrimitive("opus"))).toString()
        }

        private fun wallPage(query: String): String {
            fun number(name: String, or: Int) = Regex("(?:^|&)$name=(\\d+)").find(query)?.groupValues?.get(1)?.toInt() ?: or
            val from = number("offset", 0)
            return (from + 1..minOf(wall, from + number("limit", 60))).joinToString(",", "[", "]") { i ->
                """{"id":"${wallId(i)}","file_path":"${i % 10}-$i.webp","caption":"Wall $i","kind":"${if (i % 4 == 3) "animated" else "static"}","tags":["chai"],"credit":{"site":"Pinterest"}}"""
            }
        }

        private val general = listOf(
            """{"id":"$PACK","title":"Big feelings","category":"office","sticker_count":3,"film":"Hera Pheri"}""",
            """{"id":"$SECOND","title":"Office hours","category":"office","sticker_count":3}""")
        private val adult = """{"id":"$ADULT","title":"Savage replies","category":"dark","rating":"adult","sticker_count":3}"""

        private fun packs(query: String): String {
            val id = Regex("id=eq\\.([0-9a-f-]+)").find(query)?.groupValues?.get(1)
            val rows = when {
                id != null -> (general + adult).filter { "\"$id\"" in it }
                "kind=eq.animated" in query || "title=" in query -> emptyList()
                "rating=eq.general" in query -> general
                else -> general + adult
            }
            return rows.joinToString(",", "[", "]")
        }

        /** Two thumbnails for every pack asked for, in the order asked, with a gap in the positions. */
        private fun previews(body: String) = ID.findAll(body).map { it.value }.filter { it != ADULT || "\"include_adult\":true" in body }
            .joinToString(",", "[", "]") { """{"pack_id":"$it","file_path":"1.webp","position":1},{"pack_id":"$it","file_path":"2.webp","position":5}""" }

        /** The newer functions, when this backend has them. The new search understands one typo ("ofice"). */
        private fun newer(path: String, body: String): String? = if (!modern) null else when (path) {
            "/rest/v1/rpc/search_stickers_v2" -> if ("ofice" in body) stickers else "[]"
            "/rest/v1/rpc/search_packs" -> if ("ofice" in body) "[${general[1]}]" else if ("chai" in body) CHAI_PACKS else "[]"
            "/rest/v1/rpc/related_packs" -> "[${if (PACK in body) general[1] else general[0]}]"
            "/rest/v1/rpc/related_stickers" -> stickers
            "/rest/v1/rpc/pack_previews" -> previews(body)
            // Two stickers are no ranking for a week; the month has all three.
            "/rest/v1/rpc/top_stickers" -> if (!ranked) "[]" else if ("\"p_days\":7," in body) stickers.substringBefore(",{\"id\":\"${STICKER.replace('0', '3')}") + "]" else stickers
            "/rest/v1/rpc/top_packs" -> if (ranked) "[${general[1]},${general[0]},$THIRD]" else "[]"
            else -> null
        }

        init {
            server.createContext("/") { exchange ->
                val path = exchange.requestURI.path
                val query = exchange.requestURI.query.orEmpty()
                val body = exchange.requestBody.readBytes().decodeToString()
                seen += "$path?$query"
                if (exchange.requestMethod == "POST") posted += path to body
                val answer = newer(path, body)
                when {
                    "/sounds/" in path -> exchange.send(200, "audio/ogg", OPUS)
                    path.startsWith("/storage/") && art -> exchange.send(200, "image/png", WallArt.png(path.substringAfterLast('/').filter(Char::isDigit).toInt()))
                    path.startsWith("/storage/") ->
                        exchange.send(200, "image/webp", TestWebp.vp8(salt = path.substringAfterLast('/').first().digitToInt()))
                    down -> exchange.send(500, "application/json", """{"message":"down"}""".encodeToByteArray())
                    answer != null -> exchange.json(answer)
                    path == "/rest/v1/discover_packs" -> exchange.json(packs(query))
                    path == "/rest/v1/discover_stickers" -> exchange.json(when {
                        "sound_path=" in query -> if (sound) "[$sounding]" else "[]"
                        wall > 0 -> wallPage(query)
                        "kind=eq.animated" in query -> "[]"
                        wordless -> wordlessStickers
                        else -> if (moving) movingStickers else stickers
                    })
                    path == "/rest/v1/rpc/discover_pack_stickers" -> exchange.json(if (wordless) wordlessStickers else stickers)
                    path == "/rest/v1/rpc/submit_report" -> thread(isDaemon = true) {
                        hold?.await()
                        val message = refusal
                        // The phone may have hung up while it waited for the answer.
                        runCatching {
                            if (message == null) exchange.json("""[{"ticket":"SD-7K3QX","due_at":"$due"}]""")
                            else exchange.send(400, "application/json", """{"code":"P0001","details":null,"hint":null,"message":"$message"}""".encodeToByteArray())
                        }
                    }
                    path == "/rest/v1/rpc/report_status" -> exchange.json("""[{"ticket":"SD-7K3QX","state":"$reportState","due_at":"$due"}]""")
                    path == "/rest/v1/rpc/search_stickers" -> exchange.json(if ("office" in body) stickers else "[]")
                    else -> exchange.send(404, "application/json", """{"code":"PGRST202","message":"Could not find the function"}""".encodeToByteArray())
                }
            }
            server.start()
        }

        private fun HttpExchange.json(text: String) = send(200, "application/json", text.encodeToByteArray())

        private fun HttpExchange.send(code: Int, contentType: String, body: ByteArray) {
            responseHeaders.set("Content-Type", contentType)
            sendResponseHeaders(code, body.size.toLong())
            responseBody.use { it.write(body) }
        }

        override fun close() {
            hold?.countDown()
            server.stop(0)
        }
    }

    private class TestClipboard : ClipboardManager {
        private var text: AnnotatedString? = null

        override fun getText(): AnnotatedString? = text
        override fun setText(annotatedString: AnnotatedString) { text = annotatedString }
    }

    private class Host : HostActions {
        val clipboard = TestClipboard()
        val addedToWhatsApp = mutableListOf<String>()
        /** What reached the share sheet, one entry per sticker shared. */
        val shared = CopyOnWriteArrayList<ByteArray>()
        override fun shareStickerBytes(bytes: ByteArray) { shared += bytes }
        /** The stickers whose sound was heard. */
        val heard = CopyOnWriteArrayList<String>()
        var keep: (String) -> Unit = {}
        override val canMakeSounds = true
        override val canPlaySounds = true
        override val soundPlaying = MutableStateFlow<String?>(null)
        override val soundWork = MutableStateFlow<SoundWork>(SoundWork.None)
        override fun hearSound(sound: StickerSound) { heard += sound.stickerId; soundPlaying.value = sound.stickerId }
        override fun leaveSound() { soundPlaying.value = null; soundWork.value = SoundWork.None }
        override fun recordSound(stickerId: String) { soundWork.value = SoundWork.Recording(stickerId, 1_000) }
        override fun finishRecording() { soundWork.value.stickerId?.let(keep); soundWork.value = SoundWork.None }
        override val whatsApp = MutableStateFlow(WhatsAppState(listOf(
            WhatsAppTarget("0:com.whatsapp", "WhatsApp", "com.whatsapp", 0, TargetKind.WHATSAPP, ready = true))))
        override val importProgress = MutableStateFlow<ImportProgress?>(null)
        override val prefs = object : Prefs {
            val map = mutableMapOf<String, Any?>()
            override fun getBoolean(key: String, default: Boolean) = map[key] as? Boolean ?: default
            override fun putBoolean(key: String, value: Boolean) { map[key] = value }
            override fun getString(key: String) = map[key] as? String
            override fun putString(key: String, value: String?) { map[key] = value }
        }
        override val appVersion = "test"
        override val appId = "app.stickerdock.dev"
        override fun refreshWhatsApp() {}
        override fun addToWhatsApp(packId: String, targetId: String) {}
        override fun addToAllWhatsApps(packId: String) { addedToWhatsApp += packId }
        override fun importPhoneFolder() {}
        override fun importArchives() {}
        override fun importImages() {}
        override fun createFromPhoto() {}
        override fun createFromVideo() {}
        override fun cancelImport() {}
        override fun sharePack(packId: String) {}
        override fun exportBackup() {}
        override fun openKeyboardSettings() {}
        override fun pickKeyboard() {}
        override fun openKeyboardTest() {}
        override fun showMessage(text: String) {}
        override fun diagnostics() = ""
    }

    private class MemoryFiles : StickerFiles {
        val data = mutableMapOf<String, ByteArray>()
        override fun write(id: String, bytes: ByteArray) { data[id] = bytes }
        override fun read(id: String) = data[id]
        override fun delete(id: String) { data.remove(id) }
        override fun path(id: String) = "/mem/$id.webp"
    }

    private var current: Feed? = null

    /**
     * Starts the app on Home against a fresh fake backend and library. The window is a phone's width and taller than
     * one, so what a page puts below the fold (related packs, suggestions) is composed without scripted scrolling.
     */
    private fun flow(modern: Boolean = false, height: Int = 2000, width: Int = 640, dark: Boolean = false,
                     /** What the backend holds and the phone remembers before the app opens, which is on Discover. */
                     before: (feed: Feed, host: Host) -> Unit = { _, _ -> }, script: ComposeUiTest.(feed: Feed, host: Host, library: Library) -> Unit) {
        DeepLinkInbox.pending.value?.let { DeepLinkInbox.consume(it) }
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties().apply { put("foreign_keys", "true") })
        StickerDatabase.Schema.create(driver)
        var clock = 1_000L
        var seq = 0
        val library = Library(StickerDatabase(driver), MemoryFiles(), now = { clock++ }, newId = { "id-${++seq}" })
        val host = Host().apply { prefs.putBoolean(AppModel.KEY_WELCOME, true) }
        Feed(modern).use { feed ->
            current = feed
            before(feed, host)
            val discover = DiscoverClient.create(feed.url, "dev")
            runDesktopComposeUiTest(width, height, testTimeout = 3.minutes) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f), LocalClipboardManager provides host.clipboard) {
                        StickerDockRoot(host, library, discover, dark = dark)
                    }
                }
                script(feed, host, library)
            }
        }
    }

    private fun ComposeUiTest.shows(text: String, substring: Boolean = true) =
        onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty()

    /** Every text and description on screen, for a failure message. */
    private fun ComposeUiTest.screen(): String {
        val found = mutableListOf<String>()
        fun walk(node: SemanticsNode) {
            node.config.getOrNull(SemanticsProperties.Text)?.forEach { found += it.text }
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.forEach { found += "[$it]" }
            node.children.forEach(::walk)
        }
        onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().forEach(::walk)
        return found.joinToString(" | ").take(2500)
    }

    /** Waits for [condition]; when it never holds, the failure says what was on screen and what the backend was asked. */
    private fun ComposeUiTest.await(what: String, condition: () -> Boolean) = try {
        waitUntil(timeoutMillis = 30_000, condition = condition)
    } catch (e: ComposeTimeoutException) {
        throw AssertionError("$what never happened. ON SCREEN: ${screen()} REQUESTS: ${current?.seen?.joinToString(" , ")}", e)
    }

    private fun ComposeUiTest.waitFor(text: String, substring: Boolean = true) = await("“$text” on screen") { shows(text, substring) }

    private fun ComposeUiTest.tap(text: String, substring: Boolean = true) =
        onAllNodes(hasText(text, substring = substring) and hasClickAction()).onFirst().performClick()

    /** A clickable item of the open dropdown menu (a popup), so a chip with the same word behind it is never hit. */
    private fun ComposeUiTest.inMenu(text: String) =
        onAllNodes(hasText(text, substring = false) and hasClickAction() and hasAnyAncestor(isPopup()))

    private fun ComposeUiTest.tapDescribed(description: String) =
        onAllNodes(hasContentDescription(description) and hasClickAction()).onFirst().performClick()

    /** The app opens on Discover, and a tap on the open tab fetches again, so it is tapped only from another tab. */
    private fun ComposeUiTest.toDiscover() {
        if (onAllNodes(hasText("Discover", substring = false) and isSelected()).fetchSemanticsNodes().isEmpty()) tap("Discover", substring = false)
    }

    private fun ComposeUiTest.openDiscover() {
        toDiscover()
        waitFor("Big feelings")
    }

    /** Opens a pack's page and waits for its action bar, which only the page has. */
    private fun ComposeUiTest.openPack(title: String) {
        tap(title)
        waitFor("Save only", substring = false)
        waitFor("Tap a sticker to open it")
    }

    /** The opened sticker itself, large on its page. Only there does a hold like; a tile with the same words shares. */
    private fun big(description: String) = hasContentDescription(description) and
        SemanticsMatcher("a hold likes it") { it.config.getOrNull(SemanticsActions.OnLongClick)?.label == StickerGestures.LIKE }

    private fun ComposeUiTest.searchField() = onAllNodes(hasContentDescription("Search, or paste a pack code")).onFirst()

    /**
     * A sticker tile by its spoken name. Tiles are pressed through their accessibility actions: the fake backend's
     * pictures are not real stickers, and a tile that can't show its picture puts a "tap to try again" mark over itself.
     */
    private fun ComposeUiTest.tile(description: String): SemanticsNodeInteraction {
        await("the tile “$description”") { onAllNodes(hasContentDescription(description) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        return onAllNodes(hasContentDescription(description) and hasClickAction()).onFirst()
    }

    private fun ComposeUiTest.tapTile(description: String) = tile(description).performSemanticsAction(SemanticsActions.OnClick)

    private fun ComposeUiTest.holdTile(description: String) = tile(description).performSemanticsAction(SemanticsActions.OnLongClick)

    /** How far down the screen the first thing called [name] is. */
    private fun ComposeUiTest.top(name: String) =
        onAllNodes(hasText(name) or hasContentDescription(name)).onFirst().fetchSemanticsNode().positionInRoot.y

    @Test fun aPackOpensItsPageAStickerOpensItsPageAndATagRunsASearch() = flow { feed, host, _ ->
        openDiscover()
        // Nothing chosen means everything, so there is no "All"; and nothing is counted to rank a Trending by.
        assertTrue(shows(TOPIC, substring = false))
        assertFalse(shows("All", substring = false) || shows("Trending", substring = false))
        // Browse is the wall of stickers with a slim strip of packs in it, the fresh one first. The wall is pictures only:
        // who made a sticker stands in its quick look and on its page.
        tile("Sticker 1")
        waitFor("Fresh pack", substring = false)
        assertTrue(shows("Office hours"))
        assertFalse(shows("From Imgflip"))
        assertTrue(top("Sticker 1") < top("Big feelings"), "stickers come before packs")
        // Stickers or packs, still or moving: one row of filters, and only once something is chosen.
        assertFalse(shows("Stickers", substring = false) || shows("Moving", substring = false), "no filters over everything")
        tap(TOPIC, substring = false)
        listOf("Stickers", "Still", "Moving", "With sound").forEach { waitFor(it, substring = false) }
        tap(TOPIC, substring = false)
        await("everything again") { !shows("Moving", substring = false) }
        // The pack's page: title, count and motion, the one action, and more like it. The source is no longer shown.
        openPack("Big feelings")
        assertTrue(shows("3 stickers · Still · Office"))
        assertFalse(shows("Source: Imgflip"), "the pack page no longer shows the source")
        assertTrue(shows("Add to WhatsApp") && shows("Save only"))
        waitFor("More like this")
        assertTrue(shows("Office hours"), "related packs fall back to the same category")
        assertFalse(shows("Savage replies"), "an 18+ pack is never a suggestion while 18+ is off")
        // Back returns to the list as it was: the packs were kept, not fetched again.
        tapDescribed("Back")
        waitFor(TOPIC, substring = false)
        waitFor("Big feelings")
        assertEquals(1, feed.seen.count { it.startsWith("/rest/v1/discover_packs?") && "offset" !in it && "category" !in it && "limit=20" in it },
            "the pack list is fetched once, not again on the way back")

        openPack("Big feelings")
        tapDescribed("Sticker 1")
        waitFor("More like this")
        assertTrue(onAllNodes(big("Sticker 1")).fetchSemanticsNodes().isNotEmpty())
        assertTrue(shows("Send", substring = false) && shows("Save", substring = false) && shows("Add to WhatsApp", substring = false))
        assertFalse(shows("Sticker", substring = false), "the page needs no name")
        assertFalse(shows("Sticker 1"), "the sticker says its words itself; they are not written again under it")
        assertFalse(shows("Still · Office"))
        assertFalse(shows("Source: Imgflip"), "the source is off the sticker page")
        assertFalse(shows("office,", substring = false) || shows("monday", substring = false))
        tap("Tags", substring = false)
        assertTrue(shows("office,", substring = false) && shows("monday", substring = false), "one plain line, with commas")
        assertTrue(shows("More like this"))
        // More like this falls back to the sticker's category: the other two stickers, never the sticker itself.
        await("the related stickers") { onAllNodes(hasContentDescription("Sticker 2")).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodes(hasContentDescription("Sticker 3")).fetchSemanticsNodes().isNotEmpty())
        // Report is one tap away, and the only thing in the menu.
        tapDescribed("More")
        await("Report in the menu") { inMenu("Report this sticker").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(inMenu("Add to WhatsApp").fetchSemanticsNodes().isEmpty())
        inMenu("Report this sticker").onFirst().performClick()
        tap("Cancel", substring = false)
        await("the report to close") { !shows("Report this sticker") }
        // A tag is a search: Discover opens on it, with a count on each tab, and the search is remembered on the device.
        tap("office,", substring = false)
        waitFor("Stickers · 3", substring = false)
        waitFor("Packs · 0", substring = false)
        assertEquals("""["office"]""", host.prefs.getString(SearchHistory.KEY))
        assertEquals(1, feed.seen.count { it.startsWith("/rest/v1/rpc/search_stickers_v2") }, "the new search is tried first, once")
    }

    /**
     * Owner decision 9 Dec 2026: a tap opens a sticker's page and a long press shares it. Since 24 Dec a long press on
     * Discover's wall holds the sticker up instead, with Send one tap away; the pages behind it share at once as before.
     * Since 1 Jan the one that is already open is liked by a tap or a hold: Send is right below it.
     */
    @Test fun aTapOpensADiscoverStickerAndAHoldSharesItOnTheDiscoverPages() = flow { _, host, library ->
        openDiscover()
        // A pack's page.
        openPack("Big feelings")
        holdTile("Sticker 2")
        await("the held sticker to reach the share sheet") { host.shared.size == 1 }
        assertTrue(onAllNodes(big("Sticker 2")).fetchSemanticsNodes().isEmpty(), "a hold shares without opening the sticker's page")
        // The hint has done its job once a sticker was shared by holding it, here and on every later screen.
        await("the hint to go after the first hold") { !shows(StickerGestures.HINT) }
        assertTrue(host.prefs.getBoolean(AppModel.KEY_HELD_TO_SHARE))
        tapTile("Sticker 1")
        waitFor("More like this")
        assertEquals(1, host.shared.size, "a tap opens the page and shares nothing")

        // The sticker's page: a related sticker is shared by a hold, the big one is liked, with a real finger.
        holdTile("Sticker 3")
        await("the related sticker to reach the share sheet") { host.shared.size == 2 }
        val unlike = hasContentDescription("Unlike sticker") and hasClickAction()
        onAllNodes(big("Sticker 1")).onFirst().performTouchInput { longClick() }
        await("the heart to fill") { onAllNodes(unlike).fetchSemanticsNodes().isNotEmpty() }
        // Once more, by a tap: a like is only taken away with the heart.
        onAllNodes(big("Sticker 1")).onFirst().performTouchInput { click() }
        waitForIdle()
        assertEquals(1, onAllNodes(unlike).fetchSemanticsNodes().size, "still liked, and with one heart button, not two")
        assertEquals(2, host.shared.size, "liking shares nothing")
        assertEquals(0L, library.counts().values.sum(), "and saves nothing")
        onAllNodes(unlike).onFirst().performClick()
        await("the heart to empty") { onAllNodes(unlike).fetchSemanticsNodes().isEmpty() }

        // The wall of stickers in the feed.
        tapDescribed("Back")
        waitFor("Save only", substring = false)
        tapDescribed("Back")
        await("Discover again") { shows(TOPIC, substring = false) && !shows("Save only", substring = false) }
        await("the feed's stickers") { onAllNodes(hasContentDescription("Sticker 1")).fetchSemanticsNodes().isNotEmpty() }
        tapTile("Sticker 1")
        waitFor("More like this")
        assertEquals(2, host.shared.size)
    }

    /** Phone check, 8 Dec: a screen reader said only "Sticker" for one without words, though more is known about it. */
    @Test fun aStickerWithoutWordsIsReadOutByWhatIsKnownAboutIt() = flow(before = { feed, _ -> feed.wordless = true }) { feed, _, _ ->
        openDiscover()
        tile("Sticker 1")
        tile("Sticker: facepalm, office, monday")
        openPack("Big feelings")
        tile("Sticker: facepalm, office, monday")
        tile("Sticker from Big feelings")
        tapTile("Sticker: facepalm, office, monday")
        await("its page") { onAllNodes(big("Sticker: facepalm, office, monday")).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Owner, 24 Dec: Discover like Instagram, where holding a tile holds the picture up. */
    @Test fun aHoldOnTheWallShowsTheStickerLargeWithSendSaveAndLike() = flow { _, host, library ->
        openDiscover()
        waitFor(WallText.HINT, substring = false)
        assertEquals(WallText.PEEK, tile("Sticker 1").fetchSemanticsNode().config[SemanticsActions.OnLongClick].label)
        fun ComposeUiTest.peek() {
            holdTile("Sticker 1")
            waitFor("Send", substring = false)   // the quick look's own actions; the wall no longer shows the source
        }
        fun ComposeUiTest.closed() = await("the quick look to close") { !shows("Send", substring = false) }
        peek()
        assertTrue(host.shared.isEmpty() && onAllNodes(big("Sticker 1")).fetchSemanticsNodes().isEmpty(), "a hold neither sends nor opens the page")
        assertFalse(shows("From Imgflip"), "the quick look no longer shows the source")
        assertTrue(host.prefs.getBoolean("discover_peeked"))
        assertTrue(top("Send") < top(WallText.MORE), "what it is for comes first")
        val heart = hasContentDescription("Like sticker") and hasClickAction() and isEnabled()
        await("the like row to be ready") { onAllNodes(heart).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(heart).onFirst().performClick()
        await("the filled heart") { onAllNodes(hasContentDescription("Unlike sticker")).fetchSemanticsNodes().isNotEmpty() }
        tap("Send", substring = false)
        await("the sticker to reach the share sheet") { host.shared.size == 1 }
        closed()
        peek()
        tap("Save", substring = false)
        closed()
        await("the sticker in the library") { library.counts().values.sum() == 1L }
        peek()
        tapDescribed("More")
        tap("Report this sticker", substring = false)
        waitFor("Report this sticker", substring = false)
        tap("Cancel", substring = false)
        await("the report to close") { !shows("Report this sticker") }
        // The picture itself leads to the page.
        peek()
        onAllNodes(hasContentDescription("Sticker 1") and hasClickAction() and hasAnyAncestor(isDialog())).onFirst().performClick()
        waitFor("More like this")
    }

    /** Task 48, owner 28 Dec: a report has a number, and My reports says what became of it. */
    @Test fun aReportGetsANumberAndMyReportsTellsWhatBecameOfIt() = flow { feed, host, _ ->
        fun ComposeUiTest.openReports() {
            await("My reports in Settings") { onAllNodes(hasText("My reports") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
            onAllNodes(hasText("My reports") and hasClickAction()).onFirst().performScrollTo().performClick()
        }
        openDiscover()
        tapTile("Sticker 1")
        waitFor("More like this", substring = false)
        tapDescribed("More")
        tap("Report this sticker", substring = false)
        waitFor("Hateful or abusive", substring = false)
        feed.down = true
        tap("Hateful or abusive", substring = false)
        waitFor(ReportText.FAILED, substring = false)
        assertNull(host.prefs.getString(MyReports.KEY))
        feed.down = false
        tap("Hateful or abusive", substring = false)   // the reasons are still there, to try again
        waitFor("SD-7K3QX", substring = false)
        assertTrue(shows(ReportText.SENT, substring = false) && shows("You'll get an answer by 1 Jan 2099"))
        assertFalse(shows(ReportText.MAIL), "no mail is promised while none is sent")
        val sent = feed.posted.last { it.first.endsWith("/submit_report") }.second
        assertTrue("\"target_type\":\"sticker\"" in sent && "\"reason\":\"hate\"" in sent && "contact_email" !in sent, sent)
        tap(ReportText.COPY, substring = false)
        waitFor("Copied", substring = false)
        assertEquals("SD-7K3QX", host.clipboard.getText()?.text)
        tap("Done", substring = false)
        await("the number to close") { !shows("SD-7K3QX") }

        tapDescribed("Back")
        waitFor(TOPIC, substring = false)
        tap("Profile", substring = false)
        await("the way to Settings") { onAllNodes(hasContentDescription("Settings") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        tapDescribed("Settings")
        openReports()
        waitFor("SD-7K3QX", substring = false)
        waitFor("Waiting for an answer, by 1 Jan 2099")
        assertTrue(shows("Hateful or abusive"))
        tapDescribed("Back")
        feed.reportState = "removed"
        openReports()
        waitFor("We took it down. Thank you for telling us.", substring = false)
    }

    private fun ComposeUiTest.reportSticker1() {
        openDiscover()
        tapTile("Sticker 1")
        waitFor("More like this", substring = false)
        tapDescribed("More")
        tap("Report this sticker", substring = false)
        waitFor("Hateful or abusive", substring = false)
        tap("Hateful or abusive", substring = false)
    }

    /** Someone who closes the dialog while the report is on its way still gets to see its number. */
    @Test fun aReportWhoseDialogIsClosedEarlySaysItsNumberAfterwards() = flow { feed, host, _ ->
        val gate = CountDownLatch(1)
        feed.hold = gate
        reportSticker1()
        waitFor("Sending…", substring = false)
        tap("Close", substring = false)
        await("the dialog to close") { !shows("Sending…") }
        assertFalse(shows("SD-7K3QX"))
        gate.countDown()
        waitFor("Report sent. Its number is SD-7K3QX.", substring = false)
        assertTrue("SD-7K3QX" in host.prefs.getString(MyReports.KEY).orEmpty())
    }

    /** Turning the phone can build the screens anew. The report goes on, its number is said, and the list keeps what it had. */
    @Test fun aReportOutlivesTheScreenItWasSentFrom() {
        for (arrives in listOf(true, false)) flow { feed, host, library ->
            host.prefs.putString(MyReports.KEY, """[{"ticket":"SD-OLDER","type":"pack","reason":"hate","sentAt":1000,"state":"kept"}]""")
            var turned by mutableStateOf(0)
            val discover = DiscoverClient.create(feed.url, "dev")
            setContent {
                val process = rememberCoroutineScope()   // on a phone it lives as long as the app
                val reports = remember { MyReports(host.prefs, discover, library::nowMillis, process) }
                CompositionLocalProvider(LocalDensity provides Density(2f)) {
                    key(turned) { StickerDockRoot(host, library, discover, dark = false, reports = reports) }
                }
            }
            val gate = CountDownLatch(1)
            feed.hold = gate
            reportSticker1()
            waitFor("Sending…", substring = false)
            turned++
            await("the new screen") { !shows("Sending…") }
            if (!arrives) feed.refusal = "something broke"
            gate.countDown()
            waitFor(if (arrives) "Report sent. Its number is SD-7K3QX." else ReportText.FAILED, substring = false)
            val kept = host.prefs.getString(MyReports.KEY).orEmpty()
            assertEquals(arrives, "SD-7K3QX" in kept)
            assertTrue("SD-OLDER" in kept)
        }
    }

    /** What the server turns down is no fault of the connection, and the words say so. */
    @Test fun aRefusedReportSaysWhy() = flow { feed, _, _ ->
        feed.refusal = "nothing to report"
        reportSticker1()
        waitFor("This isn't in Discover any more, so there is nothing left to report.", substring = false)
        feed.refusal = "too many reports, try again later"
        tap("Hateful or abusive", substring = false)
        waitFor("There are too many reports right now. Try again later.", substring = false)
        feed.refusal = "permission denied"
        tap("Hateful or abusive", substring = false)
        waitFor(ReportText.FAILED, substring = false)
    }

    /** A repeated report keeps the time it was first given, which can be over. */
    @Test fun noAnswerIsPromisedForATimeThatIsOver() = flow { feed, _, _ ->
        feed.due = "1970-01-01T00:00:00+00:00"
        reportSticker1()
        waitFor("SD-7K3QX", substring = false)
        assertTrue(shows("We're still looking at it. Find it in Settings, under My reports.", substring = false), screen())
        assertFalse(shows("You'll get an answer by"))
    }

    /** The mail part is built and waits for the switch. A small phone, where the keyboard and the text need the room most. */
    @Test fun anAnswerByMailIsAskedForOnlyWhenWanted() = flow(width = 640, height = 1136) { feed, host, library ->
        val client = DiscoverClient.create(feed.url, "dev")
        lateinit var app: AppModel
        setContent {
            val scope = rememberCoroutineScope()
            app = remember { AppModel(host, library, client, reports = MyReports(host.prefs, client, library::nowMillis, scope)) }
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                StickerDockTheme(false) { ReportDialog(app, "pack", PACK, onDismiss = {}, byMail = true) }
            }
        }
        waitFor("Something else", substring = false)
        tap("Something else", substring = false)
        waitFor("SD-7K3QX", substring = false)
        assertFalse(shows("Your email"), "no address is asked for unless it is wanted")
        tap(ReportText.MAIL, substring = false)
        waitFor(ReportText.MAIL_USE, substring = false)
        val field = onAllNodes(hasSetTextAction()).onFirst()
        field.performTextInput("me@example")
        val send = hasText("Send email") and hasClickAction()
        onAllNodes(send).onFirst().assertIsNotEnabled()
        field.performTextInput(".org")
        onAllNodes(send).onFirst().performScrollTo().performClick()
        waitFor("We'll write to me@example.org.", substring = false)
        val posts = feed.posted.filter { it.first.endsWith("/submit_report") }.map { it.second }
        assertEquals(listOf(false, true), posts.map { "\"contact_email\":\"me@example.org\"" in it })
        assertEquals(1, app.reports.list.size)
        assertFalse("example.org" in host.prefs.getString(MyReports.KEY).orEmpty(), "the address is not kept on the phone")
    }

    /** Task 38, owner 28 Dec: voice stickers are easy to find, and a voice of one's own is four taps away. */
    @Test fun stickersWithSoundHaveTheirOwnRowAndAreHeardOnATap() = flow(before = { feed, _ -> feed.sound = true }) { feed, host, _ ->
        openDiscover()
        waitFor(WallText.SOUNDS, substring = false)
        assertTrue(top("Sticker 1") < top(WallText.SOUNDS), "stickers come before the first strip")
        assertTrue(host.heard.isEmpty(), "nothing plays by itself")
        // The row's tile says it has a sound; it opens the page like any other.
        val tile = hasContentDescription("Sticker 2") and hasContentDescription(TileBadges.SOUND) and hasClickAction()
        await("the tile with a sound") { onAllNodes(tile).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(tile).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitFor(ListenText.listen(920), substring = false)
        assertTrue(shows(ListenText.NOT_WITH_SEND, substring = false))
        assertTrue(host.heard.isEmpty(), "opening the page plays nothing")
        tap(ListenText.listen(920), substring = false)
        waitFor(ListenText.STOP, substring = false)
        assertEquals(1, host.heard.size)
        tap(ListenText.STOP, substring = false)
        waitFor(ListenText.listen(920), substring = false)
        tap(ListenText.listen(920), substring = false)
        waitFor(ListenText.STOP, substring = false)
        assertEquals(1, feed.seen.count { "/sounds/" in it }, "a sound heard twice is downloaded once")
        tapDescribed("Back")
        waitFor(TOPIC, substring = false)
        assertNull(host.soundPlaying.value, "leaving the page stops the sound")
    }

    @Test fun aVoiceIsFourTapsAwayFromAnyStickerOnDiscover() = flow { _, host, library ->
        host.keep = { id -> assertNull(library.setSound(id, OPUS)) }
        openDiscover()
        assertFalse(shows(WallText.SOUNDS, substring = false), "no row without stickers with a sound")
        tapTile("Sticker 1")                                    // 1
        waitFor("More like this")
        assertFalse(shows(ListenText.LISTEN))
        tap(SoundText.ADD, substring = false)                   // 2
        waitFor(SoundText.EMPTY, substring = false)
        tap(SoundText.RECORD, substring = false)                // 3
        waitFor("Recording 1.0 s", substring = false)
        tap("Done", substring = false)                          // 4
        waitFor("Sound · 0.9 s", substring = false)
        val sticker = library.stickers(StickerFilter()).single()
        assertEquals(Sha256.hex(OPUS), library.sound(sticker.id)!!.sha256)
        assertTrue(shows("Add to WhatsApp"))
    }

    @Test fun theMovingStickerIsBigAndTheSwipeFollowsTheWall() = flow(before = { feed, _ -> feed.moving = true }) { _, _, _ ->
        fun big(caption: String) = onAllNodes(this@DiscoverFlowTest.big(caption))
        openDiscover()
        // "Sticker 2" moves, so it has the big place, and is read first. The width does not always divide evenly: a pixel may differ.
        val widths = (1..3).map { tile("Sticker $it").fetchSemanticsNode().size.width }
        assertTrue(widths[1] > 1.9f * widths[0] && abs(widths[0] - widths[2]) <= 1, "one big and two equal ones: $widths")
        tapTile("Sticker 2")
        waitFor("More like this")
        for ((from, to) in listOf("Sticker 2" to "Sticker 1", "Sticker 1" to "Sticker 3")) {
            await("$from in the middle") { big(from).fetchSemanticsNodes().isNotEmpty() }
            big(from).onFirst().performTouchInput { swipeLeft() }
            await("$to after $from") { big(to).fetchSemanticsNodes().isNotEmpty() && big(from).fetchSemanticsNodes().isEmpty() }
        }
    }

    @Test fun theWallGoesOnAndTheDiscoverTabLeadsBackToItsTop() = flow(height = 1300, before = { feed, _ -> feed.wall = 130 }) { feed, _, _ ->
        val list = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        fun position() = onAllNodes(list).onFirst().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        toDiscover()
        tile("Wall 1")
        // The wall keeps the page's margin; under the first big sticker and its small ones a plain row starts at the same edge.
        val first = tile("Wall 3").fetchSemanticsNode()
        assertTrue(first.positionInRoot.x > 0f)
        assertEquals(first.positionInRoot.x, tile("Wall 4").fetchSemanticsNode().positionInRoot.x)
        assertTrue(first.size.width > 1.9f * tile("Wall 4").fetchSemanticsNode().size.width, "the moving one of the first three is big")
        fun toTheEnd() = (60 downTo 0).first { row -> runCatching { onAllNodes(list).onFirst().performScrollToIndex(row) }.isSuccess }
        listOf(60, 120).forEach { from ->
            // Down to the end of what is there, like a finger: the next page is only fetched near it.
            await("the page from sticker $from") { toTheEnd(); feed.seen.any { it.startsWith("/rest/v1/discover_stickers?") && "offset=$from" in it } }
            waitForIdle()
        }
        await("the last sticker") { toTheEnd(); onAllNodes(hasContentDescription("Wall 130")).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(position() > 0f)
        fun firstPages() = feed.seen.count { "discover_stickers?" in it && "limit=60" in it && ("offset=" !in it || "offset=0" in it) && "sound_path=" !in it }
        val before = firstPages()
        tap("Discover", substring = false)
        await("the top of the wall") { position() == 0f }
        tile("Wall 1")
        await("what is new since then") { firstPages() > before }
    }

    @Test fun yourOwnStickersAreTheFirstCircleOfDiscover() = flow { _, _, library ->
        waitFor("Big feelings")
        assertFalse(shows(WallText.YOURS, substring = false), "with nothing to send there is no empty circle")
        library.addSticker(TestWebp.vp8(salt = 1), Origin.IMPORT, label = "Boss aa gaya")
        waitFor(WallText.YOURS, substring = false)
        waitForIdle()
        assertTrue(onAllNodes(hasText(WallText.YOURS)).onFirst().fetchSemanticsNode().positionInRoot.x >= 0, "it comes late, and is in view")
        tap(WallText.YOURS, substring = false)
        tile("Boss aa gaya")
        assertFalse(shows("Big feelings"), "only your own")
        // Discover's tab leads back to everything, as it does from further down the wall.
        tap("Discover", substring = false)
        waitFor("Big feelings")
        // A search is about Discover alone.
        searchField().performTextInput("office")
        await("the circles to go") { !shows(WallText.YOURS, substring = false) }
    }

    @Test fun theTabsStayUnderAnOpenedSticker() = flow { _, _, _ ->
        openDiscover()
        tapTile("Sticker 1")
        waitFor("More like this")
        tap("Mine", substring = false)
        await("Mine, without Back") { !shows("More like this") && shows("Packs · 0") }
        tap("Discover", substring = false)
        tapTile("Sticker 1")
        waitFor("More like this")
        tap("Discover", substring = false)
        await("Discover again") { !shows("More like this") && shows("Big feelings") }
    }

    @Test fun profileSaysHowManyStickersAreSavedAndHowManyWereMadeHere() = flow { _, _, library ->
        library.addSticker(TestWebp.vp8(salt = 1), Origin.IMPORT, label = "Boss aa gaya")
        library.addSticker(TestWebp.vp8(salt = 2), Origin.CREATE, label = "Apna wala")
        // 18+ is off, so Mine leaves this one out and the number has to as well.
        library.addSticker(TestWebp.vp8(salt = 3), Origin.IMPORT, label = "Bada wala", rating = Rating.ADULT)
        tap("Profile", substring = false)
        fun described(text: String) = onAllNodes(hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()
        await("both counts") { described("2 stickers saved") && described("1 Made by you") }
        tapDescribed("1 Made by you")
        await("only the made one in Mine") { described("Apna wala") && !described("Boss aa gaya") }
        // Its chip stands past the edge of a narrow phone, and the row moves to show which filter is on.
        await("the filter that is on") { onAllNodes(hasText("Made by you") and isSelected()).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Opt-in, like UiSnapshotTest: draws the wall in light and dark, on a phone and sideways, to look at. */
    @Test fun wallPictures() {
        if (System.getenv("STICKERDOCK_SNAPSHOTS") != "1") return
        val out = File("build/ui-snapshots").apply { mkdirs() }
        fun ComposeUiTest.shot(name: String) {
            repeat(8) { Thread.sleep(250); waitForIdle() }
            val roots = onAllNodes(isRoot())
            repeat(roots.fetchSemanticsNodes().size) { i ->
                File(out, "$name${if (i == 0) "" else "-popup"}.png").writeBytes(
                    Image.makeFromBitmap(roots[i].captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
        }
        for ((name, dark, size) in listOf(Triple("light", false, 720 to 1500), Triple("dark", true, 720 to 1500), Triple("sideways", true, 1560 to 720))) {
            flow(modern = true, width = size.first, height = size.second, dark = dark, before = { feed, host ->
                feed.wall = 130; feed.art = true; feed.ranked = true
                host.prefs.putString(Onboarding.KEY_MOODS, "chai")
            }) { _, _, library ->
                // With a folder of stickers: the person's own row on top, then Mine, Profile and the + menu.
                System.getenv("STICKERDOCK_HOME_STICKERS")?.let { folder ->
                    val kept = mutableMapOf<String, ByteArray>()   // this library keeps nothing on disk, so its pictures come from here
                    SingletonImageLoader.setUnsafe { context ->
                        ImageLoader.Builder(context).components {
                            add(Mapper<String, ByteArray> { data, _ -> kept[data.substringAfterLast('/').removeSuffix(".webp")].takeIf { "/mem/" in data } })
                        }.build()
                    }
                    File(folder).listFiles { f -> f.extension == "webp" }!!.sorted().forEachIndexed { i, f ->
                        val bytes = f.readBytes()
                        val added = library.addSticker(bytes, if (i % 3 == 0) Origin.CREATE else Origin.IMPORT, label = f.nameWithoutExtension)
                        (added as? AddResult.Added)?.let { kept[it.id] = bytes }
                    }
                    waitFor(WallText.YOURS, substring = false)
                    shot("own-$name-discover")
                    tap(WallText.YOURS, substring = false); shot("own-$name-yours"); tap(WallText.YOURS, substring = false)
                    listOf("Mine", "Profile").forEach { tap(it, substring = false); shot("own-$name-${it.lowercase()}") }
                    tapDescribed("Make a sticker"); shot("own-$name-create")
                    onAllNodes(hasContentDescription("Close sheet")).onFirst().performSemanticsAction(SemanticsActions.OnClick)
                }
                toDiscover()
                tile("Wall 3")
                shot("wall-$name-1")
                val list = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).onFirst()
                list.performScrollToIndex(8); shot("wall-$name-2")
                list.performScrollToIndex(14); shot("wall-$name-3")
                if (name != "dark") list.performScrollToIndex(0)
                val held = if (name != "dark") "Wall 3" else "Wall 39"
                holdTile(held); shot("wall-$name-peek")
                onAllNodes(hasText(WallText.MORE) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
                await("its page") { onAllNodes(big(held)).fetchSemanticsNodes().isNotEmpty() }
                shot("sticker-$name")
                if (shows("Tags", substring = false)) tap("Tags", substring = false)
                // Caught while the heart is at its largest.
                mainClock.autoAdvance = false
                onAllNodes(big(held)).onFirst().performSemanticsAction(SemanticsActions.OnLongClick)
                mainClock.advanceTimeBy(300)
                File(out, "sticker-$name-liked.png").writeBytes(
                    Image.makeFromBitmap(onAllNodes(isRoot()).onFirst().captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                mainClock.autoAdvance = true
            }
        }
    }

    /** Stand-ins for what Discover holds: cut-outs with a white edge, and photo stills with a caption bar. */
    private object WallArt {
        fun png(seed: Int): ByteArray {
            val surface = Surface.makeRasterN32Premul(512, 512)
            val canvas = surface.canvas
            val hue = (seed * 47 % 360).toFloat()
            fun fill(color: Int) = Paint().apply { this.color = color; isAntiAlias = true }
            val main = java.awt.Color.HSBtoRGB(hue / 360, 0.55f, 0.85f)
            val deep = java.awt.Color.HSBtoRGB(hue / 360, 0.6f, 0.4f)
            val white = 0xFFFFFFFF.toInt()
            when (seed % 3) {
                0 -> {   // a cut-out face
                    canvas.drawCircle(256f, 256f, 236f, fill(white)); canvas.drawCircle(256f, 256f, 218f, fill(main))
                    canvas.drawCircle(180f, 220f, 26f, fill(deep)); canvas.drawCircle(332f, 220f, 26f, fill(deep))
                    canvas.drawArc(160f, 220f, 352f, 380f, 20f, 140f, false, fill(deep))
                }
                1 -> {   // a wide still
                    canvas.drawRRect(RRect.makeXYWH(8f, 90f, 496f, 332f, 24f), fill(white))
                    canvas.drawRRect(RRect.makeXYWH(16f, 98f, 480f, 316f, 18f), fill(deep))
                    canvas.drawCircle(256f, 230f, 84f, fill(main)); canvas.drawRect(Rect.makeXYWH(90f, 340f, 332f, 34f), fill(white))
                }
                else -> {   // a tall still
                    canvas.drawRRect(RRect.makeXYWH(80f, 8f, 352f, 496f, 24f), fill(white))
                    canvas.drawRRect(RRect.makeXYWH(88f, 16f, 336f, 480f, 18f), fill(main))
                    canvas.drawCircle(256f, 200f, 90f, fill(deep)); canvas.drawRect(Rect.makeXYWH(130f, 410f, 252f, 34f), fill(white))
                }
            }
            return surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes
        }
    }

    /** Owner, 24 Dec: Discover like Instagram. A sticker opened from the wall swipes on to the one beside it. */
    @Test fun aSwipeOnAStickersPageGoesToTheNextOneInTheWall() = flow { _, host, _ ->
        fun big(caption: String) = onAllNodes(this@DiscoverFlowTest.big(caption))
        openDiscover()
        tapTile("Sticker 1")
        waitFor("Swipe for the next sticker")
        big("Sticker 1").onFirst().performTouchInput { swipeLeft() }
        await("the next sticker's page") { big("Sticker 2").fetchSemanticsNodes().isNotEmpty() && big("Sticker 1").fetchSemanticsNodes().isEmpty() }
        await("the hint to go after the first swipe") { !shows("Swipe for the next sticker") }
        assertTrue(host.prefs.getBoolean("discover_swiped"))
        assertEquals(0, host.shared.size, "a swipe shares nothing")
        // One Back leaves the row, however far it was swiped.
        tapDescribed("Back")
        await("Discover again") { shows(TOPIC, substring = false) && !shows("More like this") }
    }

    @Test fun relatedStickersStartAtTheTopAndBackRestoresThePreviousScroll() = flow(height = 850) { _, _, _ ->
        val grid = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        fun scrollPosition() = onAllNodes(grid).fetchSemanticsNodes().singleOrNull()
            ?.config?.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.value?.invoke()
        fun hasPreview(caption: String) = onAllNodes(big(caption)).fetchSemanticsNodes().isNotEmpty()

        openDiscover()
        tapTile("Sticker 1")
        await("the first sticker at the top") { scrollPosition() == 0f && hasPreview("Sticker 1") }
        onAllNodes(grid).onFirst().performScrollToIndex(1)
        val related = tile("Sticker 2")
        val previousPosition = requireNotNull(scrollPosition())
        assertTrue(previousPosition > 0f, "the first sticker's page is scrolled")

        related.performSemanticsAction(SemanticsActions.OnClick)
        await("the second sticker at the top") { scrollPosition() == 0f && hasPreview("Sticker 2") }
        tapDescribed("Back")
        await("the first sticker's scroll position restored") { scrollPosition() == previousPosition }
        tapTile("Sticker 2")
        await("the second sticker reopened at the top") { scrollPosition() == 0f && hasPreview("Sticker 2") }
        tapDescribed("Back")
        tapDescribed("Back")
        await("the Discover feed directly, where it was left") { shows(TOPIC, substring = false) }
    }

    /**
     * TODO 27: opening a related pack reused one page (launchSingleTop), which kept the old scroll and made Back skip
     * the pack it came from. A different pack now stacks its own page (like stickers), so Back returns to the first
     * pack, not to Discover — the same fix that makes the new page open at the top.
     */
    @Test fun aRelatedPackOpensItsOwnPageSoBackReturnsToTheFirstPack() = flow { _, _, _ ->
        openDiscover()
        tap("Big feelings")                 // Discover -> the first pack's page
        waitFor("More like this")
        tap("Office hours")                 // the first pack -> a different, related pack
        waitFor("More like this")           // the related pack's own page has loaded
        tapDescribed("Back")                // with the old reuse this skipped straight to Discover
        await("back on the first pack's page, not Discover") {
            shows("Add to WhatsApp") && !shows(TOPIC, substring = false)
        }
        tapDescribed("Back")                // and one more Back reaches Discover
        await("Discover again") { shows(TOPIC, substring = false) }
    }

    /** The packs a search found can be put in another order. */
    @Test fun packsFromASearchCanBeSorted() = flow(modern = true) { _, _, _ ->
        openDiscover()
        assertFalse(shows("Best match"), "browsing has no order to choose")
        searchField().performTextInput("chai")
        waitFor("Packs · 3", substring = false)
        tap("Packs · 3", substring = false)
        waitFor("Chai old")
        fun order() = listOf("Chai old", "Chai new", "Chai big").sortedBy { top(it) }
        assertEquals(listOf("Chai old", "Chai new", "Chai big"), order(), "as the backend ranked them")
        fun choose(from: String, to: String) {
            tap(from, substring = false)
            await("“$to” in the menu") { inMenu(to).fetchSemanticsNodes().isNotEmpty() }
            inMenu(to).onFirst().performClick()
        }
        choose("Best match", "Newest")
        await("the newest first") { order() == listOf("Chai new", "Chai big", "Chai old") }
        searchField().assertIsNotFocused() // or the keyboard would come back over the sorted packs
        choose("Newest", "Most stickers")
        await("the biggest first") { order() == listOf("Chai big", "Chai old", "Chai new") }
    }

    /** "Not for me" hides a pack from the lists on this phone, can be undone at once, and leaves a way back. */
    @Test fun aPackThatIsNotForMeLeavesDiscoverAndCanComeBack() = flow { _, host, _ ->
        openDiscover()
        onAllNodes(hasText("Big feelings") and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnLongClick)
        await("the menu") { inMenu(HidePackText.HIDE).fetchSemanticsNodes().isNotEmpty() }
        inMenu(HidePackText.HIDE).onFirst().performClick()
        await("the pack to go") { !shows("Big feelings") }
        assertTrue(shows("Office hours"), "the other packs stay")
        waitFor(HidePackText.HIDDEN)
        tap("Undo", substring = false)
        waitFor("Big feelings")

        openPack("Big feelings")
        tapDescribed("More")
        await("the page's menu") { inMenu(HidePackText.HIDE).fetchSemanticsNodes().isNotEmpty() }
        inMenu(HidePackText.HIDE).onFirst().performClick()
        waitFor(TOPIC, substring = false)   // back on Discover
        await("the pack to go") { !shows("Big feelings") }
        assertTrue(!host.prefs.getString("hidden_packs").isNullOrBlank(), "it is remembered on the phone")

        // Its page, reached another way, offers it back.
        DeepLinkInbox.post("stickerdock://pack/${host.prefs.getString("hidden_packs")}")
        waitFor("Save only", substring = false)
        tapDescribed("More")
        await("the way back") { inMenu(HidePackText.SHOW).fetchSemanticsNodes().isNotEmpty() }
        inMenu(HidePackText.SHOW).onFirst().performClick()
        tapDescribed("Back")
        waitFor("Big feelings")
        assertEquals("", host.prefs.getString("hidden_packs"))
    }

    @Test fun likingADiscoverStickerShowsItInMineWithoutSavingIt() = flow { _, _, library ->
        openDiscover()
        tapTile("Sticker 1")
        val heart = hasContentDescription("Like sticker") and hasClickAction() and isEnabled()
        await("the like button to be ready") { onAllNodes(heart).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(heart).onFirst().performClick()
        await("the filled heart") { onAllNodes(hasContentDescription("Unlike sticker")).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(0L, library.counts().values.sum())

        tapDescribed("Back")
        tap("Mine", substring = false)
        tap("Liked", substring = false)
        tapTile("Sticker 1")
        val unlike = hasContentDescription("Unlike sticker") and hasClickAction() and isEnabled()
        await("the persisted like") { onAllNodes(unlike).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(unlike).onFirst().performClick()
        tapDescribed("Back")
        waitFor("Nothing liked yet", substring = false)
    }

    @Test fun aSearchWithNoResultsOffersMoodsAndNewStickersAndRecentSearchesCanBeRemoved() = flow { _, host, _ ->
        openDiscover()
        searchField().performTextInput("zzzz")
        waitFor("No stickers for “zzzz” yet.")
        assertTrue(shows("Try a mood") && shows("gussa", substring = false))
        waitFor("Newest stickers")
        await("the newest stickers") { onAllNodes(hasContentDescription("Sticker 1")).fetchSemanticsNodes().isNotEmpty() }
        assertNull(host.prefs.getString(SearchHistory.KEY), "typing alone stores nothing")

        // A mood is one tap to another search, and that one is remembered.
        tap("gussa", substring = false)
        waitFor("No stickers for “gussa” yet.")
        assertEquals("""["gussa"]""", host.prefs.getString(SearchHistory.KEY))

        // Empty the field and tap into it: the recent search is there, removable.
        tapDescribed("Clear search")
        waitFor("Big feelings")
        searchField().performClick()
        waitFor("Recent", substring = false)
        assertTrue(shows("Clear all", substring = false))
        tapDescribed("Remove gussa from recent searches")
        await("the recent searches to go") { !shows("Recent", substring = false) }
        assertNull(host.prefs.getString(SearchHistory.KEY))
    }

    @Test fun aFailedLoadSaysSoAndRetriesAndMovingFiltersBothLists() = flow(before = { feed, _ -> feed.down = true }) { feed, _, _ ->
        toDiscover()
        waitFor("Couldn't load.")
        feed.down = false
        tap("Try again", substring = false)
        waitFor("Big feelings")

        // The full pack list is one tap away and has the way back.
        tap(WallText.PACKS, substring = false)
        waitFor("Stickers", substring = false)
        waitFor("That's every pack for now", substring = true)
        tap("Stickers", substring = false)
        waitFor("Fresh pack", substring = false)

        // Moving is a backend filter on both lists; this feed has nothing moving, so the screen offers the way back.
        tap(WallText.PACKS, substring = false)
        tap("Moving", substring = false)
        waitFor("Clear filters", substring = false)
        assertTrue(onAllNodes(hasText("Moving") and isSelected()).fetchSemanticsNodes().isNotEmpty())
        assertTrue(feed.seen.any { it.startsWith("/rest/v1/discover_packs?") && "kind=eq.animated" in it })
        assertTrue(feed.seen.any { it.startsWith("/rest/v1/discover_stickers?") && "kind=eq.animated" in it })
        waitFor("Newest stickers")
        tap("Clear filters", substring = false)
        waitFor("Big feelings")
    }

    @Test fun savingFromThePackPageStoresThePackAndSaysSo() = flow { _, host, library ->
        openDiscover()
        openPack("Big feelings")
        tap("Save only", substring = false)
        // The first pack ever saved gets the full "Pack saved" page, on Home.
        waitFor("“Big feelings” is in My stickers")
        val saved = requireNotNull(library.packByRemote(PACK))
        assertEquals(3, library.packStickers(saved.id).size)
        assertTrue(host.addedToWhatsApp.isEmpty(), "Save only does not start WhatsApp")
    }

    @Test fun anAdultPackLinkShowsTheAgeGateAndNothingElseUntilConfirmed() = flow { _, host, _ ->
        waitFor(TOPIC, substring = false)
        DeepLinkInbox.post("stickerdock://pack/$ADULT")
        waitFor("18+ stickers", substring = false)
        assertFalse(shows("Savage replies"), "not even the title before the viewer confirms")
        tap("Not now", substring = false)
        await("the gate to close") { !shows("18+ stickers", substring = false) && shows(TOPIC, substring = false) }
        assertFalse(host.prefs.getBoolean(AppModel.KEY_ADULT))

        DeepLinkInbox.post("stickerdock://pack/$ADULT")
        waitFor("18+ stickers", substring = false)
        tap("I'm 18 or older", substring = false)
        waitFor("Savage replies")
        assertTrue(host.prefs.getBoolean(AppModel.KEY_ADULT))
        assertTrue(shows("18+"))
    }

    @Test fun withTheNewerFunctionsSearchThumbnailsAndRelatedComeFromThem() = flow(modern = true) { feed, _, _ ->
        openDiscover()
        // One request brings the thumbnails for the whole page of packs, and it carries the 18+ setting.
        await("the thumbnails request") { feed.posted.any { it.first.endsWith("/pack_previews") } }
        val previews = feed.posted.single { it.first.endsWith("/pack_previews") }.second
        assertTrue(PACK in previews && SECOND in previews, "both packs in one call")
        assertTrue("\"include_adult\":false" in previews)

        // A typo only the new search understands, in packs as well as stickers.
        searchField().performTextInput("ofice")
        waitFor("Packs · 1", substring = false)
        waitFor("Stickers · 3", substring = false)
        assertTrue(shows("Office hours"))
        assertFalse(shows("Big feelings"))
        val search = feed.posted.single { it.first.endsWith("/search_stickers_v2") }.second
        assertTrue("\"q\":\"ofice\"" in search && "\"include_adult\":false" in search)

        // The found pack's page: more like it comes from the function.
        openPack("Office hours")
        waitFor("More like this")
        assertTrue(shows("Big feelings"))
        val related = feed.posted.single { it.first.endsWith("/related_packs") }.second
        assertTrue(SECOND in related && "\"include_adult\":false" in related)

        assertTrue(feed.seen.none { it.startsWith("/rest/v1/rpc/search_stickers?") }, "the first search function is not needed")
        assertTrue(feed.seen.none { "title=" in it || "category=eq." in it }, "nor the title match, nor the category stand-in")
        assertEquals(1, feed.posted.count { it.first.endsWith("/pack_previews") }, "thumbnails already loaded are not asked for again")
    }

    /** Owner, 23 Dec: what people use and like most, with a place number; nothing when there is too little to rank. */
    @Test fun rankingsShowPlacesOnlyOnceThereIsEnoughToRank() = flow(modern = true, height = 2600) { feed, _, _ ->
        openDiscover()
        await("the ranking to be asked for") { feed.posted.count { it.first.endsWith("/top_stickers") } == 2 && feed.posted.any { it.first.endsWith("/top_packs") } }
        waitFor("Fresh pack", substring = false)
        assertFalse(shows("Top this") || shows("No. "), "no ranking is made up")
        feed.ranked = true
        // Changing 18+ refreshes Discover, but rankings still use general stickers and packs.
        tap("Profile", substring = false)
        tapDescribed("18+ humour")
        tap("I'm 18 or older")
        toDiscover()
        waitFor("Top this month", substring = false)     // two stickers are too few for the week
        // Packs say their place on their own strip; the third is only known from the ranking. The fresh one says so instead.
        waitFor("Chai break", substring = false)
        listOf(TopText.pack(1, 7), TopText.pack(3, 7), "Fresh pack").forEach { waitFor(it, substring = false) }
        listOf("Number 1", "Number 2").forEach { place ->
            assertEquals(1, onAllNodes(hasContentDescription(place)).fetchSemanticsNodes().size, place)
        }
        assertTrue(feed.posted.last { it.first.endsWith("/top_packs") }.second.contains("\"include_adult\":false"))
    }

    @Test fun aFilmPackNamesItsFilmAndATapSearchesForIt() = flow(modern = true) { feed, _, _ ->
        openDiscover()
        openPack("Big feelings")
        assertTrue(shows("Film: Hera Pheri"))
        tap("Film: Hera Pheri")
        await("the search for the film") { feed.posted.any { it.first.endsWith("/search_packs") && "Hera Pheri" in it.second } }
    }

    /** The counts come from the sync package; here a stand-in answers, so the page's own rules are what is checked. */
    @Test fun likeCountsStandNextToTheHeartFromThreeOnAndOfflineShowsNone() {
        val library = Library(StickerDatabase(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties()).also(StickerDatabase.Schema::create)),
            MemoryFiles(), now = { 1_000L }, newId = { "id" })
        Feed(modern = true).use { feed ->
            current = feed
            val app = AppModel(Host(), library, DiscoverClient.create(feed.url, "dev"))
            val asked = CopyOnWriteArrayList<List<String>>()
            app.discoverUi.likeCounts = { ids ->
                asked += ids
                mapOf(STICKER.replace('0', '1') to 12, STICKER.replace('0', '2') to 2)
            }
            var page by mutableStateOf("pack")
            val owner = object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() }
            runDesktopComposeUiTest(640, 2000, testTimeout = 3.minutes) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f), LocalViewModelStoreOwner provides owner) {
                        StickerDockTheme(false) {
                            if (page == "pack") DiscoverPackPage(app, PACK, {}, {}, {}, {}, {}, {}, {})
                            else DiscoverStickerPage(app, page, {}, {}, {})
                        }
                    }
                }
                await("the count on the pack page") { onAllNodes(hasContentDescription("12 likes")).fetchSemanticsNodes().size == 1 }
                assertEquals(3, asked.single().size, "one request for the whole pack")
                assertTrue(onAllNodes(hasContentDescription("2 likes")).fetchSemanticsNodes().isEmpty(), "too few to show")
                app.discoverUi.likeCounts = { error("offline") }
                page = STICKER.replace('0', '1')
                await("the count by the heart") { shows("More like this") && onAllNodes(hasContentDescription("Like sticker") and hasStateDescription("12 likes")).fetchSemanticsNodes().size == 1 }
                page = STICKER.replace('0', '2')
                await("the page without a count") { shows("More like this") && shows("Like", substring = false) && onAllNodes(hasStateDescription("2 likes")).fetchSemanticsNodes().isEmpty() }
            }
        }
    }

    /** The wall shows a count only where one really came back, and asks once for each page. */
    @Test fun likeCountsOnTheWallComeFromOneRequest() = flow { feed, _, library ->
        val app = AppModel(Host(), library, DiscoverClient.create(feed.url, "dev"))
        val asked = CopyOnWriteArrayList<List<String>>()
        app.discoverUi.likeCounts = { ids -> asked += ids; mapOf(STICKER.replace('0', '1') to 1_234, STICKER.replace('0', '2') to 2) }
        var here by mutableStateOf(true)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                StickerDockTheme(false) { if (here) DiscoverScreen(app, Modifier, rememberCoroutineScope(), {}, {}) }
            }
        }
        await("the count") { onAllNodes(hasContentDescription("1.2k likes")).fetchSemanticsNodes().size == 1 }
        assertEquals(1, onAllNodes(hasContentDescription("likes", substring = true)).fetchSemanticsNodes().size, "a low or unknown count is not shown")
        here = false; waitForIdle(); here = true
        await("the count again") { onAllNodes(hasContentDescription("1.2k likes")).fetchSemanticsNodes().size == 1 }
        assertEquals(1, asked.size, "coming back asks nothing twice")
    }

    private companion object {
        /** A valid Ogg Opus sound of 0.92 s. */
        val OPUS = OggOpus.write(List(46) { byteArrayOf(0x78, 1, 2) }, preSkip = 312)
        const val THIRD = """{"id":"55555555-5555-4555-8555-555555555555","title":"Chai break","category":"funny","sticker_count":3}"""
        const val PACK = "11111111-1111-4111-8111-111111111111"
        const val SECOND = "22222222-2222-4222-8222-222222222222"
        const val CHAI_PACKS = """[{"id":"c0000000-0000-4000-8000-000000000001","title":"Chai old","sticker_count":5,"updated_at":"2026-11-01T10:00:00+00:00"},
            {"id":"c0000000-0000-4000-8000-000000000002","title":"Chai new","sticker_count":3,"updated_at":"2026-12-20T10:00:00+00:00"},
            {"id":"c0000000-0000-4000-8000-000000000003","title":"Chai big","sticker_count":20,"updated_at":"2026-12-01T10:00:00+00:00"}]"""
        const val ADULT = "44444444-4444-4444-8444-444444444444"
        /** Sticker ids are this with every 0 replaced by the sticker's number. */
        const val STICKER = "a000000a-0000-4000-8000-00000000000a"
        fun wallId(i: Int) = "b${i.toString().padStart(7, '0')}-0000-4000-8000-00000000000b"
        val ID = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
    }
}
