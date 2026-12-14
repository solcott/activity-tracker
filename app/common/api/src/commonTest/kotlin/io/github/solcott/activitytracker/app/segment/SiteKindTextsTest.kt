package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** How a site of each kind shows (sites/site-kinds): a dive site as one, a kind this app doesn't know as a plain place. */
class SiteKindTextsTest {
    @Test
    fun aDiveSiteShowsAsOne() {
        assertEquals(PlaceSignLook.Dive, SiteKindTexts.look(SiteKind.DIVE))
        assertEquals(AppText.named("dive_site_kind"), SiteKindTexts.kind(SiteKind.DIVE))
        assertEquals(
            AppText.named("post_card_dive_site", AppText.written("Blue Hole")),
            SiteKindTexts.proposalPlace(SiteKind.DIVE, "Blue Hole"),
        )
        assertEquals(ActivityType(Sport.DIVE), SiteKindTexts.icon(SiteKind.DIVE))
    }

    @Test
    fun aCragShowsAsACrag() {
        assertEquals(AppText.named("crag_site_kind"), SiteKindTexts.kind(SiteKind.CRAG))
        assertEquals(
            AppText.named("post_card_crag", AppText.written("Left Flank")),
            SiteKindTexts.proposalPlace(SiteKind.CRAG, "Left Flank"),
        )
        assertEquals(ActivityType(Sport.CLIMB), SiteKindTexts.icon(SiteKind.CRAG))
        assertEquals(PlaceSignLook.Crag, SiteKindTexts.look(SiteKind.CRAG))
    }

    /** sites/water-spots: surf and swim spots take the water look, their kind names and their sports' icons. */
    @Test
    fun waterSpotsShowAsSpots() {
        assertEquals(AppText.named("surf_site_kind"), SiteKindTexts.kind(SiteKind.SURF))
        assertEquals(AppText.named("swim_site_kind"), SiteKindTexts.kind(SiteKind.SWIM))
        assertEquals(
            AppText.named("post_card_swim_spot", AppText.written("Sparks Lake Cove")),
            SiteKindTexts.proposalPlace(SiteKind.SWIM, "Sparks Lake Cove"),
        )
        assertEquals(ActivityType(Sport.SURF), SiteKindTexts.icon(SiteKind.SURF))
        assertEquals(ActivityType(Sport.SWIM), SiteKindTexts.icon(SiteKind.SWIM))
        assertEquals(PlaceSignLook.Water, SiteKindTexts.look(SiteKind.SURF))
        assertEquals(PlaceSignLook.Water, SiteKindTexts.look(SiteKind.SWIM))
    }

    /** sites/venues: a venue takes the steel look, "Indoor venue" and no sport icon, since its sports follow its facilities. */
    @Test
    fun aVenueShowsAsAVenue() {
        assertEquals(PlaceSignLook.Venue, SiteKindTexts.look(SiteKind.VENUE))
        assertEquals(AppText.named("venue_site_kind"), SiteKindTexts.kind(SiteKind.VENUE))
        assertEquals(
            AppText.named("post_card_venue", AppText.written("Momentum Millcreek")),
            SiteKindTexts.proposalPlace(SiteKind.VENUE, "Momentum Millcreek"),
        )
        assertNull(SiteKindTexts.icon(SiteKind.VENUE))
    }

    @Test
    fun anUnknownKindShowsAsAPlainPlace() {
        assertEquals(AppText.named("site_kind_place"), SiteKindTexts.kind("hutRoof"))
        assertEquals(AppText.named("post_card_site", AppText.written("Hut")), SiteKindTexts.proposalPlace("hutRoof", "Hut"))
        assertNull(SiteKindTexts.icon("hutRoof"), "no icon rather than a diver's")
        assertEquals(PlaceSignLook.Dive, SiteKindTexts.look("hutRoof"), "the sign has no plain look yet")
    }
}
