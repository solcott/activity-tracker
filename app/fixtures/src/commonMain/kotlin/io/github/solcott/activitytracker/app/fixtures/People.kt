package io.github.solcott.activitytracker.app.fixtures

import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.LatestActivity
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.ProfileViewerState
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.time.Duration.Companion.hours
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Accounts as lists of people show them (graph/people-lists), each related to [Fixed.ALICE], the samples' viewer, in one way: [mutual],
 * [follower], [followed], [requested] and [stranger], with their sports and a latest activity, and one with neither ([quiet]).
 */
object People {
    val DAVE = Did("did:plc:dave")
    val ERIN = Did("did:plc:erin")
    val FAY = Did("did:plc:fay")
    val GUS = Did("did:plc:gus")

    private val following = Fixed.uri(Fixed.ALICE, Nsid.GRAPH_FOLLOW, "3kfollow")

    private fun followBack(of: Did) = Fixed.uri(of, Nsid.GRAPH_FOLLOW, "3kback")

    private fun latest(of: Did, sport: String, agoHours: Int, meters: Long?, withStart: Boolean = true) =
        LatestActivity(
            uri = Fixed.uri(of, Nsid.FEED_ACTIVITY, "3klatest"),
            sport = sport,
            distance = meters,
            startedAt = (Fixed.NOW - agoHours.hours).takeIf { withStart },
        )

    /** Bob: they follow each other; rode 42 km two days ago. */
    val mutual: ProfileViewBasic =
        fakeProfileBasic(
            Fixed.BOB,
            sports = listOf(Sport.RIDE, Sport.RUN),
            viewer = ProfileViewerState(following = following, followedBy = followBack(Fixed.BOB)),
            latestActivity = latest(Fixed.BOB, Sport.RIDE, agoHours = 2 * 24, meters = 42_000),
        )

    /** Carol: follows Alice, who doesn't follow back; ran yesterday, with no start served. */
    val follower: ProfileViewBasic =
        fakeProfileBasic(
            Fixed.CAROL,
            sports = listOf(Sport.RUN),
            viewer = ProfileViewerState(followedBy = followBack(Fixed.CAROL)),
            latestActivity = latest(Fixed.CAROL, Sport.RUN, agoHours = 26, meters = 10_200, withStart = false),
        )

    /** Dave: Alice follows him; swam 3 hours ago. */
    val followed: ProfileViewBasic =
        fakeProfileBasic(
            DAVE,
            sports = listOf(Sport.SWIM, Sport.RUN, Sport.RIDE),
            viewer = ProfileViewerState(following = following),
            latestActivity = latest(DAVE, Sport.SWIM, agoHours = 3, meters = 2_400),
        )

    /** Erin: approves followers, and Alice's follow waits. */
    val requested: ProfileViewBasic =
        fakeProfileBasic(
            ERIN,
            displayName = "Erin Castellanos-Whitfield",
            sports = listOf(Sport.HIKE),
            viewer = ProfileViewerState(following = following, followRequested = true),
        )

    /** Fay: no relation; hiked 5 days ago. */
    val stranger: ProfileViewBasic =
        fakeProfileBasic(
            FAY,
            sports = listOf(Sport.HIKE, Sport.RUN),
            viewer = ProfileViewerState(),
            latestActivity = latest(FAY, Sport.HIKE, agoHours = 5 * 24, meters = 14_800),
        )

    /** Gus: no sports, nothing the viewer may see. */
    val quiet: ProfileViewBasic = fakeProfileBasic(GUS, viewer = ProfileViewerState())

    /** Every one of them, in a list's order. */
    val all: ImmutableList<ProfileViewBasic> = persistentListOf(mutual, follower, followed, requested, stranger, quiet)

    /** [account] with its latest activity left out, as recent searches and the block lists show them. */
    fun withoutActivity(account: ProfileViewBasic): ProfileViewBasic = account.copy(latestActivity = null)

    /** [account] as a recent search keeps it: who they are, with no sports, relationship or activity. */
    fun asRecent(account: ProfileViewBasic): ProfileViewBasic = account.copy(sports = null, viewer = null, latestActivity = null)
}
