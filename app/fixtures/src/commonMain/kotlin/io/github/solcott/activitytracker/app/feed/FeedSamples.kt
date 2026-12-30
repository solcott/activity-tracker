package io.github.solcott.activitytracker.app.feed

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.ActivityCardSamples
import io.github.solcott.activitytracker.app.club.ClubsHomeSamples
import io.github.solcott.activitytracker.app.feedfilter.FeedFilter
import io.github.solcott.activitytracker.app.feedfilter.FeedFilterSamples
import io.github.solcott.activitytracker.app.feedfilter.FeedFilterScreen
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.fakeActivity
import io.github.solcott.activitytracker.app.fixtures.fakeActivityRecord
import io.github.solcott.activitytracker.app.fixtures.fakeAdoptedPost
import io.github.solcott.activitytracker.app.fixtures.fakeGroupPartner
import io.github.solcott.activitytracker.app.fixtures.fakePost
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.fixtures.fakeQuote
import io.github.solcott.activitytracker.app.fixtures.fakeQuoteOfQuote
import io.github.solcott.activitytracker.app.fixtures.fakeRepostedPost
import io.github.solcott.activitytracker.app.fixtures.fakeUnavailableQuote
import io.github.solcott.activitytracker.app.goals.goalGlance
import io.github.solcott.activitytracker.app.goals.goalGlanceMet
import io.github.solcott.activitytracker.app.report.Reporting
import io.github.solcott.activitytracker.app.search.BlueskySuggestionsSamples
import io.github.solcott.activitytracker.app.week.YourWeekSamples
import io.github.solcott.activitytracker.data.activity.UploadSummary
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.CardRoute
import io.github.solcott.activitytracker.lexicon.app.GoalMet
import io.github.solcott.activitytracker.lexicon.app.ImportCardView
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SportCount
import io.github.solcott.activitytracker.lexicon.app.TimelineItem
import io.github.solcott.uistate.ContentState
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

object FeedSamples {
    private val weeklyDistance = GoalMet(kind = "volume", measure = "distance", every = "week")

    val activities: ImmutableList<ActivityView> =
        persistentListOf(
            // Done with Carol (feed/group-activities).
            fakeActivity().copy(group = listOf(fakeGroupPartner())),
            fakeActivity(
                rkey = "3kactivity2",
                author = fakeProfileBasic(Fixed.BOB),
                record =
                    fakeActivityRecord(
                        sport = Sport.RUN,
                        title = "Lunch Run",
                        distance = 8_200,
                        movingTime = 2_460,
                        elevationGain = 60,
                        device = "Activity Tracker for Android",
                    ),
                likeCount = 0,
                commentCount = 0,
            ),
        )

    /** Bob's history, imported as one batch: 312 activities over seven years (feed/import-cards). */
    val importCard: ImportCardView =
        ImportCardView(
            author = fakeProfileBasic(Fixed.BOB),
            batch = "3m5abcdefghij",
            count = 312,
            earliestStartedAt = Fixed.NOW - (7 * 365).days,
            latestStartedAt = Fixed.NOW - 30.days,
            sports = listOf(SportCount(Sport.RIDE, count = 201), SportCount(Sport.RUN, count = 98), SportCount(Sport.SWIM, count = 13)),
            distance = 14_380_000,
            routes = List(4) { CardRoute(Fixed.POLYLINE) },
            postedAt = Fixed.NOW - 2.hours,
        )

    private val items: ImmutableList<TimelineItem> = activities.toImmutableList()

    /** The wide feed's side column as it loads: the next three events across alice's three clubs (feed/feed-cards). */
    val side: FeedSide
        get() =
            FeedSide(
                upcoming = ContentStates.loaded(ClubsHomeSamples.comingUp),
                clubs = ContentStates.loaded(ClubsHomeSamples.comingUp.map { it.club }.distinctBy { it.did }.toImmutableList()),
            )

    /** Her clubs have nothing coming up. */
    val sideNoEvents: FeedSide
        get() = side.copy(upcoming = ContentStates.loaded(persistentListOf()))

    /** She belongs to no club: the column holds only Find athletes. */
    val sideNoClubs: FeedSide
        get() = FeedSide(upcoming = ContentStates.loaded(persistentListOf()), clubs = ContentStates.loaded(persistentListOf()))

    /** Coming up failed to load. */
    val sideFailed: FeedSide
        get() = side.copy(upcoming = ContentStates.failed(persistentListOf()))

    private fun state(content: ContentState<ImmutableList<TimelineItem>>) =
        FeedState(
            content = content,
            error = null,
            viewerDid = Fixed.ALICE.value,
            canRecord = true,
            scope = FeedScope.Following,
            scopes = persistentListOf(FeedScope.Following, FeedScope.Mine),
            filter = FeedFilter.Default,
            filterScreen = FeedFilterScreen(),
            week = YourWeekSamples.full,
            side = side,
            eventSink = {},
        )

    val loading: FeedState
        get() = state(ContentStates.loading(persistentListOf()))

    val failed: FeedState
        get() = state(ContentStates.failed(persistentListOf()))

    /** Nothing to list yet, so nothing this week either: the Your week card folded (ui/app-shell). */
    val empty: FeedState
        get() = state(ContentStates.loaded(persistentListOf())).copy(week = YourWeekSamples.folded)

    val loaded: FeedState
        get() = state(ContentStates.loaded(items))

    /** Loaded, on Monday morning before any activity: the Your week card folded to one line (ui/app-shell). */
    val weekFolded: FeedState
        get() = state(ContentStates.loaded(items)).copy(week = YourWeekSamples.folded)

    val refreshing: FeedState
        get() = state(ContentStates.refreshing(items))

    val refreshFailed: FeedState
        get() = state(ContentStates.refreshFailed(items))

    /** Loaded, with Bob's import as one card above two activities. */
    val imported: FeedState
        get() =
            state(
                ContentStates.loaded(
                    persistentListOf(
                        importCard,
                        activities[0],
                        activities[1],
                    ),
                ),
            )

    /** Loaded, with Bob's shared proposal the viewer may vote on and an adopted one above and between the activities (feed/posts). */
    val posts: FeedState
        get() =
            state(
                    ContentStates.loaded(
                        persistentListOf(
                            fakePost(),
                            activities[0],
                            fakeAdoptedPost(),
                            activities[1],
                        ),
                    ),
                )
                .copy(reporting = Reporting(available = true))

    /** Loaded, with Carol's post in the timeline through Bob's repost, above an activity (feed/reposts). */
    val reposted: FeedState
        get() =
            state(ContentStates.loaded(persistentListOf(fakeRepostedPost(), activities[0]))).copy(reporting = Reporting(available = true))

    /** Loaded, with quotes (feed/quote-posts): of a shared proposal, of another quote, and of a post that's gone. */
    val quotes: FeedState
        get() =
            state(
                    ContentStates.loaded(
                        persistentListOf(
                            fakeQuote(),
                            fakeQuoteOfQuote(),
                            fakeUnavailableQuote(),
                        ),
                    ),
                )
                .copy(reporting = Reporting(available = true))

    /**
     * Loaded, with a recording, 950 imported activities and 3 other changes uploading, and two changes the server refused (data/outbox).
     */
    val unsent: FeedState
        get() = state(ContentStates.loaded(items)).copy(uploads = UploadSummary(own = 1, imported = 950, other = 3, refused = 2))

    /** Loaded, with 3,000 imported activities waiting out the server's rate limit until 3:40 PM (data/outbox). */
    val paused: FeedState
        get() =
            state(ContentStates.loaded(items))
                .copy(uploads = UploadSummary(imported = 3000, serverPausedUntil = Fixed.NOW + 3.hours + 40.minutes))

    /** Loaded, asking once whose activities the athlete's may be grouped with (feed/group-activities). */
    val askingGroups: FeedState
        get() = state(ContentStates.loaded(items)).copy(askGroups = true)

    /**
     * The timeline over two days under day headers (feed/feed-cards): today a ride with its route and photos, a proposal post and a
     * treadmill run's splits; yesterday a dive's depth, then a strength session from a later day (today) that its feed position lists after
     * the dive, which stays under Yesterday rather than opening a day the list has passed (feed/timeline-order).
     */
    val days: FeedState
        get() =
            state(
                    ContentStates.loaded(
                        persistentListOf(
                            ActivityCardSamples.mosaic,
                            fakePost(),
                            ActivityCardSamples.splits,
                            ActivityCardSamples.depth.copy(
                                record = ActivityCardSamples.depth.record.copy(startedAt = Fixed.STARTED_AT - 1.days),
                            ),
                            ActivityCardSamples.strength.copy(
                                record = ActivityCardSamples.strength.record.copy(startedAt = Fixed.STARTED_AT - 1.hours),
                            ),
                        ),
                    ),
                )
                .copy(reporting = Reporting(available = true))

    val all: Map<String, FeedState>
        get() =
            mapOf(
                SampleKind.LOADING to loading,
                SampleKind.FAILED to failed,
                SampleKind.EMPTY to empty,
                SampleKind.LOADED to loaded,
                SampleKind.REFRESHING to refreshing,
                SampleKind.REFRESH_FAILED to refreshFailed,
                "unsent" to unsent,
                "paused" to paused,
                "imported" to imported,
                "posts" to posts,
                "reposted" to reposted,
                "quotes" to quotes,
                "askingGroups" to askingGroups,
                "days" to days,
                "weekFolded" to weekFolded,
            )

    /**
     * States beyond the shared samples, which the native feed's previews and snapshots draw too: the Mine scope, a filter that left
     * nothing, a phone that can't record, the segments prompt, a failed action over the list, and a server pause ending tomorrow.
     */
    val variants: Map<String, FeedState>
        get() =
            mapOf(
                "mine" to loaded.copy(scope = FeedScope.Mine),
                // A run that met one goal, and one that met two (goals/goal-met-marks).
                "goalsMet" to
                    state(
                        ContentStates.loaded(
                            persistentListOf(
                                activities[1].copy(goalsMet = listOf(weeklyDistance)),
                                activities[0].copy(goalsMet = listOf(weeklyDistance, GoalMet(kind = "sessions", every = "month"))),
                            ),
                        ),
                    ),
                // The athlete's goals in progress as tiles at the head of their Following feed (goals/goals-page).
                "goals" to loaded.copy(goals = goalGlance()),
                // With two marks, whose tiles have no bar (goals/goal-marks).
                "goalMarks" to loaded.copy(goals = goalGlance(withMarks = true)),
                // Goals met this period, still: their moment has played.
                "goalTilesMet" to loaded.copy(goals = goalGlanceMet()),
                "goalClub" to loaded.copy(goals = goalGlance(withClub = true)),
                // The filter of the bar's own narrowed sample, which the native snapshots draw over it.
                "emptyFiltered" to
                    empty.copy(
                        filter = FeedFilterSamples.narrowed.filter,
                        filterScreen = FeedFilterScreen(FeedFilterSamples.narrowed.filter),
                    ),
                "emptyManualOnly" to empty.copy(canRecord = false),
                // A new athlete's empty Following feed with people they follow on Bluesky (graph/bluesky-suggestions).
                "emptyBluesky" to empty.copy(bluesky = BlueskySuggestionsSamples.glimpse),
                "askingSegments" to loaded.copy(askSegments = true),
                "actionFailed" to loaded.copy(error = UiError(UiError.Kind.SaveSettings, null)),
                // The wide feed's side column (feed/feed-cards): nothing coming up, no clubs, and Coming up failed.
                "sideNoEvents" to loaded.copy(side = sideNoEvents),
                "sideNoClubs" to loaded.copy(side = sideNoClubs),
                "sideFailed" to loaded.copy(side = sideFailed),
                "pausedTomorrow" to
                    state(ContentStates.loaded(items))
                        .copy(uploads = UploadSummary(own = 2, importsPaused = true, serverPausedUntil = Fixed.NOW + 20.hours)),
            )
}
