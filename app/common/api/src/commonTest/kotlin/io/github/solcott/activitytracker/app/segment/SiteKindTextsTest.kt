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
    fun anUnknownKindShowsAsAPlainPlace() {
        assertEquals(AppText.named("site_kind_place"), SiteKindTexts.kind("summit"))
        assertEquals(AppText.named("post_card_site", AppText.written("Crag")), SiteKindTexts.proposalPlace("summit", "Crag"))
        assertNull(SiteKindTexts.icon("summit"), "no icon rather than a diver's")
        assertEquals(PlaceSignLook.Dive, SiteKindTexts.look("summit"), "the sign has no plain look yet")
    }
}
