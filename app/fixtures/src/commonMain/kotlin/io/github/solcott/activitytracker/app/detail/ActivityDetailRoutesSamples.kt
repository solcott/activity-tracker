package io.github.solcott.activitytracker.app.detail

import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.fakeAliceTicks
import io.github.solcott.activitytracker.app.fixtures.fakeComment
import io.github.solcott.activitytracker.app.fixtures.fakeTickSummary
import io.github.solcott.activitytracker.app.interactions.CommentThread
import io.github.solcott.activitytracker.app.interactions.CommentsPreview
import io.github.solcott.activitytracker.app.visibility.CategoryVisibility
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlinx.collections.immutable.persistentListOf

/** [ActivityDetailSamples.climb] with alice's three ticks at Left Flank, as the viewer is served them (climbing/route-ticks). */
val ActivityDetailSamples.tickedClimb: ActivityView
    get() = fakeAliceTicks().let { ticks -> climb.copy(ticks = ticks, tickSummary = fakeTickSummary(ticks)) }

/**
 * The activity page's Routes card (climbing/route-ticks), kept beside [ActivityDetailSamples.variants], which includes them: the Crag card
 * then the Routes card, the Routes card alone when the Map is narrower than the viewer may see, and the owner's with the Ticks audience
 * mark.
 */
internal val ActivityDetailSamples.routesVariants: Map<String, ActivityDetailState>
    get() {
        val comment = fakeComment(text = "Snyder at last! Those crimps by the third bolt are no joke.")
        val comments =
            CommentsPreview.of(1, listOf(CommentThread(comment.uri, comment, persistentListOf())), sent = emptyList(), viewer = Fixed.BOB)
        val climbPage = page.copy(activity = tickedClimb.copy(site = cragVisited), segments = persistentListOf(), comments = comments)
        fun state(page: ActivityDetailPage) = ActivityDetailState(ContentStates.loaded(page), eventSink = {})
        return mapOf(
            // The same day as "crag" with its three ticks: the Crag card, then the Routes card, hardest first.
            "routes" to state(climbPage),
            // Map Only me and Ticks Followers, seen by a follower: the Routes card without the Crag card.
            "routesNoCrag" to state(climbPage.copy(activity = tickedClimb)),
            // Alice's own public climb with Ticks at Followers: the Routes card carries the Ticks audience mark.
            "ownRoutes" to
                state(
                    climbPage.copy(
                        viewerDid = Fixed.ALICE,
                        isOwn = true,
                        manage = ownManage,
                        narrowerCategories = persistentListOf(CategoryVisibility(DetailCategory.TICKS, Visibility.FOLLOWERS)),
                    ),
                ),
        )
    }
