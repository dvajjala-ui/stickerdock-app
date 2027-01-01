package app.stickerdock

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.stickerdock.core.DeepLinkInbox
import app.stickerdock.core.Rating
import app.stickerdock.core.StickerKind
import app.stickerdock.db.StickerDatabase
import app.stickerdock.discover.DiscoverClient
import app.stickerdock.host.HostActions
import app.stickerdock.host.ImportProgress
import app.stickerdock.host.Prefs
import app.stickerdock.host.TargetKind
import app.stickerdock.host.WhatsAppState
import app.stickerdock.host.WhatsAppTarget
import app.stickerdock.library.AddResult
import app.stickerdock.library.Library
import app.stickerdock.library.Origin
import app.stickerdock.library.StickerFiles
import app.stickerdock.ui.AppModel
import app.stickerdock.ui.HomeMotion
import app.stickerdock.ui.HomeText
import app.stickerdock.ui.ReplyText
import app.stickerdock.ui.MOODS
import app.stickerdock.ui.StickerDockRoot
import app.stickerdock.ui.StickerGestures
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.map.Mapper
import kotlinx.coroutines.flow.MutableStateFlow
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** Reply on a whole app: what is ready to send, the moods' own stickers, what plays, and packs one tap from WhatsApp. */
@OptIn(ExperimentalTestApi::class)
class HomeScreenTest {
    private val sent = "Send "

    @Test fun theBigRowSendsInOneTapAndPlaysOnlyAFew() {
        val library = library()
        val moving = (1..6).map { library.add("Moving $it", moving = it) }
        (1..6).forEach { library.add("Still $it", still = it) }
        val host = Host()
        home(host, library) {
            waitFor(hasText(HomeText.HERO_TITLE))
            waitFor(hasContentDescription(sent, substring = true) and hasClickAction())
            // Moving ones lead although the still ones are newer, and only some of them play.
            press(hasContentDescription("${sent}Moving", substring = true) and hasClickAction())
            assertEquals(1, host.shared.size)
            assertTrue(host.shared.single() in moving)
            waitUntil(timeoutMillis = 5_000) { playing() > 0 }
            assertTrue(playing() <= HomeMotion.HERO + HomeMotion.MOODS + HomeMotion.GRID, "${playing()} play at once")
            // A hold shares and a tap opens, as on every sticker.
            val card = onAllNodes(hasContentDescription("Moving 6") and hasClickAction()).onFirst().fetchSemanticsNode().config
            assertEquals(StickerGestures.OPEN, card.getOrNull(SemanticsActions.OnClick)?.label)
            assertEquals(StickerGestures.SHARE, card.getOrNull(SemanticsActions.OnLongClick)?.label)
            assertEquals("Moving", card.getOrNull(SemanticsProperties.StateDescription))
            press(hasContentDescription("Moving 6") and hasClickAction())
            waitFor(hasText("Edit name", substring = true))
        }
    }

    @Test fun nothingPlaysWithReduceMotion() {
        val library = library()
        (1..8).forEach { library.add("Moving $it", moving = it) }
        val host = Host().apply { prefs.putBoolean(AppModel.KEY_REDUCE_MOTION, true) }
        home(host, library) {
            waitFor(hasContentDescription(sent, substring = true) and hasClickAction())
            waitForIdle()
            assertEquals(0, playing())
        }
    }

    /** The vault and, while 18+ is off, adult stickers stay out of the big row, the moods and the grid. */
    @Test fun privateAndAdultStickersNeverReachHome() {
        val library = library()
        (1..8).forEach { library.add("Open $it", still = it) }
        library.setVault(listOf(library.add("Vault lol", still = 20)), true)
        library.add("Adult pyaar", still = 21, rating = Rating.ADULT)
        home(Host(), library) {
            waitFor(hasContentDescription(sent, substring = true) and hasClickAction())
            listOf("Vault lol", "Adult pyaar").forEach {
                assertTrue(onAllNodes(hasContentDescription(it, substring = true)).fetchSemanticsNodes().isEmpty(), "$it is on Home")
            }
            // Picked, those moods have no answer either, and their emoji stood in for them.
            press(hasText("lol") and hasClickAction())
            waitFor(hasText("Nothing for “lol” yet"))
        }
    }

    @Test fun packsAreReachedFromMineAndHomeKeepsTheReadyRow() {
        val library = library()
        val ids = (1..4).map { library.add("Pack sticker $it", still = it) }
        library.addToPack(library.createPack("Office Ke Dukh", StickerKind.STATIC), ids)
        home(Host(), library) {
            waitFor(hasText(HomeText.HERO_TITLE))
            assertTrue(onAllNodes(hasText("Your packs")).fetchSemanticsNodes().isEmpty())
            press(hasText("Mine") and hasClickAction())
            press(hasText("Packs ·", substring = true) and hasClickAction())
            waitFor(hasText("Office Ke Dukh"))
        }
    }

    /** Emptiness is only said once the library has answered; until then neither the start card nor "Ready to send". */
    @Test fun anEmptyLibraryInvitesAndNeverShowsTheBigRow() = home(Host(), library()) {
        waitFor(hasText(HomeText.START_TITLE))
        onAllNodes(hasText("Add from WhatsApp") and hasClickAction()).onFirst().assertIsDisplayed()
        assertFalse(onAllNodes(hasText(HomeText.HERO_TITLE)).fetchSemanticsNodes().isNotEmpty())
    }

    /**
     * Pictures of Home to look at, never compared: set STICKERDOCK_HOME_STICKERS to a folder of real `.webp` stickers.
     * They go to `shared/build/home-snapshots/`.
     */
    @Test fun picturesOfHome() {
        val folder = System.getenv("STICKERDOCK_HOME_STICKERS")?.let(::File) ?: return
        val files = folder.listFiles { f -> f.extension == "webp" }.orEmpty().sortedBy { it.name }
        SingletonImageLoader.setUnsafe { context ->
            ImageLoader.Builder(context).components {
                add(Mapper<String, ByteArray> { data, _ -> if (data.startsWith("file://")) File(data.removePrefix("file://")).readBytes() else null })
            }.build()
        }
        val out = File("build/home-snapshots").apply { mkdirs() }
        fun full() = library().also { library ->
            val words = MOODS.map { it.second }.filter { it != "sleep" && it != "thanks" }
            val ids = files.mapIndexedNotNull { i, f ->
                (library.addSticker(f.readBytes(), Origin.IMPORT, label = "${words[i % words.size]} $i") as? AddResult.Added)?.id
            }
            ids.takeLast(5).forEach(library::markUsed)
            ids.take(4).forEach { library.setFavorite(it, true) }
            ids.groupBy { library.sticker(it)!!.kind }.values.forEach { same ->
                listOf("Office Ke Dukh", "Good morning family", "Cricket", "Chai").forEachIndexed { i, name ->
                    val some = same.drop(i * 5).take(4 - i % 3)
                    if (some.isNotEmpty()) library.addToPack(library.createPack(name, library.sticker(same.first())!!.kind), some)
                }
            }
        }
        for (dark in listOf(false, true)) for (kind in listOf("full", "empty", "large-font", "sideways", "mood")) {
            val library = if (kind == "empty") library() else full()
            val (width, height) = if (kind == "sideways") 1560 to 720 else 720 to 1500
            home(Host(), library, dark, width, height, if (kind == "large-font") 1.6f else 1f) {
                waitFor(hasText(ReplyText.PRIVATE))
                fun shot(part: String) {
                    repeat(12) { Thread.sleep(100); mainClock.advanceTimeBy(200) }
                    val bitmap = onAllNodes(isRoot()).onFirst().captureToImage().asSkiaBitmap()
                    File(out, "home-$kind-${if (dark) "dark" else "light"}$part.png")
                        .writeBytes(Image.makeFromBitmap(bitmap).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                }
                if (kind == "mood") press(hasText("gussa") and hasClickAction())
                shot("")
                if (kind == "full" || kind == "large-font") {
                    onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToKey("hero")
                    shot("-end")
                }
            }
        }
    }

    // ---- the app around it ----

    private fun home(host: Host, library: Library, dark: Boolean = false, width: Int = 720, height: Int = 1500, fontScale: Float = 1f,
                     script: ComposeUiTest.() -> Unit) {
        DeepLinkInbox.pending.value?.let { DeepLinkInbox.consume(it) }
        val discover = DiscoverClient.create("", "")
        runDesktopComposeUiTest(width, height, testTimeout = 3.minutes) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f, fontScale)) { StickerDockRoot(host, library, discover, dark = dark) }
            }
            script()
        }
    }

    private fun ComposeUiTest.waitFor(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = 10_000) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun ComposeUiTest.press(matcher: SemanticsMatcher) {
        waitFor(matcher)
        onAllNodes(matcher).onFirst().performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun ComposeUiTest.playing() =
        onAllNodes(hasTestTag(HomeMotion.PLAYING_TAG), useUnmergedTree = true).fetchSemanticsNodes().size

    private fun Library.add(label: String, still: Int = 0, moving: Int = 0, rating: Rating = Rating.GENERAL): String {
        // The byte count makes each moving one its own sticker.
        val bytes = if (moving > 0) TestWebp.animated(extraBytes = 64 + moving) else TestWebp.vp8(salt = still)
        return (addSticker(bytes, Origin.IMPORT, label = label, rating = rating) as AddResult.Added).id
    }

    private fun library(): Library {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties().apply { put("foreign_keys", "true") })
        StickerDatabase.Schema.create(driver)
        val dir = File("build/home-snapshots/files-${System.nanoTime()}").apply { mkdirs(); deleteOnExit() }
        val files = object : StickerFiles {
            private fun file(id: String) = File(dir, "$id.webp").apply { deleteOnExit() }
            override fun write(id: String, bytes: ByteArray) = file(id).writeBytes(bytes)
            override fun read(id: String) = file(id).takeIf { it.isFile }?.readBytes()
            override fun delete(id: String) { file(id).delete() }
            override fun path(id: String) = file(id).absolutePath
        }
        var clock = 1_700_000_000_000
        var seq = 0
        return Library(StickerDatabase(driver), files, now = { clock++ }, newId = { "id-${++seq}" })
    }

    private class Host : HostActions {
        val shared = mutableListOf<String>()
        val addedToAll = mutableListOf<String>()
        override val whatsApp = MutableStateFlow(WhatsAppState(
            listOf(WhatsAppTarget("0:com.whatsapp", "WhatsApp", "com.whatsapp", 0, TargetKind.WHATSAPP, ready = true)), keyboardEnabled = true))
        override val importProgress = MutableStateFlow<ImportProgress?>(null)
        override val prefs = object : Prefs {
            val map = mutableMapOf<String, Any?>(AppModel.KEY_WELCOME to true)
            override fun getBoolean(key: String, default: Boolean) = map[key] as? Boolean ?: default
            override fun putBoolean(key: String, value: Boolean) { map[key] = value }
            override fun getString(key: String) = map[key] as? String
            override fun putString(key: String, value: String?) { map[key] = value }
        }
        override val appVersion = "test"
        override val appId = "app.stickerdock.dev"
        override fun shareStickers(stickerIds: List<String>) { shared += stickerIds }
        override fun addToAllWhatsApps(packId: String) { addedToAll += packId }
        override fun addToWhatsApp(packId: String, targetId: String) {}
        override fun refreshWhatsApp() {}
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
}
