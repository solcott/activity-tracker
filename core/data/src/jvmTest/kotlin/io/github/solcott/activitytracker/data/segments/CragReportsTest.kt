package io.github.solcott.activitytracker.data.segments

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.FakeAthletePds
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.CragConditions
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** Laying the athlete's crag reports over a crag's conditions until the AppView counts them (sites/crags). */
class CragReportsTest {
    private val pds = FakeAthletePds()
    private val crag = StrongRef(AtUri.of(Did("did:plc:importer"), Nsid.FEED_SITE, "osm-node-7"), Cid("bafycrag"))
    private var now = Instant.parse("2026-12-13T08:00:00Z")
    private val clock =
        object : Clock {
            override fun now() = now
        }

    private fun view(conditions: CragConditions?) =
        SiteView(
            uri = crag.uri,
            cid = crag.cid,
            creator = ProfileViewBasic(did = Did("did:plc:importer"), handle = Handle("importer.test")),
            kind = SiteKind.CRAG,
            record =
                SiteRecord(
                    kind = SiteKind.CRAG,
                    name = "Pine Creek",
                    lat = 373_600_000,
                    lng = -1_186_500_000,
                    radius = 300,
                    source = "osm",
                    license = "ODbL-1.0",
                    createdAt = Instant.parse("2026-01-01T00:00:00Z"),
                ),
            cragConditions = conditions,
        )

    private fun dry(latestAt: Instant) =
        CragConditions(climbers = 1, lead = SiteCondition.DRY, leadClimbers = 1, tags = emptyList(), photoCount = 0, latestAt = latestAt)

    private suspend fun reports(): SiteReports {
        val s = pds.session()
        return SiteReports(s.clients, OutboxWriter(s.db, s.clients, clock), OutboxProcessor(s.db, s.clients, Logger), clock, s.feed.state)
    }

    @Test
    fun anUncountedReportAddsTheClimber() = runTest {
        val site = reports()
        site.post(crag, listOf(SiteCondition.DRY), note = null, photos = emptyList())
        val shown = requireNotNull(site.applyTo(view(dry(now - 60.minutes))).cragConditions)
        assertEquals(2, shown.climbers)
        assertEquals(2, shown.leadClimbers)
    }

    @Test
    fun aReportTheAppViewCountedIsNotCountedAgainWhenTheDeviceClockRunsAhead() = runTest {
        val site = reports()
        site.post(crag, listOf(SiteCondition.DRY), note = null, photos = emptyList())
        val shown = requireNotNull(site.applyTo(view(dry(now - 30.seconds))).cragConditions)
        assertEquals(1, shown.climbers)
        assertEquals(1, shown.leadClimbers)
    }

    @Test
    fun aDeletedReportsPhotosLeaveTheStripUntilItsRefused() = runTest {
        val site = reports()
        val mine = AtUri.of(Did("did:plc:alice"), Nsid.FEED_SITE_REPORT, "a1")
        val strip = listOf("alice/bafymine1", "alice/bafymine2", "maya/bafymaya").map { ActivityMediaView.Image("https://cdn.test/$it") }
        val served = view(dry(now).copy(photos = strip, photoCount = 3))

        // Listed while the photos were still held on the device, under other URLs than the AppView's.
        site.delete(mine, crag.uri, listOf("held:/bafymine1", "held:/bafymine2"))
        assertEquals(strip.takeLast(1), site.applyTo(served).cragConditions?.photos)

        site.discarded(mine)
        assertEquals(strip, site.applyTo(served).cragConditions?.photos)
    }

    @Test
    fun aSecondReportAfterACountedOneIsTheSameClimber() = runTest {
        val site = reports()
        site.post(crag, listOf(SiteCondition.DRY), note = null, photos = emptyList())
        val counted = dry(now)
        now += 2.minutes
        site.post(crag, listOf(SiteCondition.DRY), note = null, photos = emptyList())
        val shown = requireNotNull(site.applyTo(view(counted)).cragConditions)
        assertEquals(1, shown.climbers)
        assertEquals(1, shown.leadClimbers)
    }
}
