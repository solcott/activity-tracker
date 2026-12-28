package io.github.solcott.activitytracker.app.edit

import io.github.solcott.activitytracker.app.record.TickRow
import io.github.solcott.activitytracker.data.activity.CragChange
import io.github.solcott.activitytracker.data.activity.VenueChange
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord

/** The crag pick this activity has stored, None as a pick of null; null when it has none. */
internal fun ActivityView.storedCrag(): CragChange? = effectiveRecord().crag?.let { CragChange(it.site?.value) }

/** The venue pick this activity has stored, None as a pick of null; null when it has none. */
internal fun ActivityView.storedVenue(): VenueChange? = effectiveRecord().venue?.let { VenueChange(it.site?.value) }

/**
 * [shown]'s ticks as saved, each with its route as `getActivity` serves it; a tick whose route isn't served (not indexed yet) is kept, not
 * listed.
 */
internal fun storedTicks(shown: ActivityView): List<TickRow> {
    val views = shown.ticks.orEmpty()
    return shown.effectiveRecord().ticks.orEmpty().map { tick ->
        val view = views.firstOrNull { it.tick == tick } ?: views.firstOrNull { it.tick.route.uri == tick.route.uri }
        if (view != null) TickRow(tick, view.route) else TickRow(tick, unlistedRoute(tick.route.uri), listed = false)
    }
}

/** A stand-in for a route the AppView hasn't indexed: only its URI is known. */
private fun unlistedRoute(uri: AtUri): RouteViewBasic =
    RouteViewBasic(uri = uri, crag = SiteViewBasic(uri = uri, kind = SiteKind.CRAG, name = ""), name = "", style = "")
