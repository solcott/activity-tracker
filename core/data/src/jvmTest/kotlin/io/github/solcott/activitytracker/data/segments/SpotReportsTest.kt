package io.github.solcott.activitytracker.data.segments

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.FakeAthletePds
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.mention
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.FacetedText
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteReportRecord
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SpotConditionLead
import io.github.solcott.activitytracker.lexicon.app.SpotConditionTag
import io.github.solcott.activitytracker.lexicon.app.SpotConditions
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** Posting spot reports in the data layer and laying them over a spot's conditions (sites/water-spots). */
class SpotReportsTest {
    private val pds = FakeAthletePds()
    private val spot = StrongRef(AtUri.of(Did("did:plc:importer"), Nsid.FEED_SITE, "osm-node-9"), Cid("bafyspot"))
    private var now = Instant.parse("2026-12-13T08:00:00Z")
    private val clock =
        object : Clock {
            override fun now() = now
        }

    private fun view(conditions: SpotConditions?) =
        SiteView(
            uri = spot.uri,
            cid = spot.cid,
            creator = ProfileViewBasic(did = Did("did:plc:importer"), handle = Handle("importer.test")),
            kind = SiteKind.SURF,
            record =
                SiteRecord(
                    kind = SiteKind.SURF,
                    name = "Ala Moana Bowls",
                    lat = 212_870_000,
                    lng = -1_578_500_000,
                    radius = 300,
                    source = "osm",
                    license = "ODbL-1.0",
                    createdAt = Instant.parse("2026-01-01T00:00:00Z"),
                ),
            spotConditions = conditions,
        )

    private suspend fun reports(): SiteReports {
        val s = pds.session()
        return SiteReports(s.clients, OutboxWriter(s.db, s.clients, clock), OutboxProcessor(s.db, s.clients, Logger), clock, s.feed.state)
    }

    private fun stored(): List<SiteReportRecord> =
        pds.stored[pds.repo]
            .orEmpty()
            .filterKeys { it.startsWith("${Nsid.FEED_SITE_REPORT}/") }
            .values
            .map { AtJson.decodeFromJsonElement(SiteReportRecord.serializer(), it) }

    @Test
    fun aSpotReportCarriesItsWaterTemperature() = runTest {
        reports().post(spot, listOf(SiteCondition.WAIST_CHEST, SiteCondition.GLASSY), note = null, photos = emptyList(), waterTemp = 245)
        val record = stored().single()
        assertEquals(245, record.waterTemp)
        assertEquals(listOf(SiteCondition.WAIST_CHEST, SiteCondition.GLASSY), record.conditions)
    }

    @Test
    fun aTemperatureAloneIsAReportAndOneOutOfRangeIsDropped() = runTest {
        val site = reports()
        site.post(spot, emptyList(), note = null, photos = emptyList(), waterTemp = 180)
        site.post(spot, listOf(SiteCondition.CALM), note = null, photos = emptyList(), waterTemp = 900)
        assertEquals(setOf(180, null), stored().map { it.waterTemp }.toSet())
    }

    @Test
    fun aPostedReportLeadsTheGroupsItAnswersUntilTheAppViewCatchesUp() = runTest {
        val site = reports()
        val note = FacetedText("Fun peaks, @bob.test", listOf(mention(11, 20)))
        site.post(spot, listOf(SiteCondition.WAIST_CHEST, SiteCondition.ALGAE), note, photos = emptyList(), waterTemp = 245)
        assertEquals(note, stored().single().let { FacetedText(it.note!!, it.noteFacets) })
        val served =
            SpotConditions(
                groups = listOf(SpotConditionLead(group = "wind", value = SiteCondition.LIGHT, reporters = 2)),
                hazards = emptyList(),
                reporters = 2,
                photoCount = 0,
                latestAt = Instant.parse("2026-12-13T07:00:00Z"),
            )
        val shown = requireNotNull(site.applyTo(view(served)).spotConditions)
        assertEquals(listOf("size" to SiteCondition.WAIST_CHEST, "wind" to SiteCondition.LIGHT), shown.groups.map { it.group to it.value })
        assertEquals(listOf(SpotConditionTag(SiteCondition.ALGAE, reporters = 1)), shown.hazards)
        assertEquals(3, shown.reporters)
        assertEquals(245, shown.waterTemp)
        assertEquals(note, shown.latestNote?.let { FacetedText(it.note!!, it.noteFacets) })
        assertNull(view(served).cragConditions)
    }

    @Test
    fun aReportTheAppViewCountedIsNotCountedAgainWhenTheDeviceClockRunsAhead() = runTest {
        val site = reports()
        site.post(spot, listOf(SiteCondition.WAIST_CHEST), note = null, photos = emptyList())
        val served =
            SpotConditions(
                groups = listOf(SpotConditionLead(group = "size", value = SiteCondition.WAIST_CHEST, reporters = 1)),
                hazards = emptyList(),
                reporters = 1,
                photoCount = 0,
                latestAt = now - 30.seconds,
            )
        val shown = requireNotNull(site.applyTo(view(served)).spotConditions)
        assertEquals(1, shown.reporters)
        assertEquals(1, shown.groups.single().reporters)
    }

    @Test
    fun aSecondReportAfterACountedOneIsTheSameReporter() = runTest {
        val site = reports()
        site.post(spot, listOf(SiteCondition.WAIST_CHEST), note = null, photos = emptyList())
        val counted =
            SpotConditions(
                groups = listOf(SpotConditionLead(group = "size", value = SiteCondition.WAIST_CHEST, reporters = 1)),
                hazards = emptyList(),
                reporters = 1,
                photoCount = 0,
                latestAt = now,
            )
        now += 2.minutes
        site.post(spot, listOf(SiteCondition.WAIST_CHEST), note = null, photos = emptyList())
        val shown = requireNotNull(site.applyTo(view(counted)).spotConditions)
        assertEquals(1, shown.reporters)
        assertEquals(1, shown.groups.single().reporters)
    }
}
