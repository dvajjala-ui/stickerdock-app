package app.stickerdock

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.stickerdock.core.OggOpus
import app.stickerdock.core.StickerKind
import app.stickerdock.db.StickerDatabase
import app.stickerdock.host.HostActions
import app.stickerdock.host.ImportProgress
import app.stickerdock.host.Prefs
import app.stickerdock.host.SoundWork
import app.stickerdock.host.WhatsAppState
import app.stickerdock.library.AddResult
import app.stickerdock.library.Library
import app.stickerdock.library.Origin
import app.stickerdock.library.SoundMarks
import app.stickerdock.library.StickerFiles
import app.stickerdock.ui.SoundText
import app.stickerdock.ui.StickerDockTheme
import app.stickerdock.ui.StickerSoundCard
import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

@OptIn(ExperimentalTestApi::class)
class StickerSoundCardTest {
    private object NoFiles : StickerFiles {
        override fun write(id: String, bytes: ByteArray) {}
        override fun read(id: String): ByteArray? = null
        override fun delete(id: String) {}
        override fun path(id: String) = id
    }
    private val library = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties().apply { put("foreign_keys", "true") }).let {
        StickerDatabase.Schema.create(it)
        Library(StickerDatabase(it), NoFiles, now = { 1L }, newId = { "sticker" })
    }
    private val id = (library.addSticker(TestWebp.vp8(salt = 1), Origin.CREATE) as AddResult.Added).id
    private val host = Phone()
    private var added = 0

    @Test fun recordHearAndRemoveASound() = card { shot ->
        onNodeWithText(SoundText.EMPTY).assertExists()
        shot("empty")
        onNodeWithText("Record").performClick()
        onNodeWithText("Recording 3.2 s").assertExists()
        shot("recording")
        onNodeWithText("Done").performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("Sound · 0.9 s")).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText(SoundText.HOW).assertExists()
        shot("with-sound")
        onNodeWithText("Play").performClick()
        assertEquals(listOf("sticker"), host.played)
        val left = host.left
        onNodeWithText("Stop").performClick()
        assertEquals(left + 1, host.left, "the same button stops it")
        onNodeWithText("Add to WhatsApp").performClick()
        assertEquals(1, added)
        // Another sound is two taps away, and the one that is there stays until the new one is made.
        onNodeWithText("Change").performClick()
        onNodeWithText(SoundText.VIDEO).performClick()
        assertEquals(listOf("video sticker"), host.picked)
        assertNotNull(library.sound(id))
        onNodeWithText("Cancel").performClick()
        onNodeWithText("Remove").performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(SoundText.ADD)).fetchSemanticsNodes().isNotEmpty() }
        assertNull(library.sound(id))
    }

    @Test fun anOldWhatsAppIsNamedAsTheReason() {
        host.plays = false
        library.setSound(id, sound())
        card { onNodeWithText(SoundText.OLD).assertExists() }
    }

    @Test fun aPhoneThatCannotMakeSoundsShowsNothing() {
        host.can = false
        card { assertTrue(onAllNodes(hasText("Sound", substring = true) or hasText(SoundText.ADD)).fetchSemanticsNodes().isEmpty()) }
    }

    @Test fun aPhoneThatCannotMakeSoundsStillPlaysTheOneASavedStickerHas() {
        host.can = false
        library.setSound(id, sound())
        card {
            onNodeWithText("Play").assertExists()
            onNodeWithText("Remove").assertExists()
            assertTrue(onAllNodes(hasText("Change")).fetchSemanticsNodes().isEmpty(), "nothing is offered that can't work")
        }
    }

    @Test fun tilesAndPacksKnowWhichStickersHaveASound() = runBlocking {
        val pack = library.createPack("Chai", StickerKind.STATIC)
        library.addToPack(pack, listOf(id))
        assertEquals(SoundMarks(), library.soundMarksFlow().first())
        library.setSound(id, sound())
        assertEquals(SoundMarks(setOf(id), setOf(pack)), library.soundMarksFlow().first())
        library.deleteStickers(listOf(id))
        assertEquals(SoundMarks(), library.soundMarksFlow().first(), "a deleted sticker marks nothing")
    }

    @Test fun closingTheStickerStopsTheMicrophone() { card { }; assertEquals(1, host.left) }

    private fun sound() = OggOpus.write(List(46) { byteArrayOf(0x78, 1, 2) }, preSkip = 312)

    /** 320 dp is the narrowest phone the app has to work on. */
    private fun card(check: ComposeUiTest.((String) -> Unit) -> Unit) = runDesktopComposeUiTest(320, 320) {
        setContent { StickerDockTheme(dark = false) { Box(Modifier.padding(16.dp)) { StickerSoundCard(host, library, id, onAdd = { added++ }) } } }
        check { name ->
            if (System.getenv("STICKERDOCK_SNAPSHOTS") != null) {
                val picture = Image.makeFromBitmap(onNode(isRoot()).captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes
                File("build/ui-snapshots").apply { mkdirs() }.resolve("sound-$name.png").writeBytes(picture)
            }
        }
    }

    private inner class Phone : HostActions {
        var can = true
        var plays: Boolean? = true
        var left = 0
        val played = mutableListOf<String>()
        override val canMakeSounds get() = can
        override val whatsAppPlaysSounds get() = plays
        override val soundWork = MutableStateFlow<SoundWork>(SoundWork.None)
        override fun recordSound(stickerId: String) { soundWork.value = SoundWork.Recording(stickerId, 3_240) }
        override fun finishRecording() { library.setSound(id, sound()); soundWork.value = SoundWork.None }
        override fun leaveSound() { left++; soundPlaying.value = null }
        override val canPlaySounds = true
        override val soundPlaying = MutableStateFlow<String?>(null)
        val picked = mutableListOf<String>()
        override fun pickVideoSound(stickerId: String) { picked += "video $stickerId" }
        override fun playSound(stickerId: String) { played += stickerId; soundPlaying.value = stickerId }
        override val whatsApp = MutableStateFlow(WhatsAppState())
        override val importProgress = MutableStateFlow<ImportProgress?>(null)
        override val prefs = object : Prefs {
            override fun getBoolean(key: String, default: Boolean) = default
            override fun putBoolean(key: String, value: Boolean) {}
            override fun getString(key: String): String? = null
            override fun putString(key: String, value: String?) {}
        }
        override val appVersion = "test"
        override val appId = "test"
        override fun addToAllWhatsApps(packId: String) {}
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
