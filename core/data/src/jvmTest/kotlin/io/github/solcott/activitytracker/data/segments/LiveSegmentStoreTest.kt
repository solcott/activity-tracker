package io.github.solcott.activitytracker.data.segments

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.FakeAthletePds
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SearchSegments
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.SegmentViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentViewerState
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject

/** Live segments (record/live-segments): loaded by tile for a sport group, kept 7 days per account, only while matching is on. */
class LiveSegmentStoreTest {
    private val pds = FakeAthletePds()
    private var now = Instant.parse("2026-12-04T15:00:00Z")
    private val clock =
        object : Clock {
            override fun now() = now
        }
    private val here = GeoPoint(40.52, -111.83)
    private val line = SegmentGeometry.encodePolyline(listOf(GeoPoint(40.521, -111.831), GeoPoint(40.53, -111.831)))

    private fun view(rkey: String, status: String? = null, kind: String? = null, best: Long? = null) =
        SegmentView(
            AtUri.of(Did("did:plc:carol"), Nsid.FEED_SEGMENT, rkey),
            cid = Cid("bafyrei$rkey"),
            creator = ProfileViewBasic(did = Did("did:plc:carol"), handle = Handle("carol.test")),
            record =
                SegmentRecord(
                    "Climb $rkey",
                    sport = "ride",
                    line = line,
                    source = "athlete",
                    license = "CC0-1.0",
                    createdAt = Instant.parse("2026-10-01T00:00:00Z"),
                    kind = kind,
                ),
            distanceMeters = 1000,
            status = status,
            viewer =
                best?.let {
                    val uri = AtUri.of(Did("did:plc:carol"), Nsid.FEED_SEGMENT, rkey)
                    SegmentViewerState(
                        EffortView(
                            SegmentViewBasic(uri, name = "Climb $rkey", sport = "ride", distanceMeters = 1000),
                            activity = AtUri("at://did:plc:alice/a/b"),
                            startOffset = 0,
                            elapsed = it,
                            startedOn = "2026-11-01",
                        ),
                    )
                },
        )

    private fun serve(vararg views: SegmentView) {
        pds.appViewAnswers[Nsid.FEED_SEARCH_SEGMENTS] =
            AtJson.encodeToString(SearchSegments.Output.serializer(), SearchSegments.Output(views.toList(), cursor = null))
    }

    private fun matching(on: Boolean) {
        pds.stored.getOrPut(AthleteSpace.SELF) { mutableMapOf() }["${Nsid.ACTOR_SEGMENT_PREFS}/self"] =
            AtJson.encodeToJsonElement(
                    SegmentPrefsRecord.serializer(),
                    SegmentPrefsRecord(matching = on, updatedAt = Instant.parse("2026-11-01T00:00:00Z")),
                )
                .jsonObject
    }

    private suspend fun store(): LiveSegmentStore {
        val session = pds.session(clock = clock)
        val clients = session.clients
        return LiveSegmentStore(
            session.db,
            clients,
            SegmentRepository(clients),
            SegmentPrefsRepository(clients, clock, session.selfRecords),
            clock,
            Logger,
        )
    }

    private fun searches() = pds.appViewAsked.count { it.contains(Nsid.FEED_SEARCH_SEGMENTS) }

    @Test
    fun loadsTheGroupsMatchableSegmentsWithTheAthletesBest() = runTest {
        matching(true)
        serve(
            view("1", best = 403),
            view("2", status = SegmentStatus.PROPOSED),
            view("3", status = SegmentStatus.ARCHIVED),
            view("4", status = SegmentStatus.DUPLICATE),
            view("5", kind = SegmentKind.LIFT),
        )
        val segments = store().near(here, "ride")
        assertEquals(listOf("Climb 1" to 403, "Climb 2" to null), segments.map { it.name to it.bestSeconds })
        assertEquals(30.0, segments.first().target.corridorM)
        assertTrue(pds.appViewAsked.all { "sport=ride" in it }, "the sport group only")
        assertEquals(LiveSegmentStore.tilesAround(here).size, searches(), "a search per tile")
    }

    /** A lap track is matched by the AppView alone, never live (segments/lap-tracks, record/live-segments). */
    @Test
    fun aRunningTrackNearbyIsLeftOut() = runTest {
        matching(true)
        serve(view("1"), view("track", kind = SegmentKind.TRACK))
        assertEquals(listOf("Climb 1"), store().near(here, "ride").map { it.name })
    }

    @Test
    fun theTilesCoverAKilometreAround() {
        val tiles = LiveSegmentStore.tilesAround(GeoPoint(40.52, -111.83))
        assertEquals(1, tiles.size, "well inside one tile")
        assertEquals(2, LiveSegmentStore.tilesAround(GeoPoint(40.5495, -111.83)).size, "near its north edge")
        assertEquals(4, LiveSegmentStore.tilesAround(GeoPoint(40.5495, -111.8005)).size, "near a corner")
    }

    @Test
    fun nearTheAntimeridianTheTileAcrossIsLoaded() = runTest {
        matching(true)
        serve()
        store().near(GeoPoint(-17.82, 179.995), "ride")
        assertEquals(2, searches())
        assertTrue(pds.appViewAsked.any { "minLng=-1800000000" in it && "maxLng=-1799500000" in it }, "the tile east of 180°")
        assertTrue(pds.appViewAsked.none { "maxLng=1800500000" in it }, "no box runs past 180°")
    }

    @Test
    fun aTileIsLoadedAgainOnlyAfterADay() = runTest {
        matching(true)
        serve(view("1"))
        val store = store()
        store.near(here, "ride")
        now += 23.hours
        store.near(here, "ride")
        assertEquals(1, searches())
        now += 2.hours
        serve(view("1", best = 390))
        assertEquals(listOf(390), store.near(here, "ride").map { it.bestSeconds })
        assertEquals(2, searches())
    }

    @Test
    fun withoutAConnectionWhatWasKeptIsUsedForSevenDays() = runTest {
        matching(true)
        serve(view("1"))
        val store = store()
        store.near(here, "ride")
        pds.appViewAnswers.clear()
        now += 3.days
        assertEquals(listOf("Climb 1"), store.near(here, "ride").map { it.name })
        now += 5.days
        assertEquals(emptyList(), store.near(here, "ride"), "8 days on, nothing is kept")
    }

    @Test
    fun anotherAccountReadsNoneOfThem() = runTest {
        matching(true)
        serve(view("1"))
        val alice = pds.session(clock = clock)
        LiveSegmentStore(
                alice.db,
                alice.clients,
                SegmentRepository(alice.clients),
                SegmentPrefsRepository(alice.clients, clock, alice.selfRecords),
                clock,
                Logger,
            )
            .near(here, "ride")
        val bob = FakeAthletePds(Did("did:plc:bob"))
        bob.stored.getOrPut(AthleteSpace.SELF) { mutableMapOf() }["${Nsid.ACTOR_SEGMENT_PREFS}/self"] =
            pds.stored.getValue(AthleteSpace.SELF).getValue("${Nsid.ACTOR_SEGMENT_PREFS}/self")
        val bobSession = bob.session(clock = clock)
        // Bob's store on Alice's database, offline: Alice's rows aren't his.
        val onAlicesDb =
            LiveSegmentStore(
                alice.db,
                bobSession.clients,
                SegmentRepository(bobSession.clients),
                SegmentPrefsRepository(bobSession.clients, clock, bobSession.selfRecords),
                clock,
                Logger,
            )
        assertEquals(emptyList(), onAlicesDb.near(here, "ride"))
    }

    @Test
    fun nothingWhileMatchingIsOff() = runTest {
        matching(false)
        serve(view("1"))
        assertEquals(emptyList(), store().near(here, "ride"))
        assertEquals(0, searches())
    }

    @Test
    fun theChoiceAsLastReadHoldsOffline() = runTest {
        matching(true)
        serve(view("1"))
        val session = pds.session(clock = clock)
        val clients = session.clients
        LiveSegmentStore(
                session.db,
                clients,
                SegmentRepository(clients),
                SegmentPrefsRepository(clients, clock, session.selfRecords),
                clock,
                Logger,
            )
            .near(here, "ride")
        pds.offline = true
        // A new session on the same device can't read the setting.
        val later =
            LiveSegmentStore(
                session.db,
                clients,
                SegmentRepository(clients),
                SegmentPrefsRepository(clients, clock, session.selfRecords),
                clock,
                Logger,
            )
        assertEquals(listOf("Climb 1"), later.near(here, "ride").map { it.name })
        LiveSegmentStore.signedOut(session.db, clients.did)
        assertEquals(false, later.matchingOn(), "signing out forgets it")
    }
}
