package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.CheckSites
import io.github.solcott.activitytracker.lexicon.app.DiveSitePosition
import io.github.solcott.activitytracker.lexicon.app.GetSiteVisits
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteViewerState
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** `feed.site`, its views and queries as `AtJson` writes and reads them (sites/site-kinds). */
class SiteSerializationTest {
    private val alice = Did("did:plc:alice")
    private val siteUri = AtUri.of(alice, Nsid.FEED_SITE, "3l2abcdefgh22")

    private fun record(derivedFrom: StrongRef? = null) =
        SiteRecord(
            kind = SiteKind.DIVE,
            name = "Blue Hole",
            lat = 284_000_000,
            lng = 345_000_000,
            radius = 100,
            source = SegmentSource.ATHLETE,
            license = "CC0-1.0",
            createdAt = Instant.parse("2026-10-15T12:00:00Z"),
            derivedFrom = derivedFrom,
        )

    @Test
    fun recordRoundTripsWithItsTypeAndKind() {
        val withSource = record(StrongRef(AtUri.of(alice, Nsid.FEED_ACTIVITY, "3l2abcdefgh33"), Cid("bafyactivity")))
        val json = AtJson.encodeToJsonElement(SiteRecord.serializer(), withSource).jsonObject
        assertEquals(Nsid.FEED_SITE, json["\$type"]?.jsonPrimitive?.content)
        assertEquals(SiteKind.DIVE, json["kind"]?.jsonPrimitive?.content)
        assertEquals(withSource, AtJson.decodeFromJsonElement(SiteRecord.serializer(), json))
    }

    @Test
    fun recordKeepsAnUnknownKindAndIgnoresUnknownFields() {
        val json = AtJson.encodeToJsonElement(SiteRecord.serializer(), record()).jsonObject
        assertFalse("derivedFrom" in json)
        assertFalse("attribution" in json)
        val decoded =
            AtJson.decodeFromString(
                SiteRecord.serializer(),
                """{"${'$'}type":"${Nsid.FEED_SITE}","kind":"summit","name":"Peak","lat":1,"lng":2,"radius":1000,"source":"osm",""" +
                    """"license":"ODbL-1.0","createdAt":"2026-10-15T12:00:00Z","later":true}""",
            )
        assertEquals("summit", decoded.kind)
        assertEquals(1000, decoded.radius)
        assertNull(decoded.derivedFrom)
    }

    @Test
    fun viewsCarryTheKindAndFallBackToTheOriginalName() {
        val view =
            SiteView(
                uri = siteUri,
                cid = Cid("bafysite"),
                creator = ProfileViewBasic(did = alice, handle = Handle("alice.test")),
                kind = SiteKind.DIVE,
                record = record(),
                status = SegmentStatus.PROPOSED,
                viewer = SiteViewerState(canVoteOnNames = true),
            )
        val decoded = AtJson.decodeFromJsonElement(SiteView.serializer(), AtJson.encodeToJsonElement(SiteView.serializer(), view))
        assertEquals(view, decoded)
        assertEquals("Blue Hole", decoded.currentName)
        assertEquals("Shark Alley", decoded.copy(name = "Shark Alley").currentName)
        val basic = SiteViewBasic(siteUri, kind = SiteKind.DIVE, name = "Blue Hole", status = SegmentStatus.ACTIVE)
        assertEquals(basic, AtJson.decodeFromString(SiteViewBasic.serializer(), AtJson.encodeToString(SiteViewBasic.serializer(), basic)))
    }

    @Test
    fun visitsAndImporterChecksRoundTrip() {
        val visits = GetSiteVisits.Output(visits = emptyList(), cursor = "c")
        assertEquals(
            visits,
            AtJson.decodeFromString(GetSiteVisits.Output.serializer(), AtJson.encodeToString(GetSiteVisits.Output.serializer(), visits)),
        )
        val input = CheckSites.Input(kind = SiteKind.DIVE, sites = listOf(DiveSitePosition("osm-node-1", lat = 1, lng = 2)))
        assertEquals(
            input,
            AtJson.decodeFromString(CheckSites.Input.serializer(), AtJson.encodeToString(CheckSites.Input.serializer(), input)),
        )
    }
}
