package io.github.solcott.activitytracker.app.people

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.decimalSeparator
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.LatestActivity
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.ProfileViewerState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentMapOf

/** The shared people rules (graph/people-lists): relationships, sections, the row's follow and its activity line. */
class PeopleTest {
    private val alice = Did("did:plc:alice")
    private val follow = AtUri("at://did:plc:alice/app.activitytracker.graph.follow/3k")
    private val back = AtUri("at://did:plc:x/app.activitytracker.graph.follow/3k")

    private fun account(name: String, state: ProfileViewerState? = null, latest: LatestActivity? = null) =
        ProfileViewBasic(did = Did("did:plc:$name"), handle = Handle("$name.test"), viewer = state, latestActivity = latest)

    private val mutual = account("bob", ProfileViewerState(following = follow, followedBy = back))
    private val follower = account("carol", ProfileViewerState(followedBy = back))
    private val followed = account("dave", ProfileViewerState(following = follow))
    private val requested = account("erin", ProfileViewerState(following = follow, followRequested = true))
    private val stranger = account("fay", ProfileViewerState())
    private val own = ProfileViewBasic(did = alice, handle = Handle("alice.test"))

    @Test
    fun relationshipsComeFromTheViewerState() {
        assertEquals(Relationship.Mutual, Relationship.of(mutual, alice))
        assertEquals(Relationship.FollowsYou, Relationship.of(follower, alice))
        assertEquals(Relationship.YouFollow, Relationship.of(followed, alice))
        assertEquals(Relationship.None, Relationship.of(requested, alice))
        assertEquals(Relationship.None, Relationship.of(stranger, alice))
        assertEquals(Relationship.None, Relationship.of(account("gus"), alice))
    }

    @Test
    fun theViewersOwnRowHasNoRelationshipOrFollow() {
        assertEquals(Relationship.None, Relationship.of(own.copy(viewer = ProfileViewerState(following = follow)), alice))
        assertNull(PeopleTexts.badge(own, alice))
        assertNull(RowFollows(viewer = alice).follow(own))
    }

    @Test
    fun ownFollowersAreMutualThenFollowsYou() {
        val groups = PeopleSections.followList(listOf(follower, mutual), alice)
        assertEquals(listOf(PeopleSection.Mutual, PeopleSection.FollowsYou), groups.map { it.section })
        assertEquals(listOf(mutual), groups[0].accounts)
        assertEquals(AppText.named("people_section_count", AppText.named("people_section_mutual"), AppText.whole(1)), groups[0].title)
    }

    @Test
    fun someoneElsesListPutsTheUnrelatedAndTheViewerLast() {
        val groups = PeopleSections.followList(listOf(stranger, own, followed, mutual), alice)
        assertEquals(listOf(PeopleSection.Mutual, PeopleSection.YouFollow, PeopleSection.Others), groups.map { it.section })
        assertEquals(listOf(stranger, own), groups.last().accounts)
    }

    @Test
    fun emptySectionsAreLeftOut() {
        assertEquals(listOf(PeopleSection.FollowsYou), PeopleSections.followList(listOf(follower), alice).map { it.section })
        assertEquals(emptyList(), PeopleSections.followList(emptyList(), alice))
    }

    @Test
    fun searchResultsAreYouFollowThenOthersInTheirOrder() {
        val groups = PeopleSections.search(listOf(stranger, followed, follower, mutual), alice)
        assertEquals(listOf(PeopleSection.YouFollow, PeopleSection.Others), groups.map { it.section })
        assertEquals(listOf(followed, mutual), groups[0].accounts)
        assertEquals(listOf(stranger, follower), groups[1].accounts)
    }

    @Test
    fun rowFollowReadsFollowFollowingOrRequested() {
        val follows = RowFollows(viewer = alice)
        assertEquals(RowFollow.Follow, follows.follow(stranger))
        assertEquals(RowFollow.Following, follows.follow(followed))
        assertEquals(RowFollow.Requested, follows.follow(requested))
    }

    @Test
    fun aWriteHereIsLaidOverTheLoadedState() {
        val follows = RowFollows(viewer = alice, written = persistentMapOf(stranger.did to ProfileViewerState(following = follow)))
        assertEquals(RowFollow.Following, follows.follow(stranger))
        val unfollowed = RowFollows(viewer = alice, written = persistentMapOf(followed.did to ProfileViewerState()))
        assertEquals(RowFollow.Follow, unfollowed.follow(followed))
    }

    @Test
    fun theActivityLineHasSportAgoAndDistance() {
        val now = Instant.parse("2026-12-01T08:00:00Z")
        val latest =
            LatestActivity(
                uri = AtUri("at://did:plc:bob/app.activitytracker.feed.activity/3k"),
                sport = "ride",
                distance = 42_000,
                startedAt = now - 2.days,
            )
        val line = PeopleTexts.latestActivity(latest, now, UnitSystem.Metric)
        val ride = AppText.Named("sport_ride", fallback = AppText.written("Ride"))
        val ago = AppText.named("people_ago", AppText.count("duration_days", 2))
        assertEquals(
            AppText.named(
                "people_dot_pair",
                AppText.named("people_dot_pair", ride, ago),
                AppText.named("people_distance_km", AppText.written("42")),
            ),
            line,
        )
    }

    @Test
    fun aMissingStartDropsWhen() {
        val latest = LatestActivity(uri = AtUri("at://did:plc:bob/app.activitytracker.feed.activity/3k"), sport = "ride", distance = 42_000)
        val line = PeopleTexts.latestActivity(latest, Instant.parse("2026-12-01T08:00:00Z"), UnitSystem.Metric)
        val ride = AppText.Named("sport_ride", fallback = AppText.written("Ride"))
        assertEquals(AppText.named("people_dot_pair", ride, AppText.named("people_distance_km", AppText.written("42"))), line)
    }

    @Test
    fun distanceIsBrief() {
        assertEquals(AppText.named("people_distance_km", AppText.written("42")), PeopleTexts.distance(42_000, UnitSystem.Metric))
        assertEquals(
            AppText.named("people_distance_km", AppText.written("2${decimalSeparator()}4")),
            PeopleTexts.distance(2_400, UnitSystem.Metric),
        )
        assertEquals(AppText.named("people_distance_km", AppText.written("3")), PeopleTexts.distance(3_000, UnitSystem.Metric))
    }

    @Test fun noActivityIsNoLine() = assertNull(PeopleTexts.latestActivity(null, Instant.parse("2026-12-01T08:00:00Z"), UnitSystem.Metric))

    @Test
    fun searchBadgesNeverRepeatTheHeading() {
        assertEquals(AppText.named("people_relationship_mutual"), PeopleTexts.searchBadge(mutual, alice))
        assertEquals(AppText.named("people_relationship_follows_you"), PeopleTexts.searchBadge(follower, alice))
        assertNull(PeopleTexts.searchBadge(followed, alice))
        assertNull(PeopleTexts.searchBadge(stranger, alice))
    }
}
