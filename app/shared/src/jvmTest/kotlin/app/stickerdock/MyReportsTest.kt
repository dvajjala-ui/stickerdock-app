package app.stickerdock

import app.stickerdock.core.LocalDates
import app.stickerdock.discover.DiscoverClient
import app.stickerdock.discover.ReportReceipt
import app.stickerdock.host.Prefs
import app.stickerdock.ui.FeatureReady
import app.stickerdock.ui.MyReports
import app.stickerdock.ui.ReportText
import app.stickerdock.ui.SentReport
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodedPath
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Owner's task 48: a report has a number, and the person sees what became of it. */
class MyReportsTest {
    private class MemoryPrefs : Prefs {
        val map = mutableMapOf<String, String?>()
        override fun getBoolean(key: String, default: Boolean) = default
        override fun putBoolean(key: String, value: Boolean) {}
        override fun getString(key: String) = map[key]
        override fun putString(key: String, value: String?) { map[key] = value }
    }

    /** The two calls of the contract. */
    private class Server {
        val asked = mutableListOf<Pair<String, String>>()
        var down = false
        var tickets = ArrayDeque(listOf("SD-AAAAA", "SD-BBBBB", "SD-CCCCC"))
        val states = mutableMapOf<String, String>()
        val client = DiscoverClient.withHttp("https://feed.test", HttpClient(MockEngine { request ->
            val call = request.url.encodedPath.substringAfterLast('/')
            val body = request.body.toByteArray().decodeToString()
            asked += call to body
            val json = headersOf(HttpHeaders.ContentType, "application/json")
            if (down) return@MockEngine respond("""{"message":"down"}""", HttpStatusCode.InternalServerError, json)
            respond(when (call) {
                "submit_report" -> """[{"ticket":"${tickets.removeFirst()}","due_at":"$DUE"}]"""
                else -> Regex("SD-[A-Z0-9]{5}").find(body)!!.value.let { ticket ->
                    states[ticket]?.let { """[{"ticket":"$ticket","state":"$it","due_at":"$DUE"}]""" } ?: "[]"
                }
            }, HttpStatusCode.OK, json)
        }) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; explicitNulls = false }) } })
    }

    private val prefs = MemoryPrefs()
    private val server = Server()
    private var clock = 1_000L
    private fun reports() = MyReports(prefs, server.client, now = { clock })

    @Test fun theNumberIsKeptOnThePhoneAndWhatWasReportedIsNot() = runBlocking {
        val sent = reports().send("sticker", "sticker-id", "hate")
        assertEquals(SentReport("SD-AAAAA", "sticker", "hate", 1_000, DUE), sent)
        assertEquals("submit_report" to """{"target_type":"sticker","target_id":"sticker-id","reason":"hate"}""", server.asked.single())
        clock = 2_000
        val later = reports()   // the app was closed in between
        later.send("pack", "pack-id", "other", email = "me@example.org")
        assertEquals(listOf("SD-BBBBB", "SD-AAAAA"), reports().list.map { it.ticket })
        assertTrue("\"contact_email\":\"me@example.org\"" in server.asked.last().second)
        val stored = prefs.map.getValue(MyReports.KEY)!!
        listOf("example.org", "sticker-id", "pack-id").forEach { assertFalse(it in stored, "$it was kept") }
    }

    /** Reporting again can only make a report graver, and the server then keeps the new reason under the same number. */
    @Test fun reportingTheSameThingAgainStaysOneLine() = runBlocking {
        server.tickets = ArrayDeque(listOf("SD-AAAAA", "SD-BBBBB", "SD-AAAAA"))
        val mine = reports()
        mine.send("sticker", "a", "hate"); mine.send("sticker", "b", "hate")
        clock = 9_000
        mine.send("sticker", "a", "other")
        assertEquals(listOf("SD-AAAAA" to 1_000L, "SD-BBBBB" to 1_000L), mine.list.map { it.ticket to it.sentAt })
        assertEquals("other", mine.list.first().reason, "the reason sent last")
    }

    @Test fun aReportThatDidNotArriveIsNotListed() = runBlocking {
        server.down = true
        val mine = reports()
        assertTrue(runCatching { mine.send("sticker", "a", "hate") }.isFailure)
        assertEquals(emptyList(), mine.list)
    }

    @Test fun answersAreFetchedUntilTheReportIsClosed() = runBlocking {
        val mine = reports()
        repeat(3) { mine.send("sticker", "s$it", "hate") }
        server.states += mapOf("SD-AAAAA" to "removed", "SD-BBBBB" to "down_for_now")   // the third number is unknown to the server
        assertTrue(mine.refresh())
        assertEquals(mapOf("SD-CCCCC" to "open", "SD-BBBBB" to "down_for_now", "SD-AAAAA" to "removed"), mine.list.associate { it.ticket to it.state })
        assertEquals(mine.list, reports().list)
        server.asked.clear()
        server.states["SD-BBBBB"] = "kept"
        assertTrue(mine.refresh())
        assertEquals(2, server.asked.size, "a closed report is not asked for again")
        server.down = true
        assertFalse(mine.refresh())
        assertEquals("kept", mine.list.first { it.ticket == "SD-BBBBB" }.state, "what was known stays")
    }

    @Test fun theListDoesNotGrowWithoutEndAndSurvivesABrokenOne() = runBlocking {
        prefs.map[MyReports.KEY] = "not a list"
        val mine = reports()
        assertEquals(emptyList(), mine.list)
        server.tickets = ArrayDeque((10_000..10_000 + MyReports.MAX).map { "SD-$it" })
        repeat(MyReports.MAX + 1) { mine.send("sticker", "s$it", "hate") }
        assertEquals(MyReports.MAX, reports().list.size)
        assertEquals("SD-${10_000 + MyReports.MAX}", reports().list.first().ticket)
    }

    /** A full list makes room by forgetting an answered report; one that still waits is only dropped when all of them do. */
    @Test fun aFullListForgetsAnsweredReportsFirst() = runBlocking {
        val mine = reports()
        server.tickets = ArrayDeque((10_000 until 10_000 + MyReports.MAX + 2).map { "SD-$it" })
        repeat(MyReports.MAX) { mine.send("sticker", "s$it", "hate") }
        server.states += mapOf("SD-10003" to "kept", "SD-10007" to "removed")
        mine.refresh()
        mine.send("sticker", "one more", "hate")
        assertEquals(setOf("SD-10000", "SD-10007"), mine.list.map { it.ticket }.toSet() intersect setOf("SD-10000", "SD-10003", "SD-10007"),
            "the oldest answered one went, the oldest open one stayed")
        mine.send("sticker", "and one", "hate")
        assertEquals(MyReports.MAX, mine.list.size)
        assertTrue(mine.list.none { it.closed } && mine.list.last().ticket == "SD-10000")
    }

    /** The server knows a person by the network they are on: a report sent twice, from Wi-Fi and from mobile, counts as two people. */
    @Test fun aReportIsNeverSentTwiceByItself() {
        var reported = 0
        var asked = 0
        val real = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        real.createContext("/") { exchange ->
            exchange.requestBody.readBytes()
            when {
                exchange.requestURI.path.endsWith("/submit_report") -> { reported++; exchange.close() }   // the line breaks before an answer
                exchange.requestURI.path.endsWith("/report_status") -> if (asked++ == 1) exchange.close() else {
                    exchange.responseHeaders.set("Content-Type", "application/json")
                    exchange.sendResponseHeaders(200, 2); exchange.responseBody.use { it.write("[]".encodeToByteArray()) }
                }
            }
        }
        real.start()
        try {
            val client = DiscoverClient.create("http://127.0.0.1:${real.address.port}", "dev")
            runBlocking {
                client.reportStatus("SD-AAAAA")   // leaves a connection open, as browsing does
                assertTrue(runCatching { client.report("sticker", "s", "hate") }.isFailure)
                assertEquals(1, reported)
                asked = 1
                client.reportStatus("SD-AAAAA")
                assertTrue(asked > 2, "asking what became of it is repeated, for that changes nothing")
            }
        } finally {
            real.stop(0)
        }
    }

    @Test fun everyStateIsSaidInPlainWords() {
        val due = 1_800_000_000_000L
        val report = SentReport("SD-AAAAA", "pack", "minor", due - 86_400_000, java.time.Instant.ofEpochMilli(due).toString())
        val moment = "${LocalDates.day(due).label}, ${LocalDates.time(due)}"
        assertEquals("You'll get an answer by $moment. Find it in Settings, under My reports.", ReportText.promise(report, due))
        assertEquals("We're still looking at it. Find it in Settings, under My reports.", ReportText.promise(report, due + 1))
        assertEquals("We'll look at it. Find it in Settings, under My reports.", ReportText.promise(report.copy(dueAt = null), due))
        fun said(state: String, now: Long = due) = ReportText.state(report.copy(state = state), now)
        assertEquals("Waiting for an answer, by $moment.", said(ReportReceipt.OPEN))
        assertEquals("This is taking longer than we said. We'll still check it.", said(ReportReceipt.OPEN, due + 1))
        assertEquals("It isn't shown for now. We'll still check it.", said(ReportReceipt.DOWN_FOR_NOW))
        // The answer to a pack can be that only one sticker went; the pack is in Discover again then.
        assertEquals("We took it down, or took the sticker out. Thank you for telling us.", said(ReportReceipt.REMOVED))
        assertEquals("We checked it, and it stays.", said(ReportReceipt.KEPT))
        assertEquals("We took it down. Thank you for telling us.", ReportText.state(report.copy(type = "sticker", state = ReportReceipt.REMOVED), due))
        assertEquals("Waiting for an answer, by $moment.", said("something new"))
        assertEquals("Involves a child", ReportText.reason("minor"))
        assertTrue(ReportText.what(report).startsWith("Pack, sent on "))
    }

    @Test fun theTimeOfDayIsReadLikeAClock() {
        val hour = 3_600_000L
        assertEquals(listOf("12:00 am", "9:05 am", "12:00 pm", "11:59 pm"),
            listOf(0L, 9 * hour + 5 * 60_000, 12 * hour, 24 * hour - 1).map { LocalDates.time(it, 0) })
        assertEquals("2:30 pm", LocalDates.time(9 * hour, 5 * hour + hour / 2))
    }

    /** No mail goes out while the database keeps them back, so none is offered. */
    @Test fun anAnswerByMailIsNotOfferedYet() {
        assertFalse(FeatureReady.REPORT_MAIL)
        assertTrue(ReportText.isEmail("a.b@example.org"))
        listOf("", "a@b", "a b@example.org", "a@example.org,b@example.org").forEach { assertFalse(ReportText.isEmail(it), it) }
    }

    private companion object { const val DUE = "2027-01-01T09:00:00+00:00" }
}
