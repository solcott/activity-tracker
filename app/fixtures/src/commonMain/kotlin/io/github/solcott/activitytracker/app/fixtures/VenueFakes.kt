package io.github.solcott.activitytracker.app.fixtures

import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteVisitCounts
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import io.github.solcott.activitytracker.lexicon.app.VenueSport
import io.github.solcott.activitytracker.lexicon.app.boundsOf

/** A climbing gym's facilities as OSM tags them (sites/venues): roped walls and bouldering. */
fun fakeGymVenue(): SiteVenue = SiteVenue(facilities = listOf(VenueFacility.CLIMBING, VenueFacility.BOULDERING))

/** A recreation centre's facilities: a 50 m pool, an ice rink and an indoor track. */
fun fakeRecCentreVenue(): SiteVenue =
    SiteVenue(facilities = listOf(VenueFacility.POOL, VenueFacility.ICE_RINK, VenueFacility.INDOOR_TRACK), poolLength = 5_000)

/** An indoor venue's record (sites/venues): Momentum Millcreek, a climbing gym imported from OSM, unless [venue] says otherwise. */
fun fakeVenueRecord(name: String = "Momentum Millcreek", venue: SiteVenue = fakeGymVenue()): SiteRecord =
    SiteRecord(
        kind = SiteKind.VENUE,
        name = name,
        lat = 406_870_000,
        lng = -1_118_250_000,
        radius = SiteKind.boundsOf(SiteKind.VENUE).default,
        source = SegmentSource.OSM,
        license = "ODbL-1.0",
        venue = venue,
        createdAt = Fixed.CREATED_AT,
    )

/**
 * An active venue the viewer has had [visits] sessions at, with its counts under the Regulars rule and [sports] as Sports here lists them
 * (sites/venues).
 */
fun fakeVenue(
    rkey: String = "3kvenue1",
    record: SiteRecord = fakeVenueRecord(),
    visits: Int = 14,
    counts: SiteVisitCounts? = SiteVisitCounts(visits = 6_240, thisYear = 1_910, athletes = 1_128),
    sports: List<VenueSport> = listOf(VenueSport(sport = Sport.CLIMB, visits = 6_240)),
): SiteView = fakeSummit(rkey, record, visits, counts).copy(venueSports = sports)

/** Millcreek Rec Center: swims, skates, hockey and indoor runs, so Sports here takes a menu for the choice. */
fun fakeRecCentre(visits: Int = 9): SiteView =
    fakeVenue(
        rkey = "3kvenue2",
        record = fakeVenueRecord("Millcreek Rec Center", fakeRecCentreVenue()),
        visits = visits,
        counts = SiteVisitCounts(visits = 5_320, thisYear = 1_402, athletes = 2_011),
        sports =
            listOf(
                VenueSport(sport = Sport.SWIM, visits = 3_880),
                VenueSport(sport = Sport.ICE_SKATE, visits = 720),
                VenueSport(sport = Sport.ICE_HOCKEY, visits = 410),
                VenueSport(sport = Sport.RUN, visits = 260),
                VenueSport(sport = Sport.CURLING, visits = 50),
            ),
    )
