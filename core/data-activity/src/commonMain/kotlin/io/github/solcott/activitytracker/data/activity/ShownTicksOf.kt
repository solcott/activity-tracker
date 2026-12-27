package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.data.feedstate.ShownTicks
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClimbResult
import io.github.solcott.activitytracker.lexicon.app.GradeScale
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.TickSummary
import io.github.solcott.activitytracker.lexicon.app.TickView
import io.github.solcott.activitytracker.lexicon.app.isBoulder
import io.github.solcott.activitytracker.lexicon.app.isSend

/**
 * The ticks [change] gives [activity], as the athlete's own views show them until the AppView serves them (climbing/route-ticks): each with
 * its route from the edit or the view, the summary the AppView would serve, and each send's go and first-send mark worked out from the
 * served ticks ([RouteHistory]), or left off a route the view knows too little about.
 */
internal fun shownTicks(activity: ActivityView, change: TicksChange): ShownTicks {
    val served = activity.ticks.orEmpty()
    val routes = served.associate { it.route.uri.value to it.route } + change.routes
    val histories = served.groupBy { it.route.uri.value }.mapValues { (_, views) -> RouteHistory.of(views) }
    val ticks = change.ticks.map { tick -> tick to routes[tick.route.uri.value] }
    val walks = mutableMapOf<String, RouteWalk>()
    val views = ticks.mapNotNull { (tick, route) ->
        route?.let {
            val walk = walks.getOrPut(it.uri.value) { RouteWalk(histories[it.uri.value] ?: RouteHistory.UNKNOWN) }
            walk.next(tick, it)
        }
    }
    val hardest =
        ticks
            .filter { (tick, _) -> TickResult.isSend(tick.result) }
            .mapNotNull { (_, route) -> route?.takeIf { GradeScale.index(it.gradeSystem, it.grade) != null } }
            .maxWithOrNull(
                compareBy<RouteViewBasic> { !GradeSystem.isBoulder(it.gradeSystem) }.thenBy { GradeScale.index(it.gradeSystem, it.grade) },
            )
    val summary =
        TickSummary(
            count = change.ticks.size,
            sends = change.ticks.count { TickResult.isSend(it.result) },
            firstSends = views.count { it.firstSend },
            hardestGrade = hardest?.grade,
            hardestSystem = hardest?.gradeSystem,
            climbs = ticks.mapNotNull { (tick, route) -> climbResult(tick, route) }.ifEmpty { null },
        )
    return ShownTicks(views, summary)
}

/** A tick as the summary's `climbs` gives it: null for a route the view doesn't know or one with no grade it can place. */
private fun climbResult(tick: Tick, route: RouteViewBasic?): ClimbResult? {
    val grade = route?.grade
    val system = route?.gradeSystem
    if (grade == null || system == null || GradeScale.index(system, grade) == null) return null
    return ClimbResult(grade, gradeSystem = system, sent = TickResult.isSend(tick.result))
}

/**
 * What the served ticks of one route in an activity say about the athlete's ticks of it in other activities, which all come before or after
 * this one: [since], their ticks of it since their last earlier send, and [earlierSend], whether they sent it earlier at all. Both come
 * from the route's first served send in the activity (its go less the ticks before it, and its first-send mark); null without one, since
 * then only the AppView knows.
 */
private data class RouteHistory(val since: Int?, val earlierSend: Boolean?) {
    companion object {
        val UNKNOWN = RouteHistory(since = null, earlierSend = null)

        fun of(views: List<TickView>): RouteHistory {
            val at = views.indexOfFirst { TickResult.isSend(it.tick.result) }
            val send = views.getOrNull(at) ?: return UNKNOWN
            return RouteHistory(since = send.go?.let { it - 1 - at }?.takeIf { it >= 0 }, earlierSend = !send.firstSend)
        }
    }
}

/** An edit's ticks of one route walked in order: each send's go and first-send mark, from [history] until a send in this activity. */
private class RouteWalk(history: RouteHistory) {
    private var since = history.since
    private var earlierSend = history.earlierSend

    fun next(tick: Tick, route: RouteViewBasic): TickView {
        if (!TickResult.isSend(tick.result)) {
            since = since?.plus(1)
            return TickView(tick, route = route, firstSend = false)
        }
        val view = TickView(tick, route = route, firstSend = earlierSend == false, go = since?.plus(1))
        since = 0
        earlierSend = true
        return view
    }
}
