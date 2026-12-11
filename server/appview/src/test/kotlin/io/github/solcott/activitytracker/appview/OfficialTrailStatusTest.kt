package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.SegmentCandidateViews
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.OfficialFeatureStatus
import io.github.solcott.activitytracker.appview.db.OfficialStatusDatasets
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.RecordFeatures
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CheckSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

/** Official trail status on segment and path views (segments/official-trail-status). */
class OfficialTrailStatusTest : SegmentTestBase() {
    private val draper = "us-ut-draper"
    private val interval = 15.minutes

    /** Ann's: 5 km north from the origin. */
    private val anns = listOf(0.0 to 0.0, 0.0 to 5000.0)

    private fun features(vararg keys: String) = keys.joinToString(",", "[", "]") { "\"$draper:$it\"" }

    /** An importer segment along [path] lying along Draper's [keys]. */
    private fun importerSegment(
        rkey: String,
        vararg keys: String,
        path: List<Pair<Double, Double>> = listOf(0.0 to 1000.0, 0.0 to 2200.0),
    ) =
        commit(
            importer,
            Nsid.FEED_SEGMENT,
            rkey,
            segmentJson(path = path).replace(""""source":"athlete"""", """"source":"osm","features":${features(*keys)}"""),
        )

    /** Draper's dataset, last read [readAgo] ago, set by [org] when given (clubs/organization-accounts). */
    private fun dataset(readAgo: kotlin.time.Duration? = 1.minutes, source: String = "Draper City", org: String? = null) = runBlocking {
        val now = Clock.System.now().toEpochMilliseconds()
        db.tx {
            OfficialStatusDatasets.upsert {
                it[id] = draper
                it[setBy] = source
                it[orgDid] = org
                it[intervalMs] = interval.inWholeMilliseconds
                it[nextDueAt] = now
                it[lastSuccessAt] = readAgo?.let { ago -> now - ago.inWholeMilliseconds }
            }
        }
    }

    private fun state(key: String, state: String, since: Instant? = null) = runBlocking {
        db.tx {
            OfficialFeatureStatus.upsert {
                it[datasetId] = draper
                it[featureKey] = key
                it[OfficialFeatureStatus.state] = state
                it[OfficialFeatureStatus.since] = since?.toEpochMilliseconds()
                it[seenAt] = Clock.System.now().toEpochMilliseconds()
            }
        }
    }

    private suspend fun io.ktor.client.HttpClient.statusOf(rkey: String, viewer: String? = alice, did: String = importer) =
        xrpcOk(GetSegment.method, mapOf("uri" to segmentUri(rkey, did)), viewer).segment.officialStatus

    @Test
    fun oneClosedStretchClosesTheSegmentForEveryViewer() = testApplication {
        application { appView(config, db, verifier) }
        dataset()
        state("TC_5", "open")
        state("TC_7", "closed", since = Instant.parse("2026-11-28T15:15:00Z"))
        importerSegment("osm-1", "TC_5", "TC_7")
        val status = assertNotNull(client.statusOf("osm-1"))
        assertEquals(OfficialTrailState.CLOSED, status.state)
        assertEquals(Instant.parse("2026-11-28T15:15:00Z"), status.since)
        assertEquals("Draper City", status.source)
        assertEquals(status, client.statusOf("osm-1", viewer = null), "signed out sees the same")
        assertEquals(status, client.statusOf("osm-1", viewer = bob))
    }

    @Test
    fun aStatusNamesItsOrganizationOnlyWhileItVerifies() = testApplication {
        application { appView(config, db, verifier) }
        val city = "did:plc:drapercity"
        dataset(org = city)
        state("TC_7", "closed")
        importerSegment("osm-1", "TC_7")
        assertNull(client.statusOf("osm-1")?.org, "an account that declared nothing is named nowhere")
        runBlocking {
            db.tx {
                Actors.insert {
                    it[did] = city
                    it[handle] = "draper.ut.us"
                    it[indexedAt] = 0
                }
                Organizations.insert {
                    it[did] = city
                    it[kind] = OrganizationKind.LAND_MANAGER
                    it[createdAt] = 0
                    it[indexedAt] = 0
                }
            }
        }
        val status = assertNotNull(client.statusOf("osm-1"))
        assertEquals(OfficialTrailState.CLOSED, status.state)
        assertEquals("draper.ut.us", status.org?.domain?.value)
        runBlocking { db.tx { Actors.update({ Actors.did eq city }) { it[handle] = "handle.invalid" } } }
        assertNull(client.statusOf("osm-1")?.org, "a failing domain lends it nothing")
        assertEquals(OfficialTrailState.CLOSED, client.statusOf("osm-1")?.state, "the status itself stands")
    }

    @Test
    fun openOnlyWhenEveryStretchIsOpen() = testApplication {
        application { appView(config, db, verifier) }
        dataset()
        state("TC_5", "open", since = Instant.parse("2026-11-28T10:00:00Z"))
        state("TC_6", "open")
        state("TC_8", "unknown")
        importerSegment("osm-1", "TC_5", "TC_6")
        importerSegment("osm-2", "TC_5", "TC_8")
        importerSegment("osm-3", "TC_5", "TC_99")
        val open = assertNotNull(client.statusOf("osm-1"))
        assertEquals(OfficialTrailState.OPEN, open.state)
        assertEquals(Instant.parse("2026-11-28T10:00:00Z"), open.since, "the latest known start; an unknown one is older")
        assertNull(client.statusOf("osm-2"), "not city maintained is never shown")
        assertNull(client.statusOf("osm-3"), "a feature never polled is unknown")
    }

    @Test
    fun aClosuresStartIsItsEarliestAndUnknownWhenOnePredatesPolling() = testApplication {
        application { appView(config, db, verifier) }
        dataset()
        state("TC_5", "closed", since = Instant.parse("2026-11-28T14:00:00Z"))
        state("TC_7", "closed", since = Instant.parse("2026-11-28T15:15:00Z"))
        state("TC_9", "closed")
        importerSegment("osm-1", "TC_5", "TC_7")
        importerSegment("osm-2", "TC_5", "TC_9")
        assertEquals(Instant.parse("2026-11-28T14:00:00Z"), client.statusOf("osm-1")?.since)
        assertEquals(OfficialTrailState.CLOSED, client.statusOf("osm-2")?.state)
        assertNull(client.statusOf("osm-2")?.since)
    }

    @Test
    fun aStaleFeedShowsNoStatusUntilReadAgain() = testApplication {
        application { appView(config, db, verifier) }
        state("TC_7", "closed")
        importerSegment("osm-1", "TC_7")
        dataset(readAgo = 50.minutes)
        assertNull(client.statusOf("osm-1"), "three intervals unread")
        dataset(readAgo = null)
        assertNull(client.statusOf("osm-1"), "never read")
        dataset(readAgo = 1.minutes)
        assertEquals(OfficialTrailState.CLOSED, client.statusOf("osm-1")?.state, "back from the next read")
    }

    @Test
    fun anAthletesSegmentNamingFeaturesHasNoStatus() = testApplication {
        application { appView(config, db, verifier) }
        dataset()
        state("TC_7", "closed")
        commit(
            alice,
            Nsid.FEED_SEGMENT,
            "3ka",
            segmentJson(path = listOf(0.0 to 1000.0, 0.0 to 2200.0))
                .replace(""""license"""", """"features":${features("TC_7")},"license""""),
        )
        assertNull(client.statusOf("3ka", did = alice))
        assertEquals(emptyList(), featuresOf(segmentUri("3ka")))
    }

    @Test
    fun featuresFollowTheRecord() = testApplication {
        application { appView(config, db, verifier) }
        importerSegment("osm-1", "TC_5", "TC_7")
        assertEquals(listOf("$draper:TC_5", "$draper:TC_7"), featuresOf(segmentUri("osm-1", importer)))
        importerSegment("osm-1", "TC_7")
        assertEquals(listOf("$draper:TC_7"), featuresOf(segmentUri("osm-1", importer)), "replaced on update")
        commit(importer, Nsid.FEED_SEGMENT, "osm-1", null)
        assertEquals(emptyList(), featuresOf(segmentUri("osm-1", importer)), "dropped with the record")
    }

    @Test
    fun pathsAndTheirRowsCarryIt() = testApplication {
        application { appView(config, db, verifier) }
        dataset()
        state("TC_5", "open")
        state("TC_7", "closed", since = Instant.parse("2026-11-28T15:15:00Z"))
        val pathJson =
            """{"name":"Oak Vista Trail","kind":"trail","lines":["${lineOf(anns)}"],"source":"osm","license":"ODbL-1.0",""" +
                """"features":${features("TC_5", "TC_7")},"createdAt":"2026-10-01T00:00:00Z"}"""
        commit(importer, Nsid.FEED_PATH, "oak", pathJson)
        importerSegment("osm-open", "TC_5", path = listOf(0.0 to 500.0, 0.0 to 1500.0))
        importerSegment("osm-closed", "TC_7", path = listOf(0.0 to 2000.0, 0.0 to 3500.0))
        val pathUri = "at://$importer/${Nsid.FEED_PATH}/oak"
        val path = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri), carol).path
        assertEquals(OfficialTrailState.CLOSED, path.officialStatus?.state)
        val rows = client.xrpcOk(GetPathConditions.method, mapOf("path" to pathUri), carol).segments
        assertEquals(listOf(segmentUri("osm-closed", importer)), rows.map { it.segment.value }, "only the closed one, unreported")
        assertEquals(0, rows.single().conditions.riders)
        assertEquals("Draper City", rows.single().officialStatus?.source)
    }

    @Test
    fun stagedCandidatesKeepTheirFeatures() = testApplication {
        application { appView(config, db, verifier) }
        stage(candidate("c-1").copy(features = listOf("$draper:TC_7", "not a feature", "$draper:TC_7")))
        val checked = runBlocking {
            SegmentCandidateViews(db, Did(importer), indexer.segmentJobs)
                .check(Did(importer), CheckSegmentCandidates.Input("us-vermont", ids = listOf("c-1")))
                .candidates
                .single()
        }
        assertEquals(listOf("$draper:TC_7"), checked.candidate?.features, "cleaned and kept as staged")
    }

    private fun featuresOf(uri: String): List<String> = runBlocking {
        db.tx {
            RecordFeatures.selectAll()
                .where { RecordFeatures.uri eq uri }
                .sortedBy { it[RecordFeatures.sortIndex] }
                .map { it[RecordFeatures.feature] }
        }
    }
}
