package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.People
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.VerificationFakes
import io.github.solcott.activitytracker.app.fixtures.fakeActivity
import io.github.solcott.activitytracker.app.fixtures.fakeActivityRecord
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.fixtures.pagedSamples
import io.github.solcott.activitytracker.app.goals.ClubGoalFixtures
import io.github.solcott.activitytracker.app.settings.VerifiedOrganizationsSamples
import io.github.solcott.activitytracker.data.clubs.ClubInvite
import io.github.solcott.activitytracker.data.clubs.ClubJoinRequest
import io.github.solcott.activitytracker.data.clubs.SentClubInvite
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubArea
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.ClubGoalViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubLeaderEntry
import io.github.solcott.activitytracker.lexicon.app.ClubMemberListVisibility
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import io.github.solcott.activitytracker.lexicon.app.ClubOwnPlace
import io.github.solcott.activitytracker.lexicon.app.ClubPlace
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.ClubStatsPeriod
import io.github.solcott.activitytracker.lexicon.app.ClubStatsTotal
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.PlaceView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.UpcomingClubEvent
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate

// Clubs (clubs/club-page): Lone Peak Riders, which Alice runs, and two clubs she's in.

/** A club row as the AppView serves it. */
@Suppress("LongParameterList")
fun fakeClub(
    did: String = "did:plc:lonepeak",
    name: String = "Lone Peak Riders",
    sports: List<String> = listOf(SegmentSportGroup.RIDE, SegmentSportGroup.RUN),
    place: String? = "Draper, Utah",
    members: Int = 37,
    joinPolicy: String = JoinPolicy.APPROVAL,
    visibility: String = ClubVisibility.PUBLIC,
    access: String = ClubAccess.FULL,
    roles: List<String>? = listOf(ClubRole.OWNER, ClubRole.MEMBER),
): ClubViewBasic =
    ClubViewBasic(
        did = Did(did),
        handle = Handle("${did.substringAfterLast(':')}.clubs.example.com"),
        displayName = name,
        sports = sports,
        kind = ClubKind.CLUB,
        joinPolicy = joinPolicy,
        visibility = visibility,
        memberCount = members,
        access = access,
        homeLocation = place?.let { ClubPlace(fakeClubArea.minLat + AREA_HALF, lng = fakeClubArea.minLng + AREA_HALF, name = it) },
        viewer = roles?.let { ClubViewerState(member = true, roles = it) },
    )

private const val AREA_HALF = 300_000

/** The box Lone Peak Riders rides in: Corner Canyon, above Draper. */
val fakeClubArea = ClubArea(minLat = 404_700_000, minLng = -1_118_700_000, maxLat = 405_300_000, maxLng = -1_117_900_000)

/** A club's page, by default with a cover photo and a home area for its header. */
fun fakeClubView(
    basic: ClubViewBasic = fakeClub(),
    rules: Boolean = true,
    cover: String? = "https://example.com/club/lonepeak/cover.jpg",
    area: ClubArea? = fakeClubArea,
): ClubView =
    ClubView(
        basic = basic,
        memberListVisibility = ClubMemberListVisibility.MEMBERS,
        rules =
            if (rules) {
                listOf(
                    ClubRuleView(
                        "at:space/${basic.did.value}/org.atgrp.members/self/r1",
                        title = "No drop",
                        text = "We regroup at every junction.",
                    ),
                    ClubRuleView(
                        "at:space/${basic.did.value}/org.atgrp.members/self/r2",
                        title = "Lights after dusk",
                        text = "Front and rear.",
                    ),
                )
            } else {
                emptyList()
            },
        description = "Dawn rides on the Corner Canyon trails, Tuesdays and Saturdays. All paces welcome.",
        cover = cover,
        homeArea = area,
    )

/** An invite from [club] in the athlete's inbox. */
fun fakeClubInvite(club: ClubViewBasic, message: String? = "Come ride with us on Saturday.", expires: Boolean = true): ClubInvite =
    ClubInvite(
        club = club,
        uri = "at:space/did:plc:alice/org.atgrp.inbox/self/${club.did.value}/org.atgrp.invite/3l${club.did.value.length}",
        rkey = "3l${club.did.value.length}",
        message = message,
        expiresAt = if (expires) Fixed.NOW + 7.days else null,
    )

object ClubsHomeSamples {
    private val dirt =
        fakeClub("did:plc:dirt", "Draper Dirt", listOf(SegmentSportGroup.RIDE), members = 12, roles = listOf(ClubRole.MEMBER))
    private val nordic =
        fakeClub(
            "did:plc:nordic",
            "Wasatch Nordic",
            listOf(SegmentSportGroup.NORDIC),
            place = "Park City, Utah",
            members = 1,
            visibility = ClubVisibility.PRIVATE,
            roles = listOf(ClubRole.ADMIN, ClubRole.MEMBER),
        )

    /** Public clubs near the athlete, none of them theirs. */
    val nearby: ImmutableList<ClubViewBasic>
        get() =
            persistentListOf(
                fakeClub(
                    "did:plc:sandy",
                    "Sandy Trail Runners",
                    listOf(SegmentSportGroup.RUN),
                    place = "Sandy, Utah",
                    members = 54,
                    roles = null,
                ),
                fakeClub("did:plc:alta", "Alta Skinners", listOf(SegmentSportGroup.SKI), place = "Alta, Utah", members = 8, roles = null),
                fakeClub(
                    "did:plc:millcreek",
                    "Millcreek Nordic",
                    listOf(SegmentSportGroup.NORDIC),
                    place = "Millcreek, Utah",
                    members = 31,
                    joinPolicy = JoinPolicy.INVITE,
                    roles = null,
                ),
            )

    private val content =
        ClubsHomeContent(
            clubs = persistentListOf(fakeClub(), dirt, nordic),
            invites = persistentListOf(fakeClubInvite(nearby[0])),
            requested =
                persistentListOf(
                    fakeClub(
                        "did:plc:cottonwood",
                        "Cottonwood Climbers",
                        listOf(SegmentSportGroup.RIDE),
                        place = "Cottonwood Heights, Utah",
                        members = 23,
                        roles = null,
                    ),
                ),
        )

    /** ui/content-loading's states of Your clubs; a new athlete's empty tab opens on Discover. */
    val all: Map<String, ClubsHomeState>
        get() =
            mapOf(
                SampleKind.LOADING to ClubsHomeState(ContentStates.loading(ClubsHomeContent())),
                SampleKind.FAILED to ClubsHomeState(ContentStates.failed(ClubsHomeContent())),
                SampleKind.EMPTY to ClubsHomeState(ContentStates.loaded(ClubsHomeContent()), view = ClubsView.Discover),
                SampleKind.LOADED to ClubsHomeState(ContentStates.loaded(content)),
                SampleKind.REFRESHING to ClubsHomeState(ContentStates.refreshing(content)),
                SampleKind.REFRESH_FAILED to ClubsHomeState(ContentStates.refreshFailed(content)),
            )

    /** Coming up across the athlete's clubs: the next three events, each naming its club. */
    val comingUp: ImmutableList<UpcomingClubEvent>
        get() =
            persistentListOf(
                UpcomingClubEvent(ClubEventSamples.tuesday, club = fakeClub()),
                UpcomingClubEvent(ClubEventSamples.dawnPatrol, club = dirt),
                UpcomingClubEvent(ClubEventSamples.workday, club = nordic),
            )

    /**
     * Beyond ui/content-loading's states: Coming up shown, three invites, a new athlete on Your clubs, Discover chosen, and a session to
     * sign in again.
     */
    val variants: Map<String, ClubsHomeState>
        get() =
            mapOf(
                "comingUp" to ClubsHomeState(ContentStates.loaded(content), comingUp = comingUp),
                "threeInvites" to
                    ClubsHomeState(ContentStates.loaded(content.copy(invites = nearby.map { fakeClubInvite(it) }.toImmutableList()))),
                "newOnYours" to ClubsHomeState(ContentStates.loaded(ClubsHomeContent())),
                "requestOnly" to ClubsHomeState(ContentStates.loaded(ClubsHomeContent(requested = content.requested))),
                "discover" to ClubsHomeState(ContentStates.loaded(content), view = ClubsView.Discover),
                "signInAgain" to ClubsHomeState(ContentStates.loaded(content), needsSignIn = true),
            )
}

object ClubDiscoverSamples {
    private val results: List<ClubViewBasic>
        get() = listOf(fakeClub(roles = null)) + ClubsHomeSamples.nearby

    /** Results for a typed name; each state has its own text field. */
    val all: Map<String, ClubDiscoverState>
        get() = pagedSamples(results, Unit) { ClubDiscoverState(textFieldStateOf("peak"), it, offersNearMe = true) }

    /** Beyond ui/content-loading's states: nothing searched yet, Near me with no query, and Near me in one sport. */
    val variants: Map<String, ClubDiscoverState>
        get() =
            mapOf(
                "blank" to ClubDiscoverState(textFieldStateOf(), PagedStates.end(emptyList(), Unit), offersNearMe = true),
                "nearMe" to nearMe,
                "nearMeRun" to
                    ClubDiscoverState(
                        textFieldStateOf("trail"),
                        PagedStates.end(nearbyRanked.take(1), Unit),
                        sport = SegmentSportGroup.RUN,
                        nearMe = true,
                        offersNearMe = true,
                    ),
            )

    /** Near me with no query: the clubs nearest first, each with how far away it is (the Clubs tab's Discover in previews). */
    val nearMe: ClubDiscoverState
        get() = ClubDiscoverState(textFieldStateOf(), PagedStates.end(nearbyRanked, Unit), nearMe = true, offersNearMe = true)

    private val nearbyRanked: List<ClubViewBasic>
        get() = ClubsHomeSamples.nearby.mapIndexed { i, club -> club.copy(distance = 3_200 * (i + 1)) }
}

object ClubSearchSamples {
    /** The search page only places Discover, whose own samples are [ClubDiscoverSamples]. */
    val all: Map<String, ClubSearchState>
        get() = mapOf(SampleKind.LOADED to ClubSearchState())
}

object ClubSamples {
    private const val CLUB = "did:plc:lonepeak"
    private val club = fakeClubView()

    /** The first members: Alice runs it, Bob moderates, Carol rides. */
    val members: ImmutableList<ClubMemberView>
        get() =
            persistentListOf(
                ClubMemberView(fakeProfileBasic(Fixed.ALICE), roles = listOf(ClubRole.OWNER, ClubRole.MEMBER)),
                ClubMemberView(fakeProfileBasic(Fixed.BOB), roles = listOf(ClubRole.MODERATOR, ClubRole.MEMBER)),
                ClubMemberView(fakeProfileBasic(Fixed.CAROL), roles = listOf(ClubRole.MEMBER)),
            )

    /** The club loading, on About: what the page shows of the club itself (clubs/club-page). */
    val all: Map<String, ClubState>
        get() =
            mapOf(
                SampleKind.LOADING to ClubState(CLUB, ContentStates.loading(null)),
                SampleKind.FAILED to ClubState(CLUB, ContentStates.failed(null)),
                SampleKind.LOADED to ClubState(CLUB, ContentStates.loaded(club), members, chosenTab = ClubTab.About),
                SampleKind.REFRESHING to ClubState(CLUB, ContentStates.refreshing(club), members, chosenTab = ClubTab.About),
                SampleKind.REFRESH_FAILED to ClubState(CLUB, ContentStates.refreshFailed(club), members, chosenTab = ClubTab.About),
            )

    /** Members' rides and runs from the last few days, as the club's feed lists them. */
    private val feedItems: ImmutableList<ActivityView> =
        persistentListOf(
            feedActivity(0, Fixed.BOB, "Dawn loop on Ghost Falls", Sport.RIDE),
            feedActivity(1, Fixed.CAROL, "Corner Canyon tempo", Sport.RUN),
            feedActivity(2, Fixed.ALICE, "Saturday group ride", Sport.RIDE),
        )

    private fun feedActivity(daysAgo: Int, who: Did, title: String, sport: String): ActivityView =
        fakeActivity(
            rkey = "3kclubfeed$daysAgo",
            author = fakeProfileBasic(who),
            record = fakeActivityRecord(title = title, sport = sport, startedAt = Fixed.NOW - (daysAgo + 1).days),
        )

    /** A member on Feed, with the feed in each loading state and This week over it (clubs/club-feed, clubs/club-page). */
    val feed: Map<String, ClubState>
        get() =
            pagedSamples(feedItems, Unit) {
                ClubState(
                    CLUB,
                    ContentStates.loaded(club),
                    members,
                    feed = it,
                    viewerDid = Fixed.ALICE.value,
                    shownHere = true,
                    week = thisWeek,
                )
            }

    /** This week's events: Tuesday's night ride and Saturday's canyon ride, in Draper's zone. */
    private val weekEvents: ImmutableList<ClubEventView>
        get() =
            persistentListOf(
                fakeClubEvent(),
                fakeClubEvent(rkey = "3kevent2", name = "Saturday canyon ride", startsAt = Instant.parse("2026-06-06T15:00:00Z")),
            )

    /** Monday, June 1, 2026 ([Fixed.NOW]'s day): Tuesday's ride is next, and 48 runs counted so far. */
    internal val thisWeek: ClubWeek
        get() =
            ClubWeek(
                today = LocalDate(2026, 6, 1),
                next = weekEvents.first(),
                events = weekEvents,
                eventsKnown = true,
                sport = ClubStatSport.RUN,
                total = runTotal,
            )

    private fun onFeedWith(week: ClubWeek?, tab: ClubTab = ClubTab.Feed, members: ImmutableList<ClubMemberView> = this.members) =
        ClubState(
            CLUB,
            ContentStates.loaded(club),
            members,
            chosenTab = tab,
            feed = PagedStates.loaded(feedItems),
            viewerDid = Fixed.ALICE.value,
            shownHere = true,
            week = week,
        )

    /** Eight members of the club's 37, so About offers All 37. */
    private val firstEight: ImmutableList<ClubMemberView>
        get() =
            (members + (1..5).map { ClubMemberView(fakeProfileBasic(Did("did:plc:rider$it")), roles = listOf(ClubRole.MEMBER)) })
                .toImmutableList()

    /**
     * This week at the club for a member (clubs/club-page, redesign-club-page D3): Thursday, with Tuesday's ride past and muted and
     * Saturday's next, Sunday with no ride left but the week's two ringed, the club's events off so only the totals show, a week with
     * nothing at all (no card), and About, where the card stays out of the way.
     */
    val week: Map<String, ClubState>
        get() =
            mapOf(
                "midweek" to onFeedWith(thisWeek.copy(today = LocalDate(2026, 6, 4), next = weekEvents[1])),
                "noNextRide" to onFeedWith(thisWeek.copy(today = LocalDate(2026, 6, 7), next = null)),
                "eventsOff" to onFeedWith(ClubWeek(today = thisWeek.today, sport = ClubStatSport.RUN, total = runTotal)),
                "nothingThisWeek" to onFeedWith(ClubWeek(today = thisWeek.today, eventsKnown = true)),
                "memberOnAbout" to onFeedWith(thisWeek, ClubTab.About, firstEight),
                "allMembers" to onFeedWith(thisWeek, ClubTab.About, firstEight).copy(allMembersShown = true),
                // goals/club-goals: December's goal under the week's totals, to join or joined, and an owner's prompt with no goal.
                "clubGoal" to onFeedWith(goalWeek(listOf(notJoinedGoal))),
                "clubGoalJoined" to onFeedWith(goalWeek(listOf(ClubGoalFixtures.december))),
                "setClubGoal" to onFeedWith(goalWeek(emptyList()).copy(offersSetGoal = true)),
            )

    /**
     * The page's header in each of its looks (clubs/club-page): a club with no photo on a quiet and a busy week and on a day with an event,
     * one with a cover photo and one whose cover can't be loaded, each of the four colours, badges, and a long name. A visitor's main
     * actions are [variants]'.
     */
    val header: Map<String, ClubState>
        get() =
            mapOf(
                "quiet" to headed(fakeClub(members = 1), ClubWeek(today = thisWeek.today, eventsKnown = true)),
                "busy" to headed(fakeClub()),
                "eventToday" to headed(fakeClub(), thisWeek.copy(today = LocalDate(2026, 6, 2))),
                "cover" to headed(fakeClub(), cover = "https://example.com/club/lonepeak/cover.jpg"),
                // Not a URL that can be asked for, so it fails at once.
                "coverFails" to headed(fakeClub(), cover = "http://["),
                "sage" to headed(fakeClub("did:plc:draper", "Draper Trail Alliance")),
                "sand" to headed(fakeClub("did:plc:dirt", "Draper Dirt")),
                "slate" to headed(fakeClub("did:plc:alta", "Alta Skinners")),
                "clay" to headed(fakeClub("did:plc:nordic", "Wasatch Nordic")),
                "badges" to
                    headed(
                        fakeClub("did:plc:draper", "Draper Trail Alliance", visibility = ClubVisibility.PRIVATE)
                            .copy(verifiedBy = listOf(VerificationFakes.bluesky)),
                    ),
                "longName" to headed(fakeClub("did:plc:alta", "Salt Lake Valley Backcountry Skiing and Splitboarding Association")),
            )

    /** A member on [basic]'s Feed, with [week] and [cover]. */
    private fun headed(basic: ClubViewBasic, week: ClubWeek = thisWeek, cover: String? = null) =
        onFeedWith(week).copy(club = basic.did.value, content = ContentStates.loaded(fakeClubView(basic, cover = cover)))

    /** December's goal, which the viewer hasn't joined. */
    private val notJoinedGoal: ClubGoalView
        get() = ClubGoalFixtures.december.copy(viewer = ClubGoalViewerState(listed = true))

    /** Friday, December 11, 2026, with this week's run totals and [goals] in progress. */
    private fun goalWeek(goals: List<ClubGoalView>) =
        ClubWeek(today = ClubGoalFixtures.today, sport = ClubStatSport.RUN, total = runTotal, goals = goals.toImmutableList())

    /** This week's run totals: 48 activities by 17 members. */
    private val runTotal = ClubStatsTotal(distance = 412_600, movingTime = 141_300, elevationGain = 6_840, count = 48, members = 17)

    private fun statsContent(sport: String = ClubStatSport.RUN, total: ClubStatsTotal = runTotal, everCounted: Boolean = true) =
        ClubStatsContent(sport, ClubStatsPeriod.THIS_WEEK, total, persistentListOf(ClubStatSport.RUN, ClubStatSport.RIDE), everCounted)

    @Suppress("LongParameterList") // A board row's figures, as the lexicon lists them.
    private fun leader(rank: Int, who: Did, km: Long, minutes: Long, climb: Long, count: Int) =
        ClubLeaderEntry(
            rank,
            actor = fakeProfileBasic(who),
            distance = km * METERS_PER_KM,
            movingTime = minutes * SECONDS_PER_MINUTE,
            elevationGain = climb,
            count = count,
        )

    /** The week's run board: Bob, Carol and Erin on the podium, then Dave. */
    private val leaders: ImmutableList<ClubLeaderEntry> =
        persistentListOf(
            leader(1, Fixed.BOB, 64, 330, 980, 6),
            leader(2, Fixed.CAROL, 51, 282, 1_120, 5),
            leader(3, People.ERIN, 42, 236, 610, 4),
            leader(4, People.DAVE, 38, 215, 540, 4),
        )

    /** Alice, the viewer, sixth: below the rows loaded, so pinned under them. */
    private val ownPlace: ClubOwnPlace? = ClubOwnPlace(listed = true, entry = leader(6, Fixed.ALICE, 27, 158, 310, 3))

    private fun onStats(
        stats: ContentState<ClubStatsContent?> = ContentStates.loaded(statsContent()),
        board: PagedState<ClubLeaderEntry, ClubOwnPlace?> = PagedStates.loaded(leaders, ownPlace),
        club: ClubView = this.club,
        listedHere: Boolean? = true,
        statsHiddenEverywhere: Boolean = false,
    ) =
        ClubState(
            CLUB,
            ContentStates.loaded(club),
            members,
            chosenTab = ClubTab.Stats,
            viewerDid = Fixed.ALICE.value,
            shownHere = true,
            stats = stats,
            board = board,
            listedHere = listedHere,
            statsHiddenEverywhere = statsHiddenEverywhere,
        )

    /** A member on Stats, with the totals in each loading state (clubs/club-stats). */
    val stats: Map<String, ClubState>
        get() =
            mapOf(
                SampleKind.LOADING to
                    onStats(stats = ContentStates.loading(null), board = PagedStates.loading<ClubLeaderEntry, ClubOwnPlace?>()),
                SampleKind.FAILED to
                    onStats(stats = ContentStates.failed(null), board = PagedStates.loading<ClubLeaderEntry, ClubOwnPlace?>()),
                // This week stays over every member view but About (D1).
                SampleKind.LOADED to onStats().copy(week = thisWeek),
                SampleKind.REFRESHING to onStats(stats = ContentStates.refreshing(statsContent())),
                SampleKind.REFRESH_FAILED to onStats(stats = ContentStates.refreshFailed(statsContent())),
            )

    /** A member on Stats, with the leaderboard in each loading state. */
    val board: Map<String, ClubState>
        get() = pagedSamples(leaders, ownPlace) { onStats(board = it) }

    /**
     * What [stats] and [board] don't show: an Other board ranked by time, a week nobody counted in, a club that has never counted any
     * activity, and a member who left this club's stats (and one who left every club's). A non-member never sees Stats.
     */
    val statsVariants: Map<String, ClubState>
        get() =
            mapOf(
                "other" to
                    onStats(
                        stats = ContentStates.loaded(statsContent(ClubStatSport.OTHER, runTotal.copy(count = 9, members = 6))),
                        board = PagedStates.loaded(leaders.take(2), ownPlace),
                    ),
                "emptyWeek" to
                    onStats(
                        stats =
                            ContentStates.loaded(
                                statsContent(total = ClubStatsTotal(0, movingTime = 0, elevationGain = 0, count = 0, members = 0)),
                            ),
                        board = PagedStates.loaded(emptyList(), ClubOwnPlace(listed = true)),
                    ),
                "never" to
                    onStats(
                        stats =
                            ContentStates.loaded(
                                statsContent(
                                    total = ClubStatsTotal(0, movingTime = 0, elevationGain = 0, count = 0, members = 0),
                                    everCounted = false,
                                ),
                            ),
                        board = PagedStates.loading(),
                    ),
                "notListed" to onStats(board = PagedStates.loaded(leaders, ClubOwnPlace(listed = false)), listedHere = false),
                "hiddenEverywhere" to
                    onStats(
                        board = PagedStates.loaded(leaders, ClubOwnPlace(listed = false)),
                        listedHere = false,
                        statsHiddenEverywhere = true,
                    ),
            )

    /** A club the viewer isn't in, under [joinPolicy]. */
    private fun outsider(joinPolicy: String) = fakeClubView(fakeClub(joinPolicy = joinPolicy, roles = null))

    /**
     * What [all]'s content-loading states don't show: the main action in each membership state (clubs/club-page), Sign in again for a
     * session from before clubs, a failed join, a club whose members aren't shared, and a private one the viewer isn't in.
     */
    val variants: Map<String, ClubState>
        get() =
            mapOf(
                "join" to ClubState(CLUB, ContentStates.loaded(outsider(JoinPolicy.OPEN)), members),
                // Outside verifications and reserved names (identity/outside-verifications, identity/reserved-names): a club Bluesky
                // verified, and one whose reserved name is withheld, titled by its handle.
                "verified" to
                    ClubState(
                        CLUB,
                        ContentStates.loaded(
                            fakeClubView(
                                fakeClub(joinPolicy = JoinPolicy.OPEN, roles = null).copy(verifiedBy = listOf(VerificationFakes.bluesky)),
                            ),
                        ),
                        members,
                    ),
                "nameReserved" to
                    ClubState(
                        CLUB,
                        ContentStates.loaded(
                            fakeClubView(
                                fakeClub(joinPolicy = JoinPolicy.OPEN, roles = null).let {
                                    it.copy(
                                        displayName = "spesh-riders.bsky.social",
                                        handle = Handle("spesh-riders.bsky.social"),
                                        nameReserved = "name",
                                    )
                                },
                            ),
                        ),
                        members,
                    ),
                // A Public club's goal for a signed-in non-member (goals/club-goals).
                "visitorGoal" to
                    ClubState(
                        CLUB,
                        ContentStates.loaded(outsider(JoinPolicy.OPEN)),
                        members,
                        visitorGoals = persistentListOf(ClubGoalFixtures.december.copy(viewer = null, joined = null)),
                        today = LocalDate(2026, 12, 11),
                    ),
                "request" to ClubState(CLUB, ContentStates.loaded(outsider(JoinPolicy.APPROVAL)), members),
                "requested" to ClubState(CLUB, ContentStates.loaded(outsider(JoinPolicy.APPROVAL)), members, requested = true),
                "inviteOnly" to ClubState(CLUB, ContentStates.loaded(outsider(JoinPolicy.INVITE))),
                "invited" to
                    ClubState(
                        CLUB,
                        ContentStates.loaded(outsider(JoinPolicy.INVITE)),
                        invite = fakeClubInvite(fakeClub(joinPolicy = JoinPolicy.INVITE, roles = null)),
                    ),
                "member" to
                    ClubState(
                        CLUB,
                        ContentStates.loaded(fakeClubView(fakeClub(roles = listOf(ClubRole.MEMBER)))),
                        members,
                        chosenTab = ClubTab.About,
                    ),
                // A member of a club that shows its members, asked once whether non-members may see them.
                "askListing" to
                    ClubState(
                        CLUB,
                        ContentStates.loaded(
                            fakeClubView(fakeClub(roles = listOf(ClubRole.MEMBER)))
                                .copy(memberListVisibility = ClubMemberListVisibility.ANYONE),
                        ),
                        members,
                        chosenTab = ClubTab.About,
                        shownHere = true,
                        listedHere = true,
                        shownToNonMembers = false,
                        askingListing = true,
                    ),
                // A non-member of a club that lists its members to anyone: Feed is offered, and they land on About.
                "outsiderOpenFeed" to
                    ClubState(
                        CLUB,
                        ContentStates.loaded(
                            fakeClubView(fakeClub(joinPolicy = JoinPolicy.OPEN, roles = null))
                                .copy(memberListVisibility = ClubMemberListVisibility.ANYONE),
                        ),
                        members,
                    ),
                // The same outsider having picked Feed: the folded header keeps Join under it.
                "outsiderOnFeed" to
                    ClubState(
                        CLUB,
                        ContentStates.loaded(
                            fakeClubView(fakeClub(joinPolicy = JoinPolicy.OPEN, roles = null))
                                .copy(memberListVisibility = ClubMemberListVisibility.ANYONE),
                        ),
                        members,
                        chosenTab = ClubTab.Feed,
                        feed = PagedStates.loaded(feedItems),
                    ),
                "shownHereFailed" to
                    ClubState(
                        CLUB,
                        ContentStates.loaded(club),
                        members,
                        error = UiError(UiError.Kind.SaveClubFeedChoice, DataError.Network),
                        feed = PagedStates.loaded(feedItems),
                        viewerDid = Fixed.ALICE.value,
                        shownHere = true,
                    ),
                // A session from before clubs, on an open club: Sign in again in Join's place.
                "signInAgain" to ClubState(CLUB, ContentStates.loaded(outsider(JoinPolicy.OPEN)), members, needsSignIn = true),
                // Clubs/club-moderation: the rules to agree to before joining, and a banned athlete's page.
                "rulesSheet" to ClubState(CLUB, ContentStates.loaded(outsider(JoinPolicy.OPEN)), members, rulesOpen = true),
                "rulesSheetRequest" to ClubState(CLUB, ContentStates.loaded(outsider(JoinPolicy.APPROVAL)), members, rulesOpen = true),
                "banned" to
                    ClubState(
                        CLUB,
                        ContentStates.loaded(
                            fakeClubView(
                                fakeClub(joinPolicy = JoinPolicy.OPEN, roles = null)
                                    .copy(viewer = ClubViewerState(member = false, roles = listOf(ClubRole.BANNED), banned = true)),
                            ),
                        ),
                        members,
                    ),
                "joinFailed" to
                    ClubState(
                        CLUB,
                        ContentStates.loaded(outsider(JoinPolicy.OPEN)),
                        members,
                        error = UiError(UiError.Kind.JoinClub, DataError.Network),
                    ),
                "limited" to
                    ClubState(
                        CLUB,
                        ContentStates.loaded(
                            fakeClubView(fakeClub(access = ClubAccess.LIMITED, roles = null), rules = false, cover = null),
                        ),
                    ),
                "private" to
                    ClubState(
                        CLUB,
                        ContentStates.loaded(
                            fakeClubView(
                                fakeClub(
                                    name = "lonepeak.clubs.example.com",
                                    sports = emptyList(),
                                    place = null,
                                    members = 0,
                                    visibility = ClubVisibility.PRIVATE,
                                    access = ClubAccess.UNAVAILABLE,
                                    roles = null,
                                ),
                                rules = false,
                                cover = null,
                                area = null,
                            ),
                        ),
                    ),
            )
}

/** The shared club pieces' gallery (clubs/club-page): rows in each role. */
object ClubPieceSamples {
    val rows: ImmutableList<ClubViewBasic>
        get() =
            persistentListOf(
                fakeClub(),
                fakeClub(
                    "did:plc:dirt",
                    "Draper Dirt",
                    listOf(SegmentSportGroup.RIDE),
                    place = null,
                    members = 1,
                    roles = listOf(ClubRole.MEMBER),
                ),
                fakeClub(
                    "did:plc:nordic",
                    "Wasatch Nordic",
                    listOf(SegmentSportGroup.NORDIC),
                    visibility = ClubVisibility.PRIVATE,
                    roles = null,
                ),
            )
}

object CreateClubSamples {
    private val draper = PlaceView("Draper, Utah", lat = 405_246_000, lng = -1_118_638_000, area = fakeClubArea)

    private fun form(name: String = "", handle: String = "") =
        CreateClubState(
            name = textFieldStateOf(name),
            handle = textFieldStateOf(handle),
            domain = ".clubs.example.com",
            about = textFieldStateOf(),
            placeSearch = PlaceSearchFields(query = textFieldStateOf()),
            pinName = textFieldStateOf(),
        )

    /** Filled in: a name, its handle, two sports and a home found by search, ready to create. */
    val filled: CreateClubState
        get() =
            form("Lone Peak Riders", "lone-peak-riders")
                .copy(
                    sports = persistentListOf(SegmentSportGroup.RIDE, SegmentSportGroup.RUN),
                    home = draper,
                    placeSearch =
                        PlaceSearchFields(
                            query = textFieldStateOf("draper"),
                            places = persistentListOf(draper, PlaceView("Draper, Virginia", lat = 371_540_000, lng = -807_340_000)),
                            attribution = "© OpenStreetMap contributors",
                        ),
                )

    /** Every state the form shows, each a getter so its text fields are new. */
    val all: Map<String, CreateClubState>
        get() =
            mapOf(
                "blank" to form(),
                "filled" to filled,
                "badHandle" to form("Lone Peak Riders", "Lone Peak!"),
                // A name reserved for an organization (identity/reserved-names): the warning under it, Create still offered.
                "reservedName" to
                    form("Specialized", "specialized")
                        .copy(sports = persistentListOf(SegmentSportGroup.RIDE), reservedName = "Specialized"),
                // A trail organization (clubs/trail-stewards), which may apply to look after trails once made.
                "organization" to filled.copy(kind = ClubKind.ORGANIZATION),
                // Edit profile: no handle or Access strip, both saved photos kept, Save in Create's place.
                "editing" to filled.copy(editing = true, keptAvatar = true, keptCover = true),
                // Edit profile where this device can't upload the club's photos yet: Sign in as the club first.
                "editingSignIn" to filled.copy(editing = true, keptAvatar = true, keptCover = true, needsClubSignIn = true),
                "pin" to
                    filled.copy(
                        homeMode = HomeMode.Pin,
                        home = null,
                        pinLat = 405_200_000,
                        pinLng = -1_118_600_000,
                        pinName = textFieldStateOf("Corner Canyon"),
                    ),
                "noPlaceSearch" to
                    filled.let {
                        it.copy(
                            placeSearch = it.placeSearch.copy(unavailable = true, places = persistentListOf()),
                            homeMode = HomeMode.Pin,
                            home = null,
                        )
                    },
                // Show members to anyone on, under the Access strip's choices.
                "membersShown" to filled.copy(membersShown = true),
                "creating" to filled.copy(creating = true),
                "failed" to filled.copy(error = UiError(UiError.Kind.CreateClub, DataError.Network)),
                "noHost" to form("Lone Peak Riders", "lone-peak-riders").copy(domain = null, hostUnavailable = true),
            )
}

/**
 * Invite people (clubs/club-invites, redesign-club-management D6): Alice's follows with nothing typed, a search for "da", and each reason a
 * row can't be invited: a member, invited already, no inbox.
 */
object ClubInvitePeopleSamples {
    private const val VIEWER = "did:plc:alice"
    private const val CLUB_NAME = "Lone Peak Riders"

    private fun state(query: String, results: PagedState<ProfileViewBasic, Unit>, message: String = "") =
        ClubInvitePeopleState(textFieldStateOf(query), textFieldStateOf(message), results, clubName = CLUB_NAME, viewer = VIEWER)

    /** The results through ui/content-loading's states, for a typed name. */
    val paged: Map<String, ClubInvitePeopleState>
        get() = pagedSamples(listOf(dana), Unit) { state("da", it) }

    private val dana = fakeProfileBasic(Did("did:plc:dana"))

    /** Alice's follows: Bob (mutual, a member), Dave (followed, invited), Erin (followed). */
    private val follows: List<ProfileViewBasic>
        get() = listOf(People.mutual, People.followed, People.requested)

    private val invited: ImmutableList<SentClubInvite>
        get() = persistentListOf(SentClubInvite(People.followed, "3linv1", Fixed.NOW))

    val all: Map<String, ClubInvitePeopleState>
        get() =
            mapOf(
                // Nothing typed: the people Alice follows, in their sections, one a member and one invited already.
                "follows" to state("", PagedStates.end(follows, Unit)).copy(members = persistentSetOf(Fixed.BOB.value), sent = invited),
                SampleKind.LOADED to
                    state("da", PagedStates.end(listOf(People.followed, dana), Unit), "Come ride with us on Saturday.")
                        .copy(sent = invited),
                "noFollows" to state("", PagedStates.end(emptyList(), Unit)),
                "none" to state("zz", PagedStates.end(emptyList(), Unit)),
                // Dana has no club inbox yet: her row says so in the action's place.
                "noInbox" to state("da", PagedStates.end(listOf(dana), Unit)).copy(noInbox = persistentSetOf(dana.did.value)),
                "inviting" to state("da", PagedStates.end(listOf(dana), Unit)).copy(busy = persistentSetOf(dana.did.value)),
                "failed" to
                    state("da", PagedStates.end(listOf(dana), Unit)).copy(error = UiError(UiError.Kind.InviteToClub, DataError.Network)),
                "noSession" to state("", PagedStates.end(emptyList(), Unit)).copy(canInvite = false, clubName = null),
            )
}

/**
 * Manage club (clubs/club-page, redesign-club-management): Alice's club as its owner sees it on People and on Club, an admin's and a
 * moderator's views, a failed save under its area, a long member list with its filter, the rule sheet and the hand-over picker.
 */
object ClubSettingsSamples {
    private const val VIEWER = "did:plc:alice"
    private const val MANY = 24

    private fun club(roles: List<String>) = fakeClubView(fakeClub(roles = roles))

    private val requests: ImmutableList<ClubJoinRequest>
        get() =
            persistentListOf(
                ClubJoinRequest(fakeProfileBasic(Did("did:plc:dana")), "I ride Corner Canyon most mornings.", Fixed.NOW),
                // No message: the card says "Wants to join".
                // No profile and no handle that resolves: "Unknown account" (dev/atproto-guidelines).
                ClubJoinRequest(
                    fakeProfileBasic(Did("did:plc:erin"), handle = Handle.INVALID.value, displayName = null),
                    null,
                    Fixed.NOW,
                ),
            )

    private val invites: ImmutableList<SentClubInvite>
        get() =
            persistentListOf(
                SentClubInvite(fakeProfileBasic(Did("did:plc:frank")), "3linv1", Fixed.NOW),
                SentClubInvite(fakeProfileBasic(Did("did:plc:gina")), "3linv2", Fixed.NOW),
            )

    /** Enough members for the filter field (from 20). */
    private val many: ImmutableList<ClubMemberView>
        get() =
            (ClubSamples.members +
                    (1..MANY).map {
                        ClubMemberView(
                            fakeProfileBasic(Did("did:plc:rider$it"), displayName = "Rider $it"),
                            roles = listOf(ClubRole.MEMBER),
                        )
                    })
                .toImmutableList()

    private fun state(roles: List<String>, content: (ClubView) -> ContentState<ClubView?> = { ContentStates.loaded(it) }) =
        club(roles).let { view ->
            ClubSettingsState(
                content = content(view),
                joinPolicy = view.basic.joinPolicy,
                requests = requests,
                members = ClubSamples.members,
                invites = invites,
                memberFilter = textFieldStateOf(""),
                rules = view.rules.toImmutableList(),
                ruleTitle = textFieldStateOf(""),
                ruleText = textFieldStateOf(""),
                discussionsOn = false.takeIf { ClubRole.MODERATOR !in roles },
                viewer = VIEWER,
            )
        }

    private val owner: List<String>
        get() = listOf(ClubRole.OWNER, ClubRole.MEMBER)

    private val admin: List<String>
        get() = listOf(ClubRole.ADMIN, ClubRole.MEMBER)

    val all: Map<String, ClubSettingsState>
        get() =
            mapOf(
                SampleKind.LOADING to state(owner) { ContentStates.loading(null) },
                SampleKind.FAILED to state(owner) { ContentStates.failed(null) },
                SampleKind.LOADED to state(owner),
                SampleKind.REFRESHING to state(owner) { ContentStates.refreshing(it) },
                SampleKind.REFRESH_FAILED to state(owner) { ContentStates.refreshFailed(it) },
            )

    /** The views by role and part, failures, no session as the club, the sheets and the hand-over. */
    val variants: Map<String, ClubSettingsState>
        get() =
            mapOf(
                // Club: the profile row, Access, Rules, Features and Ownership.
                "club" to state(owner).copy(part = ClubSettingsPart.Club),
                // An admin's Club view: no Access or Ownership.
                "adminClub" to state(admin).copy(part = ClubSettingsPart.Club),
                "admin" to state(admin),
                // A moderator sees People alone, with no control above it, and no member menus.
                "moderator" to state(listOf(ClubRole.MODERATOR, ClubRole.MEMBER)),
                "noRequests" to state(owner).copy(requests = persistentListOf(), invites = persistentListOf()),
                "revoking" to state(owner).copy(revoking = persistentSetOf("did:plc:frank")),
                "manyMembers" to state(owner).copy(members = many),
                "filtered" to state(owner).copy(members = many, memberFilter = textFieldStateOf("rider 1"), memberQuery = "rider 1"),
                // A failed save says why under its area, with the earlier value shown.
                "saveFailed" to
                    state(owner)
                        .copy(
                            part = ClubSettingsPart.Club,
                            error = UiError(UiError.Kind.SaveClub, DataError.Network),
                            errorArea = ClubSettingsArea.Access,
                        ),
                "noSession" to state(owner).copy(canAct = false),
                "ruleSheet" to
                    state(owner)
                        .copy(
                            part = ClubSettingsPart.Club,
                            ruleSheetOpen = true,
                            ruleTitle = textFieldStateOf("Ride on the right"),
                            ruleText = textFieldStateOf("Pass on the left and call it out."),
                        ),
                "choosingHandOver" to state(owner).copy(part = ClubSettingsPart.Club, choosingHandOver = true),
                "handOver" to state(owner).copy(part = ClubSettingsPart.Club).let { it.copy(handOverTo = it.members[2]) },
                "discussionsOn" to state(owner).copy(part = ClubSettingsPart.Club, discussionsOn = true),
                // Show members to anyone on; a Private club doesn't offer it.
                "membersShown" to state(owner).copy(part = ClubSettingsPart.Club, membersShown = true),
                "private" to state(owner).copy(part = ClubSettingsPart.Club, visibility = ClubVisibility.PRIVATE),
                // Clubs/club-moderation: People leads with the reports waiting, and a banned athlete's request is marked.
                "reportsWaiting" to state(listOf(ClubRole.MODERATOR, ClubRole.MEMBER)).copy(reportsWaiting = 3),
                "bannedRequest" to state(owner).copy(reportsWaiting = 1, banned = persistentSetOf("did:plc:erin")),
                // Clubs/delegated-verification: a club league's Verified organizations row, on the tall capture beside stewardship.
                "tall-verifies" to state(owner).copy(part = ClubSettingsPart.Club, vouchScope = VerifiedOrganizationsSamples.scope),
            ) +
                // Clubs/trail-stewards: an organization's Stewardship section in each state, and its domain setup sheet.
                ClubStewardSamples.sections.entries.associate { (name, section) ->
                    "stewardship-$name" to state(owner).copy(part = ClubSettingsPart.Club, stewardship = section)
                } +
                ClubStewardSamples.setups.entries.associate { (name, setup) ->
                    name to
                        state(owner)
                            .copy(
                                part = ClubSettingsPart.Club,
                                stewardship = ClubStewardSamples.sections.getValue("noDomain").copy(setup = setup),
                            )
                }
}

private const val METERS_PER_KM = 1_000L
private const val SECONDS_PER_MINUTE = 60L
