package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityVenueStarts
import io.github.solcott.activitytracker.appview.db.SiteVenueFacilities
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.index.LIVE_STATUSES
import io.github.solcott.activitytracker.appview.index.storedSiteRecord
import io.github.solcott.activitytracker.appview.segments.venueFacilitiesOf
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityVenueView
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.SearchSites
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import io.github.solcott.activitytracker.lexicon.app.admitsAny
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.count
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

// Indoor venues (sites/venues): what the views add for them. A venue's visits are ordinary site visits from the athlete's pick, served at
// the narrowest of the activity's tier and Map like every visit; what's here is served to the athlete alone or counted under the Regulars
// rule.

/** A site row's venue details, read from its [Sites.record], only for a venue. */
internal fun venueOf(row: ResultRow): SiteVenue? =
    if (row[Sites.kind] == SiteKind.VENUE) storedSiteRecord(row[Sites.record]).venue else null

/**
 * Site search's `facilities` (sites/venues): read only when [kinds] is exactly venue, matching venues holding any of [facilities]; true
 * otherwise. Unknown facilities match nothing.
 */
internal fun venueFacilitiesFilter(kinds: List<String>, facilities: List<String>?): Op<Boolean> =
    if (kinds != listOf(SiteKind.VENUE) || facilities.isNullOrEmpty()) {
        Op.TRUE
    } else {
        Sites.uri inSubQuery
            SiteVenueFacilities.select(SiteVenueFacilities.siteUri).where {
                // Untrusted: held to the lexicon's count.
                SiteVenueFacilities.facility inList facilities.distinct().take(SearchSites.MAX_FACILITIES)
            }
    }

/** A venue's site row with the athlete's sessions there. */
internal class VenueSessions(val site: ResultRow, val sessions: Int)

/**
 * The live venues [activityRow]'s athlete has a visit at, at any tier, that admit its sport, with their counts, most first (at most 10).
 */
internal fun JdbcTransaction.yourVenues(activityRow: ResultRow, viewer: Did): List<VenueSessions> {
    val sessions = SiteVisits.activityUri.count()
    val counts =
        SiteVisits.join(Sites, JoinType.INNER, SiteVisits.siteUri, Sites.uri)
            .select(SiteVisits.siteUri, sessions)
            .where {
                (SiteVisits.authorDid eq viewer.value) and
                    (Sites.kind eq SiteKind.VENUE) and
                    (Sites.status inList LIVE_STATUSES) and
                    SitePlace.servedTo(viewer)
            }
            .groupBy(SiteVisits.siteUri)
            .associate { it[SiteVisits.siteUri] to it[sessions].toInt() }
    val facilities = venueFacilitiesOf(counts.keys)
    val admitted = counts.filterKeys {
        VenueFacility.admitsAny(facilities[it].orEmpty(), activityRow[Activities.sport], activityRow[Activities.subSport])
    }
    val rows =
        if (admitted.isEmpty()) emptyMap() else Sites.selectAll().where { Sites.uri inList admitted.keys }.associateBy { it[Sites.uri] }
    return admitted.entries
        .sortedWith(
            compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { rows[it.key]?.get(Sites.currentName) }.thenBy { it.key },
        )
        .take(MAX_YOUR_VENUES)
        .mapNotNull { (uri, count) -> rows[uri]?.let { VenueSessions(it, count) } }
}

/** The venue [activity]'s usable track starts in, while it's live and served to [viewer] (its athlete); null with none. */
internal fun JdbcTransaction.trackStartVenue(activity: String, viewer: Did): ResultRow? =
    ActivityVenueStarts.join(Sites, JoinType.INNER, ActivityVenueStarts.siteUri, Sites.uri)
        .selectAll()
        .where {
            (ActivityVenueStarts.activityUri eq activity) and
                (ActivityVenueStarts.authorDid eq viewer.value) and
                (Sites.kind eq SiteKind.VENUE) and
                (Sites.status inList LIVE_STATUSES) and
                SitePlace.servedTo(viewer)
        }
        .firstOrNull()

/** [rows] with their counts as the strip's views. */
internal fun JdbcTransaction.activityVenueViews(rows: List<VenueSessions>, avatars: AvatarUrls): List<ActivityVenueView> =
    rows.zip(siteViews(rows.map { it.site }, avatars)) { row, view -> ActivityVenueView(site = view, sessions = row.sessions) }

/**
 * [view] with which of the athlete's own sessions at its venue it is (sites/venues, `activityView.siteSession`): on getActivity
 * ([withTicks]), to the athlete alone.
 */
internal fun JdbcTransaction.withSiteSession(view: ActivityView, row: ResultRow, viewer: Did?, withTicks: Boolean): ActivityView {
    val venue = view.site?.takeIf { withTicks && it.kind == SiteKind.VENUE && viewer?.value == row[Activities.authorDid] }
    return if (venue == null || viewer == null) view else view.copy(siteSession = venueSessionOf(row, venue.uri.value, viewer))
}

/**
 * Which of [author]'s own visits to [venue] [activity] is, by start time (the activity's URI breaking a tie), 1 for their first: every one
 * of their visits there, at any tier, since it's served to them alone (`activityView.siteSession`).
 */
internal fun JdbcTransaction.venueSessionOf(activity: ResultRow, venue: String, author: Did): Int {
    val started = activity[Activities.startedAt]
    return SiteVisits.join(Activities, JoinType.INNER, SiteVisits.activityUri, Activities.uri)
        .select(SiteVisits.activityUri)
        .where {
            (SiteVisits.siteUri eq venue) and
                (SiteVisits.authorDid eq author.value) and
                ((Activities.startedAt less started) or
                    ((Activities.startedAt eq started) and (Activities.uri lessEq activity[Activities.uri])))
        }
        .count()
        .toInt()
}

/** The most venues `getActivityVenues` lists as yours: its lexicon's maxLength. */
private const val MAX_YOUR_VENUES = 10
