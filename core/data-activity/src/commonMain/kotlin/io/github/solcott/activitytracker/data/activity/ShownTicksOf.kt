package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.data.feedstate.ShownTicks
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GradeScale
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.TickSummary
import io.github.solcott.activitytracker.lexicon.app.TickView
import io.github.solcott.activitytracker.lexicon.app.isBoulder
import io.github.solcott.activitytracker.lexicon.app.isSend

/**
 * The ticks [change] gives [activity], as the athlete's own views show them until the AppView serves them (climbing/route-ticks): each with
 * its route from the edit or the view, the summary the AppView would serve, and a send marked first only where the view already marked that
 * route's send first, since whether a send is the athlete's first of a route depends on activities only the AppView reads.
 */
internal fun shownTicks(activity: ActivityView, change: TicksChange): ShownTicks {
    val served = activity.ticks.orEmpty()
    val routes = served.associate { it.route.uri.value to it.route } + change.routes
    val firstBefore = served.filter { it.firstSend }.map { it.route.uri.value }.toSet()
    val ticks = change.ticks.map { tick -> tick to routes[tick.route.uri.value] }
    val views = ticks.mapNotNull { (tick, route) ->
        route?.let {
            val send = TickResult.isSend(tick.result)
            TickView(tick, route = it, firstSend = send && it.uri.value in firstBefore)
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
        )
    return ShownTicks(views, summary)
}
