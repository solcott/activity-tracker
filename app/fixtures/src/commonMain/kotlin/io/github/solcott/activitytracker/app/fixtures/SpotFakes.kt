package io.github.solcott.activitytracker.app.fixtures

import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.OfficialStatus
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteConditionGroup
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteReportView
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewerState
import io.github.solcott.activitytracker.lexicon.app.SiteVisitCounts
import io.github.solcott.activitytracker.lexicon.app.SiteWater
import io.github.solcott.activitytracker.lexicon.app.SpotConditionLead
import io.github.solcott.activitytracker.lexicon.app.SpotConditionTag
import io.github.solcott.activitytracker.lexicon.app.SpotConditions
import io.github.solcott.activitytracker.lexicon.app.SurfBreak
import io.github.solcott.activitytracker.lexicon.app.WaterBody
import io.github.solcott.activitytracker.lexicon.app.WaterSport
import io.github.solcott.activitytracker.lexicon.app.boundsOf
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** Ala Moana Bowls' water as OSM tags it (sites/water-spots): a reef break that kiters use too, in the sea. */
fun fakeSurfWater(
    sports: List<String> = listOf(WaterSport.SURF, WaterSport.KITE),
    surfBreak: String? = SurfBreak.REEF,
    water: String? = WaterBody.SEA,
): SiteWater = SiteWater(sports = sports, `break` = surfBreak, water = water)

/** A spot's record (sites/water-spots): Ala Moana Bowls, a surf spot imported from OpenStreetMap. */
fun fakeSpotRecord(
    name: String = "Ala Moana Bowls",
    kind: String = SiteKind.SURF,
    water: SiteWater? = fakeSurfWater(),
): SiteRecord =
    SiteRecord(
        kind = kind,
        name = name,
        lat = 212_880_000,
        lng = -1_578_520_000,
        radius = SiteKind.boundsOf(kind).default,
        source = SegmentSource.OSM,
        license = "ODbL-1.0",
        water = water,
        createdAt = Fixed.CREATED_AT,
    )

/** An active spot the viewer surfed this morning, so they may report, with its counts under the Regulars rule. */
fun fakeSpot(
    rkey: String = "3kspot1",
    record: SiteRecord = fakeSpotRecord(),
    conditions: SpotConditions? = fakeSurfConditions(),
    canReport: Boolean = true,
    counts: SiteVisitCounts = SiteVisitCounts(visits = 1_184, thisYear = 212, athletes = 341),
): SiteView =
    fakeDiveSite(rkey = rkey, record = record, viewer = SiteViewerState(canReport = canReport))
        .copy(visitCounts = counts, spotConditions = conditions)

/** Waist to chest and clean this morning: three surfers, a light wind from two, 16° water from two, and Bob's note. */
fun fakeSurfConditions(): SpotConditions {
    val bob = fakeProfileBasic(Fixed.BOB)
    return SpotConditions(
        groups =
            listOf(
                SpotConditionLead(SiteConditionGroup.SIZE.token, value = SiteCondition.WAIST_CHEST, reporters = 3),
                SpotConditionLead(SiteConditionGroup.SURFACE.token, value = SiteCondition.CLEAN, reporters = 3),
                SpotConditionLead(SiteConditionGroup.WIND.token, value = SiteCondition.LIGHT, reporters = 2),
            ),
        hazards = emptyList(),
        reporters = 3,
        photoCount = 0,
        waterTemp = 160,
        waterTempCount = 2,
        latestAt = Fixed.NOW - 40.minutes,
        latestNote =
            SiteReportView(
                uri = Fixed.uri(bob.did, Nsid.FEED_SITE_REPORT, "3kbowls"),
                cid = Fixed.cid("3kbowls"),
                site = Fixed.uri(fakeProfileBasic().did, Nsid.FEED_SITE, "3kspot1"),
                author = bob,
                conditions = listOf(SiteCondition.WAIST_CHEST, SiteCondition.CLEAN),
                images = emptyList(),
                indexedAt = Fixed.NOW - 40.minutes,
                current = true,
                note = "Long lefts on the sets, a bit crowded by nine.",
                waterTemp = 160,
            ),
    )
}

/** Sparks Lake Cove, a swim spot in a lake (sites/water-spots). */
fun fakeSwimSpot(conditions: SpotConditions? = fakeSwimConditions(), officialStatus: OfficialStatus? = null): SiteView =
    fakeSpot(
            "3kswim1",
            fakeSpotRecord("Sparks Lake Cove", SiteKind.SWIM, SiteWater(water = WaterBody.LAKE)),
            conditions = conditions,
            counts = SiteVisitCounts(visits = 486, thisYear = 0, athletes = 133),
        )
        .copy(officialStatus = officialStatus)

/** Calm and 19° from four swimmers in the last two hours, with Algae from two and Jellyfish from one. */
fun fakeSwimConditions(): SpotConditions =
    SpotConditions(
        groups = listOf(SpotConditionLead(SiteConditionGroup.SURFACE.token, value = SiteCondition.CALM, reporters = 4)),
        hazards = listOf(SpotConditionTag(SiteCondition.ALGAE, reporters = 2), SpotConditionTag(SiteCondition.JELLYFISH, reporters = 1)),
        reporters = 4,
        photoCount = 0,
        waterTemp = 190,
        waterTempCount = 4,
        latestAt = Fixed.NOW - 2.hours,
    )

/** The state health authority's algae advisory on the lake since nine days ago. */
fun fakeAlgaeAdvisory(): OfficialStatus =
    OfficialStatus(
        OfficialTrailState.ADVISORY,
        checkedAt = Fixed.NOW - 20.minutes,
        source = "Oregon Health Authority",
        since = Fixed.NOW - 9.days,
        reason = "Algae bloom",
    )

/** Nothing reported in the last few hours: the last report, yesterday, said Clean. */
fun fakeSpotConditionsStale(): SpotConditions =
    SpotConditions(
        groups = emptyList(),
        hazards = emptyList(),
        reporters = 0,
        photoCount = 0,
        lastReportAt = Fixed.NOW - 1.days - 3.hours,
        lastReportTags = listOf(SiteCondition.CLEAN),
    )
