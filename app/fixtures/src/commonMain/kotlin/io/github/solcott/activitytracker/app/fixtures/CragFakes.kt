package io.github.solcott.activitytracker.app.fixtures

import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.AspectRatio
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.CragConditionTag
import io.github.solcott.activitytracker.lexicon.app.CragConditions
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteClimbing
import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteReportView
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewerState
import io.github.solcott.activitytracker.lexicon.app.SiteVisitCounts
import io.github.solcott.activitytracker.lexicon.app.boundsOf
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/** Left Flank's climbing as OSM tags it (sites/crags): sport and trad, 142 routes from 5.10a to 5.13d on sandstone, in Red River Gorge. */
fun fakeCragClimbing(
    styles: List<String> = listOf(ClimbingStyle.SPORT, ClimbingStyle.TRAD),
    routes: Int? = 142,
    gradeMin: String? = "5.10a",
    gradeMax: String? = "5.13d",
    area: String? = "Red River Gorge",
): SiteClimbing =
    SiteClimbing(
        styles = styles,
        routes = routes,
        gradeSystem = "yds_class".takeIf { gradeMin != null },
        gradeMin = gradeMin,
        gradeMax = gradeMax,
        rock = "sandstone",
        area = area,
    )

/** A crag's record (sites/crags): Left Flank, imported from OpenStreetMap. */
fun fakeCragRecord(name: String = "Left Flank", climbing: SiteClimbing? = fakeCragClimbing()): SiteRecord =
    SiteRecord(
        kind = SiteKind.CRAG,
        name = name,
        lat = 378_350_000,
        lng = -836_650_000,
        radius = SiteKind.boundsOf(SiteKind.CRAG).default,
        source = SegmentSource.OSM,
        license = "ODbL-1.0",
        climbing = climbing,
        createdAt = Fixed.CREATED_AT,
    )

/** An active crag the viewer climbed at last week, so they may report, with its counts under the Regulars rule. */
fun fakeCrag(
    rkey: String = "3kcrag1",
    record: SiteRecord = fakeCragRecord(),
    conditions: CragConditions? = fakeCragConditions(),
    canReport: Boolean = true,
): SiteView =
    fakeDiveSite(rkey = rkey, record = record, viewer = SiteViewerState(canReport = canReport))
        .copy(visitCounts = SiteVisitCounts(visits = 2_418, thisYear = 380, athletes = 611), cragConditions = conditions)

/** Seeping after rain: three climbers this week, Seeping leading, Damp from two, Bob's note, and three photos of the wet streaks. */
fun fakeCragConditions(): CragConditions {
    val bob = fakeProfileBasic(Fixed.BOB)
    val photos =
        List(3) { index ->
            ActivityMediaView.Image(
                "https://appview.example/img/media/did:plc:bob/bafkreiseep$index",
                aspectRatio = AspectRatio(1, height = 1),
            )
        }
    return CragConditions(
        climbers = 3,
        tags = listOf(CragConditionTag(SiteCondition.DAMP, climbers = 2)),
        photoCount = photos.size,
        lead = SiteCondition.SEEPING,
        leadClimbers = 3,
        latestAt = Fixed.NOW - 1.days,
        latestNote =
            SiteReportView(
                uri = Fixed.uri(bob.did, Nsid.FEED_SITE_REPORT, "3kseep"),
                cid = Fixed.cid("3kseep"),
                site = Fixed.uri(fakeProfileBasic().did, Nsid.FEED_SITE, "3kcrag1"),
                author = bob,
                conditions = listOf(SiteCondition.SEEPING),
                images = photos,
                indexedAt = Fixed.NOW - 1.days,
                current = true,
                note = "Black streaks still wet on the overhang. The slab routes were fine by noon.",
            ),
        photos = photos,
    )
}

/** Nothing reported in the last 14 days: the last report, three weeks ago, said Dry. */
fun fakeCragConditionsStale(): CragConditions =
    CragConditions(
        climbers = 0,
        tags = emptyList(),
        photoCount = 0,
        lastReportAt = Fixed.NOW - 21.days - 3.hours,
        lastReportTags = listOf(SiteCondition.DRY),
    )
