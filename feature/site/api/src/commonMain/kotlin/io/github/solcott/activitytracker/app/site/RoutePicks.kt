package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef

/**
 * A route the Add route form ([CreateRouteScreen]) hands back to the screen that opened it (climbing/route-records: the tick editor of Add
 * or Edit activity), since a pop carries no result: the route it published, or the existing one it offered instead ("Tick this instead").
 * [crag] is the crag's URI the form was opened for, so the opener takes only a pick for its own crag.
 *
 * [ref] is what a tick names the route by: a published route's carries `TicksChange.PENDING_ROUTE_CID` until the save's move reads the real
 * CID, an existing route's its served CID. [view] is the row the tick editor shows. [added] is true for a route the form just published.
 */
@Immutable
data class PickedRoute(val crag: String, val uri: String, val cid: String, val view: RouteViewBasic, val added: Boolean) {
    constructor(crag: String, ref: StrongRef, view: RouteViewBasic, added: Boolean) : this(crag, ref.uri.value, ref.cid.value, view, added)

    /** The route's strong ref, kept as its [uri] and [cid] since the lexicon's type isn't stable for Compose. */
    val ref: StrongRef
        get() = StrongRef(AtUri(uri), Cid(cid))
}

/**
 * The session's hand-back from the Add route form to its opener (bound per session in `:feature-site-presenter`). The form sets [pending]
 * just before it pops; the opener's presenter reads [pending] (snapshot state, so reading it in composition hears one arrive), adds the
 * route to its ticks and calls [taken]. `@Stable`, since presenters take it as a param: an implementation keeps [pending] in snapshot
 * state, as `SessionRoutePicks` does, so Compose hears every change.
 */
@Stable
interface RoutePicks {
    /** The route waiting for the opener, or null; snapshot state. */
    val pending: PickedRoute?

    /** Hands [route] back, replacing one not taken yet. */
    fun pick(route: PickedRoute)

    /** The opener has taken [route]: clears it, unless a newer pick has replaced it. */
    fun taken(route: PickedRoute)
}
