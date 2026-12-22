package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.sitesAmong
import io.github.solcott.activitytracker.appview.db.SegmentJobFailures
import io.github.solcott.activitytracker.appview.db.SegmentNameProposals
import io.github.solcott.activitytracker.appview.db.SiteCreations
import io.github.solcott.activitytracker.appview.db.SiteMoves
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CheckSite
import io.github.solcott.activitytracker.lexicon.app.CheckSites
import io.github.solcott.activitytracker.lexicon.app.DiveSitePosition
import io.github.solcott.activitytracker.lexicon.app.DiveType
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetDiveSite
import io.github.solcott.activitytracker.lexicon.app.GetDiveSiteConditions
import io.github.solcott.activitytracker.lexicon.app.GetDiveSiteDives
import io.github.solcott.activitytracker.lexicon.app.GetDiveSiteRegulars
import io.github.solcott.activitytracker.lexicon.app.GetSite
import io.github.solcott.activitytracker.lexicon.app.GetSiteConditions
import io.github.solcott.activitytracker.lexicon.app.GetSiteRegulars
import io.github.solcott.activitytracker.lexicon.app.GetSiteVisits
import io.github.solcott.activitytracker.lexicon.app.SearchSiteNames
import io.github.solcott.activitytracker.lexicon.app.SearchSites
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteAccess
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.withLocation
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/** Sites with kinds (sites/site-kinds) and dive sites moved to `feed.site` (sites/site-moves). */
class SiteKindsTest : SiteTestBase() {
    private fun newSiteUri(rkey: String, did: String = alice) = "at://$did/${Nsid.FEED_SITE}/$rkey"

    /** [siteJson] as a `feed.site` of [kind]. */
    private fun kindJson(kind: String = SiteKind.DIVE, east: Double = 0.0, radius: Int = 100, name: String = "Blue Hole") =
        siteJson(east = east, radius = radius, name = name).replaceFirst("{", """{"kind":"$kind",""")

    private fun newSite(rkey: String, kind: String = SiteKind.DIVE, east: Double = 0.0, radius: Int = 100, did: String = alice) =
        commit(did, Nsid.FEED_SITE, rkey, kindJson(kind, east, radius))

    private fun row(uri: String) = runBlocking { db.tx { Sites.selectAll().where { Sites.uri eq uri }.firstOrNull() } }

    private fun moves() = runBlocking { db.tx { SiteMoves.selectAll().associate { it[SiteMoves.oldUri] to it[SiteMoves.newUri] } } }

    private fun deleteAccount(did: String) = runBlocking {
        indexer.handle(
            JetstreamEvent.Account(did, "2026-10-15T12:00:00.000000Z", account = JetstreamEvent.Account.Body(did, false, "deleted")),
        )
    }

    private fun creations() = runBlocking { db.tx { SiteCreations.selectAll().count() } }

    /** A site of a kind a newer AppView knows, written straight to the table at the origin: this one knows only dive, summit and pass. */
    private fun spotSite() {
        runBlocking {
            db.tx {
                Sites.insert {
                    it[uri] = newSiteUri("3kz", bob)
                    it[cid] = "bafyz"
                    it[authorDid] = bob
                    it[name] = "Crag"
                    it[currentName] = "Crag"
                    it[record] = kindJson("spot")
                    val p = at(0.0, 0.0)
                    it[latE7] = (p.lat * 1e7).roundToInt()
                    it[lngE7] = (p.lng * 1e7).roundToInt()
                    it[radiusM] = 100
                    it[dataSource] = "athlete"
                    it[license] = "CC0-1.0"
                    it[status] = SegmentStatus.ACTIVE
                    it[firstIndexedAt] = 0
                    it[indexedAt] = 0
                    it[kind] = "spot"
                    it[collection] = Nsid.FEED_SITE
                }
            }
        }
    }

    // Kinds

    @Test
    fun aSiteOfAKnownKindIsIndexedWithItsKindAndCollection() {
        newSite("3ks")
        val row = row(newSiteUri("3ks"))!!
        assertEquals(SiteKind.DIVE, row[Sites.kind])
        assertEquals(Nsid.FEED_SITE, row[Sites.collection])
        assertEquals(SegmentStatus.PROPOSED, row[Sites.status])
        site("3kt", east = 5000.0)
        assertEquals(SiteKind.DIVE, row(siteUri("3kt"))!![Sites.kind], "a dive site not yet moved is a site of kind dive")
        assertEquals(Nsid.FEED_DIVE_SITE, row(siteUri("3kt"))!![Sites.collection])
    }

    @Test
    fun aCaveSitesTypeAndAccessAreServedInItsRecord() = testApplication {
        application { appView(config, db, verifier) }
        val longOperator = "x".repeat(SiteAccess.MAX_OPERATOR_GRAPHEMES + 1)
        commit(
            alice,
            Nsid.FEED_SITE,
            "3kc",
            kindJson(name = "Devil's Eye")
                .replaceFirst(
                    "{",
                    """{"diveType":"cave","access":{"fee":true,"operator":"  Ginnie Springs Outdoors "},""",
                ),
        )
        commit(alice, Nsid.FEED_SITE, "3kd", kindJson(east = 5000.0).replaceFirst("{", """{"access":{"operator":"$longOperator"},"""))
        val cave = client.xrpcOk(GetSite.method, mapOf("uri" to newSiteUri("3kc"))).site.record
        assertEquals(DiveType.CAVE, cave.diveType)
        assertEquals(SiteAccess(fee = true, operator = "Ginnie Springs Outdoors"), cave.access)
        val tooLong = client.xrpcOk(GetSite.method, mapOf("uri" to newSiteUri("3kd"))).site.record
        assertNull(tooLong.access, "an over-long operator is dropped, and nothing else was left")
    }

    /** sites/site-records: a community geo within the radius of the integer centre is served; a far or unreadable one is ignored. */
    @Test
    fun aSitesLocationIsServedOnlyWithinItsRadiusOfTheCentre() = testApplication {
        application { appView(config, db, verifier) }
        fun withLocation(rkey: String, east: Double, latitude: (String) -> String) {
            val json = kindJson(east = east)
            val record = AtJson.decodeFromString(SiteRecord.serializer(), json).withLocation()
            val location = record.location!!.copy(latitude = latitude(record.location!!.latitude))
            commit(alice, Nsid.FEED_SITE, rkey, AtJson.encodeToString(SiteRecord.serializer(), record.copy(location = location)))
        }
        withLocation("3ka", east = 0.0) { it }
        // 0.0005 degrees of latitude is about 56 m, within the 100 m radius; 0.002 is about 222 m, outside it.
        withLocation("3kb", east = 5000.0) { (it.toBigDecimal() + "0.0005".toBigDecimal()).toPlainString() }
        withLocation("3kc", east = 10000.0) { (it.toBigDecimal() + "0.002".toBigDecimal()).toPlainString() }
        withLocation("3kd", east = 15000.0) { "north" }
        suspend fun location(rkey: String) = client.xrpcOk(GetSite.method, mapOf("uri" to newSiteUri(rkey))).site.record.location
        assertEquals("Blue Hole", location("3ka")?.name, "its own centre")
        assertNotNull(location("3kb"), "a little off, inside the radius")
        assertNull(location("3kc"), "farther than the radius: ignored, the site still indexed")
        assertNull(location("3kd"), "not degrees: ignored")
        newSite("3ke", east = 20000.0)
        assertNull(location("3ke"), "an older site has none, and is served as before")
    }

    @Test
    fun aSiteOfAnUnknownKindOrOutsideItsKindsRadiusIsNotIndexed() {
        newSite("3ks", kind = "spot")
        newSite("3kt", radius = 10)
        newSite("3ku", radius = 2000)
        listOf("3ks", "3kt", "3ku").forEach { assertNull(row(newSiteUri(it)), it) }
    }

    @Test
    fun aNeighbourOfAnotherKindIsNoDuplicate() {
        spotSite()
        newSite("3ks", east = 20.0)
        assertEquals(SegmentStatus.PROPOSED, row(newSiteUri("3ks"))!![Sites.status], "only a live site of the same kind duplicates")
        newSite("3kt", east = 30.0, did = carol)
        assertEquals(newSiteUri("3ks"), row(newSiteUri("3kt", carol))!![Sites.duplicateOf])
    }

    @Test
    fun searchFiltersByKind() = testApplication {
        application { appView(config, db, verifier) }
        newSite("3ks")
        runBlocking { db.tx { Sites.update({ Sites.uri eq newSiteUri("3ks") }) { it[status] = SegmentStatus.ACTIVE } } }
        val low = at(-1000.0, -1000.0)
        val high = at(1000.0, 1000.0)
        val box =
            mapOf(
                "minLat" to "${(low.lat * 1e7).roundToInt()}",
                "minLng" to "${(low.lng * 1e7).roundToInt()}",
                "maxLat" to "${(high.lat * 1e7).roundToInt()}",
                "maxLng" to "${(high.lng * 1e7).roundToInt()}",
            )
        fun found(kinds: String?) = runBlocking {
            client.xrpcOk(SearchSites.method, box + listOfNotNull(kinds?.let { "kinds" to it })).sites.map { it.uri.value }
        }
        assertEquals(listOf(newSiteUri("3ks")), found(null), "every known kind")
        assertEquals(listOf(newSiteUri("3ks")), found(SiteKind.DIVE))
        assertEquals(emptyList(), found("spot"), "a kind it doesn't know")
    }

    @Test
    fun theSiteQueriesAnswerForEveryKind() = testApplication {
        application { appView(config.copy(segmentImporter = Did(importer)), db, verifier) }
        newSite("3ks")
        setSiteStatus(newSiteUri("3ks"), SegmentStatus.ACTIVE)
        diveAt("3ka")
        match()
        val uri = newSiteUri("3ks")
        assertEquals(listOf(uri), client.xrpcOk(SearchSiteNames.method, mapOf("q" to "blue")).sites.map { it.uri.value })
        assertEquals(emptyList(), client.xrpcOk(SearchSiteNames.method, mapOf("q" to "blue", "kinds" to "spot")).sites)
        assertEquals(1, client.xrpcOk(GetSiteConditions.method, mapOf("site" to uri)).conditions?.dives)
        val board = client.xrpcOk(GetSiteRegulars.method, mapOf("site" to uri))
        assertEquals(listOf(alice), board.entries.map { it.athlete.did.value })
        val p = at(20.0, 0.0)
        val (_, checked) =
            client.procedure(
                Nsid.FEED_CHECK_SITE,
                CheckSite.Input.serializer(),
                CheckSite.Input(kind = SiteKind.DIVE, lat = (p.lat * 1e7).roundToInt(), lng = (p.lng * 1e7).roundToInt()),
                CheckSite.Output.serializer(),
                bob,
            )
        assertEquals(listOf(uri), checked?.duplicates?.map { it.uri.value })
        val (unknown, _) =
            client.procedure(
                Nsid.FEED_CHECK_SITE,
                CheckSite.Input.serializer(),
                CheckSite.Input(kind = "spot", lat = 0, lng = 0),
                CheckSite.Output.serializer(),
                bob,
            )
        assertEquals(HttpStatusCode.BadRequest, unknown.status, "a kind it doesn't know")
        val (_, imported) =
            client.procedure(
                Nsid.IMPORTER_CHECK_SITES,
                CheckSites.Input.serializer(),
                CheckSites.Input(
                    kind = SiteKind.DIVE,
                    sites = listOf(DiveSitePosition("osm-node-1", lat = (p.lat * 1e7).roundToInt(), lng = (p.lng * 1e7).roundToInt())),
                ),
                CheckSites.Output.serializer(),
                importer,
            )
        assertEquals(listOf(uri), imported?.sites?.single()?.duplicates?.map { it.value })
    }

    @Test
    fun theDiveNamedQueriesRefuseASiteOfAnotherKind() = testApplication {
        application { appView(config, db, verifier) }
        spotSite()
        val summit = mapOf("site" to newSiteUri("3kz", bob))
        assertEquals("NotFound", client.xrpcError(GetDiveSiteDives.method, summit))
        assertEquals("NotFound", client.xrpcError(GetDiveSiteRegulars.method, summit))
        assertEquals("NotFound", client.xrpcError(GetDiveSiteConditions.method, summit))
        assertEquals("NotFound", client.xrpcError(GetDiveSite.method, mapOf("uri" to newSiteUri("3kz", bob))))
    }

    // Moves

    @Test
    fun aFeedSiteAtADiveSitesRkeyMovesItWithItsVisitsAndNames() {
        site("3ks")
        diveAt("3ka")
        match()
        setSiteStatus(siteUri("3ks"), SegmentStatus.ACTIVE)
        runBlocking {
            db.tx {
                SegmentNameProposals.insert {
                    it[uri] = "at://$bob/${Nsid.FEED_SEGMENT_NAME_PROPOSAL}/3kp"
                    it[cid] = "bafyp"
                    it[segmentUri] = siteUri("3ks")
                    it[proposerDid] = bob
                    it[name] = "Shark Alley"
                    it[state] = "open"
                    it[openedAt] = 0
                }
            }
        }
        val created = creations()
        newSite("3ks")
        assertNull(row(siteUri("3ks")), "the old URI's row moved")
        val moved = row(newSiteUri("3ks"))!!
        assertEquals(SegmentStatus.ACTIVE, moved[Sites.status], "the move keeps its status")
        assertEquals(Nsid.FEED_SITE, moved[Sites.collection])
        assertEquals(mapOf(siteUri("3ks") to newSiteUri("3ks")), moves())
        assertEquals(created, creations(), "a move isn't a new site")
        assertEquals(listOf(newSiteUri("3ks")), visits().map { it.site })
        val proposalSubject = runBlocking { db.tx { SegmentNameProposals.selectAll().single()[SegmentNameProposals.segmentUri] } }
        assertEquals(newSiteUri("3ks"), proposalSubject)

        // The move's second half: deleting the old record removes nothing, and rewriting it is dropped.
        commit(alice, Nsid.FEED_DIVE_SITE, "3ks", null)
        assertEquals(SegmentStatus.ACTIVE, row(newSiteUri("3ks"))!![Sites.status])
        assertEquals(1, visits().size)
        site("3ks")
        assertNull(row(siteUri("3ks")), "a moved dive site isn't indexed again")
    }

    @Test
    fun aMoveRekeysTheJobsThatGaveUpOnTheSite() {
        site("3ks")
        runBlocking {
            db.tx {
                SegmentJobFailures.insert {
                    it[kind] = "site"
                    it[subjectUri] = siteUri("3ks")
                    it[attempts] = 5
                    it[lastError] = "IllegalStateException"
                    it[firstFailedAt] = 0
                    it[failedAt] = 0
                }
            }
        }
        newSite("3ks")
        val failed = runBlocking { db.tx { SegmentJobFailures.selectAll().map { it[SegmentJobFailures.subjectUri] } } }
        assertEquals(listOf(newSiteUri("3ks")), failed)
    }

    @Test
    fun anOldUriResolvesToTheMovedSiteEverywhere() = testApplication {
        application { appView(config, db, verifier) }
        site("3ks")
        diveAt("3ka")
        match()
        newSite("3ks")
        commit(alice, Nsid.FEED_DIVE_SITE, "3ks", null)
        val old = mapOf("uri" to siteUri("3ks"))
        assertEquals(newSiteUri("3ks"), client.xrpcOk(GetSite.method, old).site.uri.value)
        val diveView = client.xrpcOk(GetDiveSite.method, old).site
        assertEquals(newSiteUri("3ks"), diveView.uri.value, "released apps get the site under its new URI")
        assertEquals("Blue Hole", diveView.record.name)
        val visits = client.xrpcOk(GetSiteVisits.method, mapOf("site" to siteUri("3ks"))).visits
        assertEquals(listOf(activityUri("3ka")), visits.map { it.uri.value })
        val dives = client.xrpcOk(GetDiveSiteDives.method, mapOf("site" to siteUri("3ks"))).dives
        assertEquals(listOf(activityUri("3ka")), dives.map { it.uri.value })
        val activity = client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3ka"))).activity
        assertEquals(newSiteUri("3ks"), activity.site?.uri?.value)
        assertEquals(newSiteUri("3ks"), activity.diveSite?.uri?.value, "still named for released apps")
    }

    @Test
    fun aMoveThatResizesKeepsItsStatusAndRecomputesItsVisits() {
        site("3ks", radius = 100)
        diveAt("3ka", east = 120.0)
        match()
        assertEquals(emptyList(), visits(), "outside 100 m")
        setSiteStatus(siteUri("3ks"), SegmentStatus.ACTIVE)
        newSite("3ks", radius = 150)
        match()
        assertEquals(SegmentStatus.ACTIVE, row(newSiteUri("3ks"))!![Sites.status])
        assertEquals(listOf(newSiteUri("3ks")), visits().map { it.site }, "inside 150 m once its visits are matched again")
    }

    @Test
    fun aProposalNamingTheOldUriCountsForTheMovedSite() {
        site("3ks")
        repeat(6) { diveAt("3ka$it", startedAt = "2026-08-0${it + 1}T09:00:00Z") }
        match()
        setSiteStatus(siteUri("3ks"), SegmentStatus.ACTIVE)
        newSite("3ks")
        commit(
            alice,
            Nsid.FEED_SEGMENT_NAME_PROPOSAL,
            "3kp",
            """{"segment":"${siteUri("3ks")}","name":"Shark Alley","createdAt":"2026-10-28T00:00:00Z"}""",
        )
        val subject = runBlocking { db.tx { SegmentNameProposals.selectAll().single()[SegmentNameProposals.segmentUri] } }
        assertEquals(newSiteUri("3ks"), subject)
    }

    @Test
    fun anEmbedOfTheOldUriShowsTheMovedSite() {
        site("3ks")
        newSite("3ks")
        val found = runBlocking { db.tx { sitesAmong(listOf(siteUri("3ks")), null) } }
        assertEquals(newSiteUri("3ks"), found[siteUri("3ks")]?.uri?.value, "keyed by the URI the embed names")
        assertEquals(SiteKind.DIVE, found[siteUri("3ks")]?.kind)
    }

    @Test
    fun deletingTheAccountDropsItsMoves() {
        site("3ks")
        newSite("3ks")
        assertEquals(1, moves().size)
        deleteAccount(alice)
        assertEquals(emptyMap(), moves())
    }
}
