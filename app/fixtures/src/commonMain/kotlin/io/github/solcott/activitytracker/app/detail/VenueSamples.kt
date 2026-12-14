package io.github.solcott.activitytracker.app.detail

import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.fakeActivity
import io.github.solcott.activitytracker.app.fixtures.fakeActivityRecord
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import kotlinx.collections.immutable.persistentListOf

/** A pool swim at an indoor venue, for the activity page's Venue card and story line (sites/venues). */
object VenueSamples {
    /** A pool swim with no track. */
    val poolSwim: ActivityView
        get() =
            fakeActivity(
                "3kswim",
                record = fakeActivityRecord(Sport.SWIM, "Morning laps", distance = 2_500, polyline = null).copy(subSport = SubSport.POOL),
            )

    /** Northwest Aquatics, a pool and an ice rink, as a session's venue visit names it (`activityView.site`, sites/venues). */
    val venueVisited: SiteViewBasic
        get() =
            SiteViewBasic(
                AtUri("at://did:plc:importer/${Nsid.FEED_SITE}/3kvenuenw"),
                kind = SiteKind.VENUE,
                name = "Northwest Aquatics",
                status = "active",
                venue = SiteVenue(facilities = listOf(VenueFacility.POOL, VenueFacility.ICE_RINK)),
            )
}

/**
 * The activity page's Venue card (sites/venues), kept beside [ActivityDetailSamples.variants], which includes them: the owner's swim with
 * its session number, someone else's without, and the same swim with Map narrower than the viewer, with no card.
 */
internal val ActivityDetailSamples.venueVariants: Map<String, ActivityDetailState>
    get() {
        val visited = VenueSamples.poolSwim.copy(site = VenueSamples.venueVisited)
        // A pool swim has no track: no map, segments or partners.
        val swimPage = page.copy(activity = visited, route = null, segments = persistentListOf(), partners = persistentListOf())
        fun state(page: ActivityDetailPage) = ActivityDetailState(ContentStates.loaded(page), eventSink = {})
        return mapOf(
            // Morning laps at Northwest Aquatics, the owner's 14th session there: the Venue card with "14th" trailing.
            "venueOwn" to state(swimPage.copy(activity = visited.copy(siteSession = 14), viewerDid = Fixed.ALICE, isOwn = true)),
            // Someone else's laps there: the Venue card with no session number.
            "venueOther" to state(swimPage),
            // The same swim with its Map narrower than the viewer may see: no venue visit, so no Venue card.
            "venueHidden" to state(swimPage.copy(activity = VenueSamples.poolSwim)),
        )
    }
