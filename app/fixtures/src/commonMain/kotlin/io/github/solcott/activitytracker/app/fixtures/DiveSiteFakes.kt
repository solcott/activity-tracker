// Builders take every field a test may change, each with a default, so a test names only what it cares about.
@file:Suppress("LongParameterList")

package io.github.solcott.activitytracker.app.fixtures

import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.DiveSiteConditions
import io.github.solcott.activitytracker.lexicon.app.DiveSiteMonth
import io.github.solcott.activitytracker.lexicon.app.DiveType
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteAccess
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteReach
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteRegularEntry
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteViewerState
import io.github.solcott.activitytracker.lexicon.app.SiteViewerVisits
import io.github.solcott.activitytracker.lexicon.app.SiteVisitCounts
import io.github.solcott.activitytracker.lexicon.app.boundsOf
import io.github.solcott.activitytracker.lexicon.app.currentName

fun fakeDiveSiteRecord(
    name: String = "Blue Hole",
    lat: Int = 274_920_000,
    lng: Int = 343_850_000,
    radius: Int = SiteKind.boundsOf(SiteKind.DIVE).default,
    source: String = SegmentSource.ATHLETE,
    license: String = "CC0-1.0",
    diveType: String? = null,
    access: SiteAccess? = null,
): SiteRecord =
    SiteRecord(
        kind = SiteKind.DIVE,
        name = name,
        lat = lat,
        lng = lng,
        radius = radius,
        source = source,
        license = license,
        createdAt = Fixed.CREATED_AT,
        diveType = diveType,
        access = access,
    )

/** Devil's Eye, an imported cave with no access tags (cave-dive-sites). */
fun fakeCaveSite(): SiteView =
    fakeDiveSite(
        rkey = "osm-node-501",
        record =
            fakeDiveSiteRecord(
                "Devil's Eye",
                lat = 298_354_000,
                lng = -827_000_000,
                radius = 100,
                source = SegmentSource.OSM,
                license = "ODbL-1.0",
                diveType = DiveType.CAVE,
            ),
    )

/** Blue Grotto, an imported cavern in a paid spring park: an entry fee, customers only, and its operator (cave-dive-sites). */
fun fakeCavernSite(): SiteView =
    fakeDiveSite(
        rkey = "osm-node-502",
        record =
            fakeDiveSiteRecord(
                "Blue Grotto",
                lat = 294_400_000,
                lng = -825_500_000,
                radius = 100,
                source = SegmentSource.OSM,
                license = "ODbL-1.0",
                diveType = DiveType.CAVERN,
                access = SiteAccess(fee = true, permit = true, operator = "Blue Grotto Dive Resort"),
            ),
    )

fun fakeDiveSite(
    rkey: String = "3ksite1",
    creator: ProfileViewBasic = fakeProfileBasic(),
    record: SiteRecord = fakeDiveSiteRecord(),
    status: String? = null,
    name: String? = null,
    viewer: SiteViewerState? = SiteViewerState(),
): SiteView =
    SiteView(
        uri = Fixed.uri(creator.did, Nsid.FEED_SITE, rkey),
        cid = Fixed.cid(rkey),
        creator = creator,
        kind = record.kind,
        record = record,
        status = status,
        name = name,
        viewer = viewer,
    )

fun fakeDiveSiteBasic(site: SiteView = fakeDiveSite()): SiteViewBasic =
    SiteViewBasic(site.uri, kind = site.kind, name = site.currentName, status = site.status)

fun fakeRegularEntry(rank: Int = 1, athlete: ProfileViewBasic = fakeProfileBasic(), visits: Int = 12): SiteRegularEntry =
    SiteRegularEntry(rank, athlete = athlete, visits = visits, reachedOn = "2026-05-20")

/**
 * Conditions over 42 dives in two months, the latest on Aug 28, 2026: 24 to 29 °C, 25 m visibility, 18 m median and 31 m greatest depth.
 */
fun fakeDiveSiteConditions(): DiveSiteConditions =
    DiveSiteConditions(
        dives = 42,
        minTemperature = 240,
        medianTemperature = 265,
        maxTemperature = 290,
        medianVisibility = 2_500,
        medianMaxDepth = 1_800,
        maxDepth = 3_100,
        months =
            listOf(
                DiveSiteMonth(month = 5, dives = 20, medianTemperature = 250, medianVisibility = 2_000),
                DiveSiteMonth(month = 8, dives = 22, medianTemperature = 280, medianVisibility = 3_000),
            ),
        latestOn = "2026-08-28",
    )

/** A summit's record (sites/summits): Kings Peak, imported from GNIS by the agency, at [elevation] metres. */
fun fakeSummitRecord(
    name: String = "Kings Peak",
    kind: String = SiteKind.SUMMIT,
    elevation: Int? = 4_123,
    lat: Int = 407_763_000,
    lng: Int = KINGS_PEAK_LNG,
): SiteRecord =
    SiteRecord(
        kind = kind,
        name = name,
        lat = lat,
        lng = lng,
        radius = SiteKind.boundsOf(kind).default,
        source = SegmentSource.AGENCY,
        license = "CC0-1.0",
        elevation = elevation,
        createdAt = Fixed.CREATED_AT,
    )

/**
 * A summit the viewer has reached [visits] times, the first in June 2025 and their first this year in June 2026, with its counts under the
 * Regulars rule; [kind] makes it a pass.
 */
fun fakeSummit(
    rkey: String = "3ksummit1",
    record: SiteRecord = fakeSummitRecord(),
    visits: Int = 3,
    counts: SiteVisitCounts? = SiteVisitCounts(visits = 1_284, thisYear = 212, athletes = 486),
): SiteView =
    fakeDiveSite(
            rkey = rkey,
            record = record,
            viewer =
                SiteViewerState(
                    visits =
                        visits
                            .takeIf { it > 0 }
                            ?.let {
                                SiteViewerVisits(
                                    count = it,
                                    firstOn = "2025-06-14",
                                    latestOn = "2026-08-02",
                                    firstThisYearOn = "2026-06-22",
                                )
                            },
                ),
        )
        .copy(visitCounts = counts)

/** [site] reached [reachedAfter] seconds into an activity, at its record's elevation. */
fun fakeSiteReach(site: SiteView = fakeSummit(), reachedAfter: Int = 6_720): SiteReach =
    SiteReach(site = fakeDiveSiteBasic(site), reachedAfter = reachedAfter, elevation = site.record.elevation)

/** Kings Peak's longitude, in degrees times 10^7. */
private const val KINGS_PEAK_LNG = -1_103_729_000
