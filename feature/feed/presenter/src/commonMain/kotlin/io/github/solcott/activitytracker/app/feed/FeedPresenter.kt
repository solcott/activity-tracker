package io.github.solcott.activitytracker.app.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.rememberActivityListEventSink
import io.github.solcott.activitytracker.app.club.ClubEventScreen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.feedfilter.FeedFilter
import io.github.solcott.activitytracker.app.feedfilter.FeedFilterScreen
import io.github.solcott.activitytracker.app.goals.GoalGlance
import io.github.solcott.activitytracker.app.goals.GoalsScreen
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.moderation.rememberRevealed
import io.github.solcott.activitytracker.app.onboarding.OnboardingScreen
import io.github.solcott.activitytracker.app.people.BlueskyGlimpse
import io.github.solcott.activitytracker.app.posts.rememberPostEventSink
import io.github.solcott.activitytracker.app.posts.rememberQuoting
import io.github.solcott.activitytracker.app.profile.rememberBlueskyGlimpse
import io.github.solcott.activitytracker.app.profile.rememberRowFollows
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.record.RecordScreen
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.report.blockReported
import io.github.solcott.activitytracker.app.report.rememberReporting
import io.github.solcott.activitytracker.app.search.AthleteSearchScreen
import io.github.solcott.activitytracker.app.search.SearchHandoff
import io.github.solcott.activitytracker.app.shell.ShellAddKind
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.uploads.UploadsScreen
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.AthleteWeek
import io.github.solcott.activitytracker.data.activity.UploadQueue
import io.github.solcott.activitytracker.data.activity.UploadSummary
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feed.QuotePosts
import io.github.solcott.activitytracker.data.goals.GoalCelebrations
import io.github.solcott.activitytracker.data.goals.GoalRepository
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.profile.BlueskyFollows
import io.github.solcott.activitytracker.data.profile.BlueskySuggestionsDismissal
import io.github.solcott.activitytracker.data.profile.OnboardingCheck
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.segments.GroupChoice
import io.github.solcott.activitytracker.data.segments.GroupPrefsRepository
import io.github.solcott.activitytracker.data.segments.SegmentNames
import io.github.solcott.activitytracker.data.segments.SegmentPrefsRepository
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.TimelineItem
import io.github.solcott.activitytracker.lexicon.app.metPeriod
import io.github.solcott.activitytracker.location.LocationTracker
import io.github.solcott.activitytracker.textfield.clearText
import io.github.solcott.dataresult.Origin
import io.github.solcott.dataresult.Outcome
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentState
import io.github.solcott.uistate.hasLoaded
import kotlin.time.Clock
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.datetime.todayIn

@CircuitInject(FeedScreen::class, SessionScope::class)
@Composable
@Suppress("CyclomaticComplexMethod") // One branch per feed event.
fun FeedPresenter(
    navigator: Navigator,
    feed: FeedRepository,
    activities: ActivityRepository,
    profiles: ProfileRepository,
    locationTracker: LocationTracker,
    clock: Clock,
    segmentPrefs: SegmentPrefsRepository,
    groupPrefs: GroupPrefsRepository,
    uploads: UploadQueue,
    names: SegmentNames,
    reports: ReportRepository,
    blocks: BlockRepository,
    quotes: QuotePosts,
    goals: GoalRepository,
    celebrations: GoalCelebrations,
    unitsRepository: UnitsRepository,
    athleteWeek: AthleteWeek,
    clubs: ClubRepository,
    clubEvents: ClubEventRepository,
    searchHandoff: SearchHandoff,
    onboarding: OnboardingCheck,
    bluesky: BlueskyFollows,
    blueskyDismissal: BlueskySuggestionsDismissal,
    mentions: OwnTextMentions,
): FeedState {
    val viewerDid = profiles.did.value
    // Retained, so the scope and filter survive opening an activity and coming back.
    var scope by rememberRetained { mutableStateOf(FeedScope.Following) }
    var filter by rememberRetained { mutableStateOf(FeedFilter.Default) }
    // The control owns the live filter, so clearing from outside it re-seeds it with a new screen.
    var filterScreen by rememberRetained { mutableStateOf(FeedFilterScreen(filter)) }
    val zone = remember { TimeZones.device() }
    val query = remember(filter) { filter.toActivityFilter(clock.todayIn(zone), zone) }
    val mine = scope == FeedScope.Mine
    val uploadSummary by uploads.summary.collectAsState(UploadSummary())
    var error by remember { mutableStateOf<UiError?>(null) }
    // Retained with the screen, so coming back after a refresh neither restarts the load nor sends own writes again.
    val refresh = rememberReload()
    var syncedFor by rememberRetained { mutableIntStateOf(-1) }
    val flights = rememberSingleFlight()
    // Keyed by the query, so a new filter starts from its own cache instead of showing the last filter's activities. A refresh restarts
    // the stream under the same state, so the activities stay listed while it runs and after it fails.
    val content =
        key(mine, query) {
            // The refresh this query's load last got an answer for. Coming back to the screen starts the producer again, and a load
            // always asks the AppView, so one already answered reads only the cache.
            var answeredFor by rememberRetained { mutableIntStateOf(-1) }
            produceRetainedContentState<ImmutableList<TimelineItem>>(persistentListOf(), refresh.key) {
                val reload = refresh.key
                val outcomes =
                    if (answeredFor == reload) {
                        feed.feedCache(mine, viewerDid, query)
                    } else {
                        feed
                            .feedOutcomes(mine, viewerDid, query) {
                                // The athlete's own writes go on the first load and on an explicit refresh, not on every filter change;
                                // an import's are left to the pacer, so the feed never waits for them (data/outbox).
                                if (syncedFor != reload) {
                                    activities.syncOwn()
                                    syncedFor = reload
                                }
                            }
                            // A failed load is tried again on coming back; an answered one isn't.
                            .onEach { if (it is Outcome.Data && it.origin == Origin.Network) answeredFor = reload }
                    }
                outcomes
                    // The athlete's votes on posts' proposals show at once (feed/posts).
                    .combine(names.changes) { outcome, _ -> outcome.mapData { items -> items.map(names::withChanges).toImmutableList() } }
            }
        }
    val activityEvents = rememberActivityListEventSink(navigator, activities) { error = it }
    val reporting = rememberReporting(reports) { author, _ -> flights.blockReported(author, blocks) { error = it } }
    val quoting = rememberQuoting(quotes, mentions) { error = it }
    val postEvents = rememberPostEventSink(navigator, names, activities, reporting, quoting) { error = it }
    // Asked once: answering saves the setting, which hides the card here and on every device. A failed save leaves it to ask again.
    var askSegments by remember { mutableStateOf(false) }
    // The same for grouping, shown only once the segments card is answered, so the two never ask at once.
    var askGroups by remember { mutableStateOf(false) }

    // Apart from the feed load, which mustn't wait on them, and from each other: each is best effort and slow for a long history.
    LaunchedEffect(Unit) {
        launch { activities.repairZones() }
        launch { activities.repairRoutes() }
        launch { askSegments = segmentPrefs.shouldAsk() }
        launch { askGroups = groupPrefs.shouldAsk() }
    }

    // A new athlete from Bluesky starts with onboarding over the feed (profile/onboarding), asked once a session: retained, so
    // coming back to the feed doesn't ask again, and a failed read answers no until the next session.
    var onboardingAsked by rememberRetained { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (onboardingAsked) return@LaunchedEffect
        onboardingAsked = true
        if (onboarding.shouldOpen()) navigator.goTo(OnboardingScreen)
    }

    // The athlete's own goals in progress head their Following feed (goals/goals-page); best effort, so a failure shows no tiles.
    val goalChanges by goals.changes.collectAsState()
    val units by unitsRepository.units.collectAsState()
    val ownGoals by
        produceState(OwnGoals(), scope, refresh.key, goalChanges) {
            value =
                if (scope != FeedScope.Following) OwnGoals() else runSuspendCatching { loadGoals(goals, celebrations) }.getOrDefault(value)
        }
    // Marked here as well as on the device, so a load already under way can't bring a moment back.
    var metPlayed by remember { mutableStateOf(emptySet<Pair<String, String?>>()) }
    val glance =
        GoalGlance(
            ownGoals.goals,
            isOwn = true,
            today = goals.today(),
            units = units,
            celebrating =
                ownGoals.goals.filter { it.uri in ownGoals.due && it.metMoment !in metPlayed }.map { it.uri.value }.toImmutableSet(),
        )

    // The feed is only ever the athlete's own (both scopes), so it always carries their week (ui/app-shell).
    val week by athleteWeek.week.collectAsState()
    val revealed = rememberRevealed()
    val side = rememberFeedSide(clubs, clubEvents)
    // Under the empty Following feed's message (graph/bluesky-suggestions): read only once it's empty and unfiltered.
    val blueskyGlimpse =
        rememberBlueskyGlimpse(
            navigator,
            bluesky,
            blueskyDismissal,
            rememberRowFollows(profiles) { error = it },
            limit = BlueskyGlimpse.IN_FEED,
            enabled = scope == FeedScope.Following && !filter.isNarrowed && content.hasLoaded && content.data.isEmpty(),
        )
    return FeedState(
        content,
        error,
        uploadSummary,
        viewerDid,
        locationTracker.isSupported,
        scope,
        Scopes,
        filter,
        filterScreen,
        revealed,
        askSegments,
        askGroups = askGroups && !askSegments,
        reporting = reporting,
        quote = quoting.fields,
        goals = glance,
        week = week,
        side = side.state,
        bluesky = blueskyGlimpse,
    ) { event ->
        when (event) {
            FeedEvent.OpenGoals -> navigator.goTo(GoalsScreen(viewerDid))

            is FeedEvent.OpenGoal -> navigator.goTo(glance.screenFor(event.uri))

            is FeedEvent.GoalMetPlayed -> {
                val goal = ownGoals.goals.firstOrNull { it.uri.value == event.uri }
                if (goal != null && goal.metMoment !in metPlayed) {
                    metPlayed = metPlayed + goal.metMoment
                    // Best effort: unsaved, it plays once more on the next visit.
                    flights.launch("goalMetPlayed ${event.uri}") { runSuspendCatching { celebrations.played(goal) } }
                }
            }

            FeedEvent.Refresh -> {
                refresh.retry()
                side.retry()
                // The athlete's week reads the AppView again too (goals/athlete-week); it keeps the last week if that fails.
                flights.launch("athleteWeek") { athleteWeek.refresh() }
            }

            is FeedEvent.SetScope -> {
                scope = event.scope
            }

            is FeedEvent.FilterChanged -> {
                filter = event.filter
            }

            FeedEvent.ClearFilters -> {
                // One snapshot, so the feed never shows the cleared filter with the old control.
                Snapshot.withMutableSnapshot {
                    filter = FeedFilter.Default
                    // A new generation: a screen equal to the last would keep the control, and its narrowed chips.
                    filterScreen = FeedFilterScreen(FeedFilter.Default, filterScreen.generation + 1)
                }
            }

            is FeedEvent.Activity -> {
                activityEvents(event.event)
            }

            is FeedEvent.Post -> {
                postEvents(event.event)
            }

            is FeedEvent.OpenImportBatch -> {
                val author = event.card.author
                navigator.goTo(ImportBatchScreen(author.did.value, event.card.batch, author.shownName))
            }

            FeedEvent.Record -> {
                navigator.goTo(RecordScreen)
            }

            FeedEvent.AddManual -> {
                navigator.goTo(ManualActivityScreen)
            }

            FeedEvent.Import -> {
                navigator.goTo(ImportActivityScreen())
            }

            is FeedEvent.Add -> {
                navigator.goTo(
                    when (event.kind) {
                        ShellAddKind.Record -> RecordScreen
                        ShellAddKind.Manual -> ManualActivityScreen
                        ShellAddKind.Import -> ImportActivityScreen()
                    },
                )
            }

            FeedEvent.OpenUploads -> {
                navigator.goTo(UploadsScreen)
            }

            is FeedEvent.AnswerSegments -> {
                flights.launchAction(FeedEvent.AnswerSegments::class, UiError.Kind.SaveSettings, { error = it }) {
                    segmentPrefs.save(event.on)
                    askSegments = false
                }
            }

            is FeedEvent.SideShown -> side.shown(event.shown)

            FeedEvent.RetrySide -> side.retry()

            FeedEvent.Find -> {
                val query = side.state.find.text.trim().toString()
                if (query.isNotEmpty()) {
                    searchHandoff.handOff(query)
                    side.state.find.clearText()
                    navigator.goTo(AthleteSearchScreen)
                }
            }

            FeedEvent.OpenFind -> navigator.goTo(AthleteSearchScreen)

            is FeedEvent.OpenEvent -> ClubEventScreen.of(event.uri)?.let(navigator::goTo)

            is FeedEvent.OpenClub -> navigator.goTo(ClubScreen(event.did))

            is FeedEvent.AnswerGroups -> {
                if (event.choice != GroupChoice.NEVER_ASKED) {
                    flights.launchAction(FeedEvent.AnswerGroups::class, UiError.Kind.SaveSettings, { error = it }) {
                        groupPrefs.save(event.choice)
                        askGroups = false
                    }
                }
            }
        }
    }
}

/** Every scope, until clubs make the list the viewer's. */
private val Scopes = FeedScope.entries.toImmutableList()

/** The athlete's own goals as last loaded, and those whose met moment is still to play ([GoalCelebrations.due]). */
private class OwnGoals(val goals: ImmutableList<GoalView> = persistentListOf(), val due: Set<AtUri> = emptySet())

/** Reads the athlete's goals, then which to celebrate; with that unreadable, met goals just show as met. */
private suspend fun loadGoals(goals: GoalRepository, celebrations: GoalCelebrations): OwnGoals {
    val loaded = goals.goals(goals.did.value)
    return OwnGoals(loaded.toImmutableList(), runSuspendCatching { celebrations.due(loaded) }.getOrDefault(emptySet()))
}

/** This goal in the period it is met in: what a met moment plays once for. */
private val GoalView.metMoment: Pair<String, String?>
    get() = uri.value to metPeriod
