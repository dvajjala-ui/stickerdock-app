package app.stickerdock.android

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * The preview people download is a debug build. Its adb hooks can wipe the library and show it over the lock screen, so
 * no other app on the phone may reach them.
 */
class DebugManifestTest {
    /** Component name to the reason why any app may open it. None is harmless so far. */
    private val harmless = emptyMap<String, String>()

    @Test fun onlyAdbReachesTheDebugHooks() {
        val android = "http://schemas.android.com/apk/res/android"
        val manifest = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder()
            .parse(File("src/debug/AndroidManifest.xml"))
        val parts = listOf("activity", "activity-alias", "receiver", "service", "provider").flatMap { tag ->
            manifest.getElementsByTagName(tag).let { found -> (0 until found.length).map { found.item(it) as Element } }
        }
        assertTrue("the manifest was read", parts.isNotEmpty())
        // Without "exported" a component still counts: with an intent filter it may be open.
        val open = parts.filter { it.getAttributeNS(android, "exported") != "false" }
            .filter { it.getAttributeNS(android, "permission") != "android.permission.DUMP" }
            .map { it.getAttributeNS(android, "name") }.filter { it !in harmless }
        assertEquals("open to every app on the phone", emptyList<String>(), open)
    }
}
