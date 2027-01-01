package app.stickerdock

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.stickerdock.core.Rating
import app.stickerdock.core.Sha256
import app.stickerdock.db.StickerDatabase
import app.stickerdock.discover.DiscoverClient
import app.stickerdock.discover.DiscoverSearch
import app.stickerdock.library.AddResult
import app.stickerdock.library.Library
import app.stickerdock.library.Origin
import app.stickerdock.library.StickerFiles
import app.stickerdock.library.StickerFilter
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StickerLikesTest {
    private val first = "00000000-0000-4000-8000-000000000001"
    private val second = "00000000-0000-4000-8000-000000000002"

    private class Fixture {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { StickerDatabase.Schema.create(it) }
        val data = mutableMapOf<String, ByteArray>()
        private var sequence = 0
        private var clock = 1_000L
        private val files = object : StickerFiles {
            override fun write(id: String, bytes: ByteArray) { data[id] = bytes }
            override fun read(id: String) = data[id]
            override fun delete(id: String) { data.remove(id) }
            override fun path(id: String) = "/mem/$id.webp"
        }
        fun library() = Library(StickerDatabase(driver), files, now = { clock++ }, newId = { "id-${++sequence}" })
    }

    @Test fun likingDiscoverPersistsOnlyTheIdAndCanBeUndone() = runBlocking {
        val fixture = Fixture()
        fixture.library().toggleDiscoverLike(first, null, Rating.GENERAL)
        val reopened = fixture.library()
        assertTrue(fixture.data.isEmpty())
        assertTrue(reopened.stickers(StickerFilter()).isEmpty())
        assertEquals(listOf(first), reopened.likedDiscoverIdsFlow(false).first())
        assertTrue(reopened.discoverLikedFlow(first, null, Rating.GENERAL).first())

        reopened.toggleDiscoverLike(first, null, Rating.GENERAL)
        assertFalse(reopened.discoverLikedFlow(first, null, Rating.GENERAL).first())
        assertTrue(reopened.likedDiscoverIdsFlow(false).first().isEmpty())
    }

    /** A tap or a hold on an opened sticker: liking twice must not take the like away, nor queue a second change for sync. */
    @Test fun likingAgainKeepsTheLike() = runBlocking {
        val library = Fixture().library()
        library.likeDiscover(first, null, Rating.GENERAL)
        val changes = library.likeChanges()
        library.likeDiscover(first, null, Rating.GENERAL)
        assertTrue(library.discoverLikedFlow(first, null, Rating.GENERAL).first())
        assertEquals(listOf(first), library.likedDiscoverIdsFlow(false).first())
        assertEquals(changes, library.likeChanges())
        // A liked copy in the library counts as liked too.
        val bytes = TestWebp.vp8(salt = 1)
        val localId = (library.addSticker(bytes, Origin.IMPORT) as AddResult.Added).id
        library.setFavorite(localId, true)
        library.likeDiscover(second, Sha256.hex(bytes), Rating.GENERAL)
        assertTrue(library.sticker(localId)!!.favorite)
        assertEquals(listOf(first), library.likedDiscoverIdsFlow(false).first())
    }

    /** Mine's "Made by you" and "From Discover": alone, with a search, and with a slip in the search. */
    @Test fun theLibraryCanShowOnlyWhatWasMadeHereOrSavedFromDiscover() = runBlocking {
        val library = Fixture().library()
        fun add(salt: Int, origin: Origin) = (library.addSticker(TestWebp.vp8(salt = salt), origin, label = "drama $salt") as AddResult.Added).id
        val made = add(1, Origin.CREATE); val saved = add(2, Origin.DISCOVER); val brought = add(3, Origin.IMPORT)
        fun ids(origin: Origin?, query: String = "") = library.stickers(StickerFilter(query = query, origin = origin)).map { it.id }.toSet()
        for (query in listOf("", "drama", "drma")) {
            assertEquals(setOf(made, saved, brought), ids(null, query), "“$query”, all")
            assertEquals(setOf(made), ids(Origin.CREATE, query), "“$query”, made here")
            assertEquals(setOf(saved), ids(Origin.DISCOVER, query), "“$query”, from Discover")
        }
    }

    @Test fun anExistingFavoriteAndItsDiscoverCopyShareOneHeart() = runBlocking {
        val library = Fixture().library()
        val bytes = TestWebp.vp8(salt = 1)
        val sha = Sha256.hex(bytes)
        val localId = (library.addSticker(bytes, Origin.IMPORT) as AddResult.Added).id
        library.setFavorite(localId, true)
        assertTrue(library.discoverLikedFlow(first, sha, Rating.GENERAL).first())
        library.toggleDiscoverLike(first, sha, Rating.GENERAL)
        assertFalse(library.sticker(localId)!!.favorite)

        library.toggleDiscoverLike(first, sha, Rating.GENERAL)
        assertTrue(library.sticker(localId)!!.favorite)
        assertTrue(library.likedDiscoverIdsFlow(false).first().isEmpty(), "the local liked copy represents the Discover like")
        library.setFavorite(localId, false)
        assertFalse(library.discoverLikedFlow(first, sha, Rating.GENERAL).first())
        assertTrue(library.likedDiscoverIdsFlow(false).first().isEmpty())
    }

    @Test fun aLaterDownloadInheritsTheLikeEvenWhenItsBytesChanged() = runBlocking {
        val library = Fixture().library()
        library.toggleDiscoverLike(first, Sha256.hex(TestWebp.vp8(salt = 3)), Rating.GENERAL)
        val repaired = TestWebp.vp8(salt = 4)
        val localId = (library.addSticker(repaired, Origin.IMPORT) as AddResult.Added).id
        assertFalse(library.sticker(localId)!!.favorite)

        library.connectDiscoverLike(first, localId, Rating.GENERAL)
        assertTrue(library.sticker(localId)!!.favorite)
        assertTrue(library.likedDiscoverIdsFlow(false).first().isEmpty())
        library.setFavorite(localId, false)
        assertTrue(library.likedDiscoverIdsFlow(false).first().isEmpty())
    }

    @Test fun adultAndVaultLikesStayInTheirOwnLanes() = runBlocking {
        val library = Fixture().library()
        val bytes = TestWebp.vp8(salt = 1)
        val vaultId = (library.addSticker(bytes, Origin.IMPORT, vault = true, rating = Rating.ADULT) as AddResult.Added).id
        library.setFavorite(vaultId, true)
        val sha = Sha256.hex(bytes)
        assertFalse(library.discoverLikedFlow(first, sha, Rating.ADULT).first())
        library.toggleDiscoverLike(first, sha, Rating.ADULT)
        library.setFavorite(vaultId, false)
        assertTrue(library.likedDiscoverIdsFlow(false).first().isEmpty())
        assertEquals(listOf(first), library.likedDiscoverIdsFlow(true).first())
        assertFalse(library.sticker(vaultId)!!.favorite)
    }

    @Test fun likedIdsResolveOnlyToPublishedRowsAndRespectTheAgeGate() = runBlocking {
        val requests = mutableListOf<String?>()
        val engine = MockEngine { request ->
            assertEquals("/rest/v1/discover_stickers", request.url.encodedPath)
            assertEquals("in.($first,$second)", request.url.parameters["id"])
            requests += request.url.parameters["rating"]
            // The second sticker has been taken down. Return an adult row even for the general request to check the client too.
            respond("""[{"id":"$first","file_path":"one.webp","rating":"adult"}]""", HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val http = HttpClient(engine) { install(ContentNegotiation) { json() } }
        try {
            val search = DiscoverSearch(DiscoverClient.withHttp("https://feed.test", http))
            val ids = listOf(first, second, "invalid")
            assertTrue(search.likedStickers(ids, false).isEmpty())
            assertEquals(listOf(first), search.likedStickers(ids, true).map { it.id })
            assertEquals(listOf("eq.general", null), requests)
        } finally {
            http.close()
        }
    }
}
