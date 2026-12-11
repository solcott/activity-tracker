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
    /** The sign's look for a site of [kind]: a dive site's, for `dive` and for a kind this app doesn't know yet. */
    fun look(kind: String): PlaceSignLook =
        when (kind) {
            SiteKind.DIVE -> PlaceSignLook.Dive
            else -> PlaceSignLook.Dive
        }

    /** The word naming a site of [kind]: "Dive site", or "Place" for a kind this app doesn't know yet. */
    fun kind(kind: String): AppText =
        when (kind) {
            SiteKind.DIVE -> AppText.named("dive_site_kind")
            else -> AppText.named("site_kind_place")
        }

    /** A proposal's line naming its site [name] of [kind]: "Name for dive site Blue Hole", or "Name for place …" for an unknown kind. */
    fun proposalPlace(kind: String, name: String): AppText =
        when (kind) {
            SiteKind.DIVE -> AppText.named("post_card_dive_site", AppText.written(name))
            else -> AppText.named("post_card_site", AppText.written(name))
        }

    /** The sport whose icon marks a site of [kind]: diving for a dive site; null, no icon, for a kind this app doesn't know yet. */
    fun icon(kind: String): ActivityType? = SiteKind.sportOf(kind)?.let(::ActivityType)
}
