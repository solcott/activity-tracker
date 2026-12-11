package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.DiveSiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** `move-sites` (sites/site-moves): the importer's dive sites become sites of kind dive under the same keys, once. */
class MoveSitesTest {
    private val fake = FakeServices()
    private val clients = Clients(fake.http, fake.settings)

    /** Records in the fake repo, by collection and rkey. */
    private val repo = mutableMapOf<Pair<String, String>, JsonObject>()

    private fun diveSite(rkey: String, name: String) {
        repo[Nsid.FEED_DIVE_SITE to rkey] =
            AtJson.encodeToJsonElement(
                    DiveSiteRecord.serializer(),
                    DiveSiteRecord(
                        name,
                        lat = 274_000_000,
                        lng = 340_000_000,
                        radius = 150,
                        source = "osm",
                        license = "ODbL-1.0",
                        createdAt = Instant.parse("2026-10-21T12:00:00Z"),
                        attribution = "© OpenStreetMap contributors",
                    ),
                )
                .jsonObject
    }

    private fun services() {
        fake.on("com.atproto.repo.listRecords") { call ->
            val records =
                repo
                    .filterKeys { it.first == call.params["collection"] }
                    .entries
                    .joinToString(",") { (key, value) ->
                        """{"uri":"at://${FakeServices.DID}/${key.first}/${key.second}","cid":"bafy${key.second}","value":$value}"""
                    }
            json("""{"records":[$records]}""")
        }
        fake.serveRepo(repo)
    }

    @Test
    fun eachDiveSiteBecomesASiteUnderItsKeyInOneCommit() = runTest {
        services()
        diveSite("osm-node-1", "SS Thistlegorm")
        diveSite("osm-way-2", "Shark Reef")
        val result = moveSites(clients)
        assertNull(result.stoppedBy)
        assertEquals(listOf("osm-node-1", "osm-way-2"), result.moved)
        assertEquals(
            listOf(
                listOf(
                    Triple("create", Nsid.FEED_SITE, "osm-node-1"),
                    Triple("delete", Nsid.FEED_DIVE_SITE, "osm-node-1"),
                    Triple("create", Nsid.FEED_SITE, "osm-way-2"),
                    Triple("delete", Nsid.FEED_DIVE_SITE, "osm-way-2"),
                ),
            ),
            fake.commits(),
            "the create first, each beside its delete",
        )
        assertEquals(setOf(Nsid.FEED_SITE), repo.keys.map { it.first }.toSet())
        val moved = AtJson.decodeFromJsonElement(SiteRecord.serializer(), repo.getValue(Nsid.FEED_SITE to "osm-node-1"))
        assertEquals(SiteKind.DIVE, moved.kind)
        assertEquals("SS Thistlegorm", moved.name)
        assertEquals("© OpenStreetMap contributors", moved.attribution, "every field kept")
    }

    @Test
    fun aSecondRunMovesNothing() = runTest {
        services()
        diveSite("osm-node-1", "SS Thistlegorm")
        diveSite("osm-way-2", "Shark Reef")
        moveSites(clients)
        val written = repo.toMap()
        val again = moveSites(clients)
        assertEquals(emptyList(), again.moved)
        assertEquals(2, again.alreadySites, "every site reported as already moved")
        assertEquals(1, fake.commits().size)
        assertEquals(written, repo)
    }

    @Test
    fun aKeyAlreadyHoldingASiteOnlyDeletesTheDiveSite() = runTest {
        services()
        diveSite("osm-node-1", "SS Thistlegorm")
        val site = AtJson.parseToJsonElement("""{"name":"Already"}""").jsonObject
        repo[Nsid.FEED_SITE to "osm-node-1"] = site
        val result = moveSites(clients)
        assertEquals(listOf("osm-node-1"), result.skipped)
        assertEquals(emptyList(), result.moved)
        assertEquals(listOf(listOf(Triple("delete", Nsid.FEED_DIVE_SITE, "osm-node-1"))), fake.commits())
        assertEquals(mapOf((Nsid.FEED_SITE to "osm-node-1") to site), repo.toMap(), "the site left as it is")
    }

    @Test
    fun moveSitesTakesNoArguments() {
        assertEquals(Command.MoveSites, parse(listOf("move-sites")))
        assertNull(parse(listOf("move-sites", "x")))
    }
}
