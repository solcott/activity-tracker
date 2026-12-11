// Builders take every field a test may change, each with a default, so a test names only what it cares about.
@file:Suppress("LongParameterList")

package io.github.solcott.activitytracker.app.fixtures

import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.DiveSiteConditions
import io.github.solcott.activitytracker.lexicon.app.DiveSiteMonth
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteRegularEntry
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteViewerState
import io.github.solcott.activitytracker.lexicon.app.boundsOf
import io.github.solcott.activitytracker.lexicon.app.currentName

fun fakeDiveSiteRecord(
    name: String = "Blue Hole",
    lat: Int = 274_920_000,
    lng: Int = 343_850_000,
    radius: Int = SiteKind.boundsOf(SiteKind.DIVE).default,
    source: String = SegmentSource.ATHLETE,
    license: String = "CC0-1.0",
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
