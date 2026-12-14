package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.sportOf

/**
 * How the apps show a site of each kind (sites/site-kinds, dev/shared-display-text): its sign's look, the word naming its kind, and the
 * icon and line marking it on a post card. A kind this app doesn't know yet shows as a plain place, but for the sign, which has no plain
 * look and keeps a dive site's.
 */
object SiteKindTexts {
    /**
     * The sign's look for a site of [kind]: granite for a summit or pass, a dive site's for `dive` and for a kind this app doesn't know.
     */
    fun look(kind: String): PlaceSignLook =
        when (kind) {
            SiteKind.SUMMIT -> PlaceSignLook.Summit
            SiteKind.PASS -> PlaceSignLook.Pass
            SiteKind.CRAG -> PlaceSignLook.Crag
            SiteKind.SURF,
            SiteKind.SWIM -> PlaceSignLook.Water
            SiteKind.VENUE -> PlaceSignLook.Venue
            else -> PlaceSignLook.Dive
        }

    /** The word naming a site of [kind]: "Dive site", "Summit", "Pass", or "Place" for a kind this app doesn't know yet. */
    fun kind(kind: String): AppText =
        when (kind) {
            SiteKind.DIVE -> AppText.named("dive_site_kind")
            SiteKind.SUMMIT -> AppText.named("summit_site_kind")
            SiteKind.PASS -> AppText.named("pass_site_kind")
            SiteKind.CRAG -> AppText.named("crag_site_kind")
            SiteKind.SURF -> AppText.named("surf_site_kind")
            SiteKind.SWIM -> AppText.named("swim_site_kind")
            SiteKind.VENUE -> VenueTexts.kicker
            else -> AppText.named("site_kind_place")
        }

    /** A proposal's line naming its site [name] of [kind]: "Name for dive site Blue Hole", "Name for summit …", or "Name for place …". */
    fun proposalPlace(kind: String, name: String): AppText =
        when (kind) {
            SiteKind.DIVE -> AppText.named("post_card_dive_site", AppText.written(name))
            SiteKind.SUMMIT -> AppText.named("post_card_summit", AppText.written(name))
            SiteKind.PASS -> AppText.named("post_card_pass", AppText.written(name))
            SiteKind.CRAG -> AppText.named("post_card_crag", AppText.written(name))
            SiteKind.SURF -> AppText.named("post_card_surf_spot", AppText.written(name))
            SiteKind.SWIM -> AppText.named("post_card_swim_spot", AppText.written(name))
            SiteKind.VENUE -> AppText.named("post_card_venue", AppText.written(name))
            else -> AppText.named("post_card_site", AppText.written(name))
        }

    /** The sport whose icon marks a site of [kind]: diving for a dive site; null, no icon, for a kind this app doesn't know yet. */
    fun icon(kind: String): ActivityType? = SiteKind.sportOf(kind)?.let(::ActivityType)
}
