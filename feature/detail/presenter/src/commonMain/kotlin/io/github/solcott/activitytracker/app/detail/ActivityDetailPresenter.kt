package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.ActivityListEvent
import io.github.solcott.activitytracker.app.activitylist.rememberActivityListEventSink
import io.github.solcott.activitytracker.app.club.ClubEventScreen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.comments.CommentsScreen
import io.github.solcott.activitytracker.app.edit.EditActivityScreen
import io.github.solcott.activitytracker.app.gear.GearScreen
import io.github.solcott.activitytracker.app.interactions.CommentsPreview
import io.github.solcott.activitytracker.app.interactions.CommentsPreviewEvent
import io.github.solcott.activitytracker.app.interactions.rememberCommentChanges
import io.github.solcott.activitytracker.app.interactions.rememberCommentCountMoved
import io.github.solcott.activitytracker.app.interactions.rememberComments
import io.github.solcott.activitytracker.app.interactions.rememberLikesList
import io.github.solcott.activitytracker.app.invites.AddPeopleScreen
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.links.ShareLinks
import io.github.solcott.activitytracker.app.map.RouteMapScreen
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.media.MediaGalleryScreen
import io.github.solcott.activitytracker.app.mentions.mentionScreen
import io.github.solcott.activitytracker.app.moderation.rememberRevealed
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.profile.rememberApprovesFollowers
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.rememberOwnBlueskyPost
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberRetainedExtra
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.report.blockReported
import io.github.solcott.activitytracker.app.report.rememberReporting
import io.github.solcott.activitytracker.app.segment.CreateSegmentScreen
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.settings.TrainingZonesScreen
import io.github.solcott.activitytracker.app.settled
import io.github.solcott.activitytracker.app.site.CreateSiteScreen
import io.github.solcott.activitytracker.app.site.RouteScreen
import io.github.solcott.activitytracker.app.site.SiteScreen
import io.github.solcott.activitytracker.app.trim.TrimScreen
import io.github.solcott.activitytracker.app.ui.narrowerCategories
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityExporter
import io.github.solcott.activitytracker.data.activity.ActivityManager
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.BlueskyPosting
import io.github.solcott.activitytracker.data.activity.BlueskyPosts
import io.github.solcott.activitytracker.data.activity.CombineRules
import io.github.solcott.activitytracker.data.activity.CombineSuggestions
import io.github.solcott.activitytracker.data.activity.trim.TrimRules
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.clubs.RaceOptInRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.segments.OwnGroups
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.MIN_MEMBERS
import io.github.solcott.activitytracker.lexicon.app.SegmentBoard
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.visibilityOrPublic
import io.github.solcott.activitytracker.lexicon.formy.isSharedActivity
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

@CircuitInject(ActivityDetailScreen::class, SessionScope::class)
@Composable
fun ActivityDetailPresenter(
    screen: ActivityDetailScreen,
    navigator: Navigator,
    feed: FeedRepository,
    activities: ActivityRepository,
    profiles: ProfileRepository,
    localLikes: LocalLikes,
    manager: ActivityManager,
    exporter: ActivityExporter,
    units: UnitsRepository,
    suggestions: CombineSuggestions,
    blocks: BlockRepository,
    reports: ReportRepository,
    segmentEfforts: SegmentRepository,
    diveSites: SiteRepository,
    groups: OwnGroups,
    races: RaceOptInRepository,
    auth: AuthRepository,
    shareLinks: ShareLinks,
    bluesky: BlueskyPosting,
): ActivityDetailState {
    val uri = AtUri(screen.uri)
    var likeError by remember { mutableStateOf<UiError?>(null) }
    var blockError by remember { mutableStateOf<UiError?>(null) }
    // Retained with the page: the page's load is keyed on it.
    val reload = rememberReload()
    // Bumped when the activity loads only after waiting for the AppView to index it.
    var indexedLate by rememberRetained { mutableIntStateOf(0) }
    // The page's other loads restart with it, and once more when it was indexed late: the first time, the AppView had none of them.
    val extrasKey = reload.key + indexedLate
    var showLikes by remember { mutableStateOf(false) }
    val flights = rememberSingleFlight()
    // The viewer's own like toggles, laid over the loaded activity: the AppView only reflects them once Jetstream catches up.
    val likeOverrides by localLikes.overrides.collectAsState()

    // Retained, so coming back from a segment, a photo or a profile shows the page at once; a retry or a reload restarts it under the page.
    // An activity just written here (a combined one, or one just saved) isn't served until the AppView indexes it: it's asked for again.
    val content =
        produceRetainedContentState<ActivityView?>(null, reload.key) {
            feed.activityOutcome(uri).awaitIndexed(indexed = { indexedLate++ }) { justWritten(screen, feed) }
        }
    val activity = content.data
    // How far the viewer's comment actions, here or on the Comments screen, have moved the count since [activity] loaded: a reload's answer
    // counts them itself.
    val moves = rememberCommentCountMoved(uri, activity, feed.commentMoves)

    // An edit shows as soon as it's saved, and stays over the AppView's copy until Jetstream brings it there.
    val rewrite by remember(screen.uri) { feed.rewrites.observe(uri) }.collectAsState(null)

    val unitSystem by units.units.collectAsState()
    val charts = rememberCharts(uri, extrasKey, unitSystem, feed::streams)
    val segments = rememberSegments(uri, extrasKey, segmentEfforts)
    // Said on this page until the athlete leaves it.
    val segmentsCreated by segmentEfforts.createdFrom.collectAsState()
    DisposableEffect(screen.uri) { onDispose { segmentEfforts.dismissCreated(uri) } }
    val sitesCreated by diveSites.createdFrom.collectAsState()
    DisposableEffect(screen.uri) { onDispose { diveSites.dismissCreated(uri) } }
    // The block's first page, loaded again after each comment action on the Comments screen.
    val comments = rememberComments(uri, profiles.did, extrasKey + rememberCommentChanges(uri, feed.commentMoves), feed)
    // As served: the record without fields of narrower categories, and the details records of the tiers the viewer is admitted to.
    val served = activity?.let {
        shown(it, moves, rewrite?.let { r -> { a: ActivityView -> feed.rewrites.rewritten(a, r) } }, likeOverrides)
    }
    // As shown: every detail the viewer was served on the record, with what they weren't left out.
    val shown = remember(served) { served?.let { it.copy(record = it.effectiveRecord()) } }
    val isOwn = shown?.author?.did == profiles.did
    val managesRecord = managesRecord(isOwn, shown)
    val approvesFollowers = rememberApprovesFollowers(profiles, enabled = isOwn)
    // A visibility change saved on Edit returns at once; until the outbox sends it, the page says so. Only the owner queues moves.
    val visibilityWaiting by remember(uri) { manager.visibilityWaiting(uri) }.collectAsState(false)
    val sport = shown?.record?.sport
    val record = shown?.record
    val shownCharts =
        remember(sport, record?.dive, charts.charts, segments.liftEfforts) { chartsFor(record, charts.charts, segments.liftEfforts) }
    val sections = shown?.let { detailSections(it, shownCharts) } ?: persistentListOf()
    val narrower = narrowerCategories(served?.takeIf { managesRecord }, charts.streams)
    val pageContent = rememberPage(shown, shownCharts, narrower)
    val manage = rememberManage(activity.takeIf { managesRecord }, extrasKey, feed, manager, bluesky, navigator, flights) { reload.retry() }
    val dataSources = rememberDataSources(activity.takeIf { managesRecord }, extrasKey, manager, flights) { reload.retry() }
    val chartSources = remember(shown, sections) { chartSources(shown, sections) }
    val suggestion =
        rememberCombineSuggestion(
            served.takeIf { managesRecord },
            extrasKey,
            screen.suggestOnOpen,
            suggestions,
            manager,
            navigator,
            flights,
        )
    val ownRoute =
        rememberOwnRoute(
            activity?.uri?.takeIf { managesRecord },
            extrasKey,
            activities,
            flights,
            combined = activity?.record?.combined != null,
        )
    val ownCopy = rememberOwnCopy(activity?.takeIf { managesRecord }, manager, flights) { reload.retry() }
    val ownGroup = rememberOwnGroup(activity?.uri?.takeIf { managesRecord }, extrasKey, groups, flights)
    val formats = remember(ownRoute.track, charts.recorded, shown) { exportFormats(ownRoute.track, charts.recorded, shown?.record) }
    val export =
        rememberExport(shown?.takeIf { managesRecord }, extrasKey, formats, !charts.charts?.laps.isNullOrEmpty(), exporter, flights)

    // A like toggles as it does in a list, one at a time per activity.
    val likes = rememberActivityListEventSink(navigator, activities) { likeError = it }

    val reporting = rememberReporting(reports) { author, _ -> flights.blockReported(author, blocks) { blockError = it } }

    // The races the athlete's own activity finished, each with their choice to be shown on its results (segments/race-boards).
    val raceCards = rememberActivityRaces(shown, isOwn, races, auth, flights, navigator)

    // Post to Bluesky under Share, and the composer over the page (feed/bluesky-cross-post).
    val blueskyShare = rememberBlueskyShare(shown, managesRecord, bluesky)

    val view = rememberPageView()
    val lead = pageContent.lead

    val sink: (ActivityDetailEvent) -> Unit = { event ->
        val current = activity
        when (event) {
            ActivityDetailEvent.Back -> {
                navigator.pop()
            }

            ActivityDetailEvent.PostToBluesky,
            is ActivityDetailEvent.Composer -> blueskyShare.on(event)

            // Only a signed-out page asks (SharedActivityPresenter).
            is ActivityDetailEvent.AskSignIn -> Unit

            is ActivityDetailEvent.ToggleCard,
            is ActivityDetailEvent.OpenAllData,
            ActivityDetailEvent.CloseAllData -> view.on(event, lead, screen.uri, navigator)

            ActivityDetailEvent.Retry -> {
                reload.retry()
            }

            ActivityDetailEvent.OpenAuthor,
            is ActivityDetailEvent.OpenProfile,
            is ActivityDetailEvent.OpenMention,
            is ActivityDetailEvent.OpenActivity,
            ActivityDetailEvent.OpenTrainingZones,
            is ActivityDetailEvent.OpenGear,
            ActivityDetailEvent.Edit,
            ActivityDetailEvent.Combine,
            ActivityDetailEvent.AddRecording,
            ActivityDetailEvent.BringIn,
            ActivityDetailEvent.OpenMap,
            ActivityDetailEvent.CreateSegment,
            ActivityDetailEvent.CreateDiveSite,
            ActivityDetailEvent.CreateSpot,
            ActivityDetailEvent.Trim,
            ActivityDetailEvent.OpenDiveSite,
            is ActivityDetailEvent.OpenSite,
            is ActivityDetailEvent.OpenRoute,
            ActivityDetailEvent.OpenClubEvent,
            ActivityDetailEvent.OpenClubOfEvent,
            ActivityDetailEvent.AddPeople,
            is ActivityDetailEvent.OpenMedia -> navigator.open(event, screen.uri, current)

            is ActivityDetailEvent.SegmentOpened -> navigator.goTo(SegmentScreen(event.uri.value, boardOf(event.eBike, shown)))

            ActivityDetailEvent.ToggleLikesList -> {
                showLikes = !showLikes
            }

            ActivityDetailEvent.ToggleLike -> {
                likeError = null
                current?.let { likes(ActivityListEvent.ToggleLike(it)) }
            }

            is ActivityDetailEvent.OpenComments -> navigator.goTo(CommentsScreen(screen.uri, focus = event.focus))

            is ActivityDetailEvent.Delete,
            ActivityDetailEvent.DeleteBlueskyPost,
            ActivityDetailEvent.Ungroup,
            is ActivityDetailEvent.RemoveMember,
            ActivityDetailEvent.Split -> manage.on(event)

            is ActivityDetailEvent.ChooseSource,
            is ActivityDetailEvent.SetIncluded,
            ActivityDetailEvent.RetrySources -> dataSources.on(event)

            ActivityDetailEvent.CombineSuggested,
            ActivityDetailEvent.NotNowSuggestion,
            ActivityDetailEvent.DontCombineSuggestion -> suggestion.on(event)

            ActivityDetailEvent.HideStart,
            ActivityDetailEvent.HideEnd -> ownRoute.hide(event == ActivityDetailEvent.HideStart)

            is ActivityDetailEvent.Export -> export.export(event.format)

            ActivityDetailEvent.DownloadOriginal -> export.downloadOriginal()

            ActivityDetailEvent.ExportHandedOff -> export.handedOff()

            ActivityDetailEvent.ExportShareFailed -> export.shareFailed()

            ActivityDetailEvent.LeaveGroup,
            ActivityDetailEvent.RejoinGroup,
            ActivityDetailEvent.LeaveCopyGroup -> ownCopy.on(event, ownGroup)

            is ActivityDetailEvent.OpenRace,
            is ActivityDetailEvent.ShowOnResults,
            ActivityDetailEvent.SignInAgain -> raceCards.on(event)
        }
    }

    val revealed = rememberRevealed()
    val likesList = rememberLikesList(showLikes, uri, viewerGave = shown?.viewer?.like != null, feed, profiles)
    val page = shown?.let {
        ActivityDetailPage(
            activity = it,
            shareLink = shareLinks.of(ActivityDetailScreen(it.uri.value)),
            blueskyPost = blueskyShare.row,
            composer = blueskyShare.composer,
            comments =
                CommentsPreview.of(
                    it.commentCount,
                    comments.paging.items,
                    comments.sent,
                    profiles.did,
                    loading = comments.paging.loadingFirstPage,
                ) { e ->
                    sink(ActivityDetailEvent.OpenComments(focus = e == CommentsPreviewEvent.Compose))
                },
            viewerDid = profiles.did,
            isOwn = isOwn,
            likesList = likesList,
            likeError = likeError,
            blockError = blockError,
            eventSink = sink,
            charts = shownCharts,
            poolLength = poolLength(it.record.poolLength),
            chartsMissingZones = charts.missingZones(managesRecord),
            narrowerCategories = narrower,
            approvesFollowers = approvesFollowers,
            visibilityWaiting = visibilityWaiting,
            sections = sections,
            page = pageContent,
            manage = manage.state,
            route = shownRoute(it.record, ownRoute.map),
            canHideRouteEnds = ownRoute.canHide,
            zoneAdded = ownRoute.zoneAdded,
            routeError = ownRoute.error,
            export = export.state,
            dataSources = dataSources.state,
            chartSources = chartSources,
            combineSuggestion = suggestion.state,
            reporting = reporting,
            revealed = revealed,
            cardsSettled = charts.settled && segments.settled,
            segments = segments.runs,
            lifts = segments.lifts,
            tracks = segments.tracks,
            canCreateSegment = canCreateSegment(managesRecord, ownRoute, it.record),
            segmentCreated = uri in segmentsCreated,
            canCreateDiveSite = canCreateDiveSite(managesRecord, ownRoute, it.record, it.site),
            canCreateSpot = canCreateSpot(managesRecord, ownRoute, it.record, it.site),
            diveSiteCreated = uri in sitesCreated,
            // Offered once the streams answer: until then a workout's sets or a multisport's legs are unknown.
            canTrim =
                charts.answered &&
                    TrimRules.canTrim(it.record, isOwner = managesRecord, isCombinedMember = it.combinedInto != null, charts.streams?.data),
            partners = ownGroup.shown(it.group),
            ownGroup = ownGroup.offered(it.group),
            canAddPeople = managesRecord,
            isOwnCopy = ownCopy.isOwnCopy,
            leavingCopyGroup = ownCopy.leaving,
            copyGroupError = ownCopy.error,
            openCards = view.openCards,
            allData = view.allData,
            races = raceCards.cards,
            raceRefused = raceCards.refused,
            canChooseRace = raceCards.canChoose,
            raceError = raceCards.error,
        )
    }
    return ActivityDetailState(content.mapContent { page }, sink)
}

/** The owner's delete, ungroup, split and member removal: [state] is null on someone else's activity. */
private class Manage(
    val state: ActivityManage?,
    val delete: (withRecordings: Boolean, deletePost: Boolean) -> Unit,
    val ungroup: () -> Unit,
    val removeMember: (AtUri) -> Unit = {},
    val split: () -> Unit = {},
    val deletePost: () -> Unit = {},
) {
    fun on(event: ActivityDetailEvent) {
        when (event) {
            is ActivityDetailEvent.Delete -> delete(event.withRecordings, event.deletePost)
            ActivityDetailEvent.Ungroup -> ungroup()
            is ActivityDetailEvent.RemoveMember -> removeMember(event.uri)
            ActivityDetailEvent.Split -> split()
            ActivityDetailEvent.DeleteBlueskyPost -> deletePost()
            else -> Unit
        }
    }
}

/**
 * Deleting or ungrouping the signed-in athlete's own [activity] (null for someone else's). A recording loads the activity it records, to
 * tell whether the two are grouped alone. A delete leaves the screen; an ungroup stays and [reload]s it.
 */
@Composable
@Suppress("LongParameterList") // Injected collaborators.
private fun rememberManage(
    activity: ActivityView?,
    loadKey: Int,
    feed: FeedRepository,
    manager: ActivityManager,
    bluesky: BlueskyPosting,
    navigator: Navigator,
    flights: SingleFlight,
    reload: () -> Unit,
): Manage {
    val ownPost = rememberOwnBlueskyPost(activity, loadKey, bluesky)
    val postsPending by bluesky.pending.collectAsState(emptySet())
    var error by remember { mutableStateOf<UiError?>(null) }
    val recordingOf = activity?.record?.recordingOf
    val latestRecordingOf by rememberUpdatedState(recordingOf)
    // The main activity's recordings, this one among them; null until loaded, and when it fails, quietly: ungrouping waits for it.
    val siblings = remember {
        snapshotFlow { latestRecordingOf }.filterNotNull().distinctUntilChanged()
    }
        .produceRetainedContentState<AtUri, Int?>(null, loadKey) { main ->
            feed.activityOutcome(main).map { outcome -> outcome.mapData { it.recordings.orEmpty().size } }
        }
        .data
    val delete = ActivityDetailEvent.Delete::class
    val ungroup = ActivityDetailEvent.Ungroup
    val split = ActivityDetailEvent.Split
    val remove = ActivityDetailEvent.RemoveMember::class
    // Another app's copy at its rkey (feed/formy-mirror), which the delete confirmation names; quietly none when it can't be read.
    val otherApp =
        rememberRetainedExtra(activity?.uri, enabled = activity != null, clearOnFailure = true) {
            activity?.let { runSuspendCatching { manager.otherAppCopy(it) }.getOrNull() }
        }
    activity ?: return Manage(null, { _, _ -> }, {})
    val recordings = activity.recordings.orEmpty()
    val members = activity.record.combined?.members.orEmpty()
    val state =
        ActivityManage(
            otherRecordings = recordings.size,
            canUngroup = if (recordingOf == null) recordings.size == 1 else siblings == 1,
            members = members.size,
            canCombine = CombineRules.canCombine(activity),
            busy = flights.isRunning(delete) || flights.isRunning(ungroup) || flights.isRunning(split) || flights.isRunning(remove),
            error = error,
            otherAppCopy = otherApp != null,
            otherApp = otherApp?.host,
            blueskyPost = ownPost.post != null,
            canDeletePost = ownPost.canDelete,
            stillPosted =
                ownPost.post
                    ?.takeIf { activity.visibilityOrPublic != Visibility.PUBLIC && activity.uri.rkey !in postsPending }
                    ?.let(BlueskyPosts::webUrl),
        )
    return Manage(
        state,
        delete = { withRecordings, deletePost ->
            flights.launchAction(delete, UiError.Kind.DeleteActivity, { error = it }) {
                error = null
                manager.delete(activity, withRecordings)
                // The athlete chose to take the Bluesky post down too (feed/bluesky-cross-post); kept otherwise, as it's theirs.
                ownPost.deletable?.takeIf { deletePost }?.let { bluesky.delete(activity.uri, it) }
                navigator.pop()
            }
        },
        deletePost = {
            ownPost.deletable?.let { post ->
                flights.launchAction(ActivityDetailEvent.DeleteBlueskyPost, UiError.Kind.DeleteBlueskyPost, { error = it }) {
                    error = null
                    bluesky.delete(activity.uri, post)
                }
            }
        },
        ungroup = {
            if (state.canUngroup) {
                flights.launchAction(ungroup, UiError.Kind.UngroupActivity, { error = it }) {
                    error = null
                    val visibility = activity.visibilityOrPublic
                    if (recordingOf == null) manager.ungroup(recordings.single().uri, from = activity.uri, visibility)
                    else manager.ungroup(activity.uri, from = recordingOf, visibility)
                    reload()
                }
            }
        },
        removeMember = { member ->
            flights.launchAction(remove, UiError.Kind.SplitActivity, { error = it }) {
                error = null
                manager.removeMember(activity, member)
                // Taking out one of two members splits the combined activity, which is then gone.
                if (members.size - 1 < CombinedActivity.MIN_MEMBERS) navigator.pop() else reload()
            }
        },
        split = {
            flights.launchAction(split, UiError.Kind.SplitActivity, { error = it }) {
                error = null
                manager.split(activity)
                navigator.pop()
            }
        },
    )
}

/**
 * [charts] as an activity of [sport] shows them: a ski day's count its runs, and its lift laps take the names of the [lifts] they rode.
 * Null until both have loaded.
 */
internal fun chartsFor(record: ActivityRecord?, charts: ActivityCharts?, lifts: List<EffortView>): ActivityCharts? =
    if (record == null || charts == null) null
    else
        ChartsBuilder.withGasesOf(record.dive, ChartsBuilder.forSport(charts, record.sport)).let {
            it.copy(laps = namedLiftLaps(it.laps, lifts))
        }

/** The activity's charts, and the owner's control over who sees them. */
internal class Charts(
    val charts: ActivityCharts?,
    val streams: GetActivityStreams.Output?,
    /** Whether the streams have answered (none counts), so what they rule out (a trim of a workout with sets) is known. */
    val answered: Boolean = false,
    /** Whether their load has ended, answered or failed, so the page knows whether charts may still come. */
    val settled: Boolean = false,
) {
    /** Whether the activity has streams; null until they've answered. */
    val recorded: Boolean?
        get() = if (answered) charts != null else null

    /** The [own] activity has heart rate or power but no zones to split it into. */
    fun missingZones(own: Boolean): Boolean = own && charts?.missingZones() == true
}

/**
 * [activity]'s charts, reloaded with [loadKey] and retained with the page, from its streams merged from every tier the viewer is admitted
 * to, as [streams] reads them (the session's feed, or the anonymous read signed out). They're extra: without streams the activity shows
 * without them, and a failure keeps whatever was shown, quietly.
 */
@Composable
internal fun rememberCharts(
    activity: AtUri,
    loadKey: Int,
    units: UnitSystem,
    streams: suspend (AtUri) -> GetActivityStreams.Output?,
): Charts {
    val latestUnits by rememberUpdatedState(units)
    // The lap table is in the viewer's units, so a change of units rebuilds it.
    val loaded = remember {
        snapshotFlow { latestUnits }
    }
        .produceRetainedContentState<UnitSystem, Charts>(Charts(null, null), loadKey) { shownIn ->
            outcomeFlow {
                streams(activity).let { served ->
                    Charts(served?.let { ChartsBuilder.buildOffMain(it, shownIn) }, served, answered = true)
                }
            }
        }
    return loaded.data.let { Charts(it.charts, it.streams, it.answered, settled = loaded.settled) }
}

/** Heart rate or power without the zones to split it into. */
private fun ActivityCharts.missingZones(): Boolean =
    lines.any { it.kind == StreamKind.HeartRate } && heartRateZones == null ||
        lines.any { it.kind == StreamKind.Power } && powerZones == null

/**
 * The board type (`SegmentBoard`) a segment opened from [activity] shows first: the e-bike board for an [eBike] effort, else the sport of
 * the activity as shown, so a combined activity uses its own; null before it loads.
 */
private fun boardOf(eBike: Boolean, activity: ActivityView?): String? =
    if (eBike) SegmentBoard.E_BIKE else activity?.record?.let { SegmentBoard.of(it.sport, it.subSport) }

/** Goes where [event] leads from the activity at [uri]; [current] is the activity, once loaded. */
private fun Navigator.open(event: ActivityDetailEvent, uri: String, current: ActivityView?) {
    when (event) {
        ActivityDetailEvent.OpenAuthor -> current?.let { goTo(ProfileScreen(it.author.did.value)) }
        is ActivityDetailEvent.OpenProfile -> goTo(ProfileScreen(event.did.value))
        is ActivityDetailEvent.OpenMention -> mentionScreen(event.target)?.let(::goTo)
        is ActivityDetailEvent.OpenActivity -> goTo(ActivityDetailScreen(event.uri.value))
        ActivityDetailEvent.OpenTrainingZones -> goTo(TrainingZonesScreen)
        is ActivityDetailEvent.OpenGear -> goTo(GearScreen(event.uri))
        ActivityDetailEvent.Edit -> goTo(EditActivityScreen(uri))
        is ActivityDetailEvent.OpenMedia -> goTo(MediaGalleryScreen(uri, event.index))
        ActivityDetailEvent.OpenMap -> goTo(RouteMapScreen(uri))
        ActivityDetailEvent.CreateSegment -> goTo(CreateSegmentScreen(uri))
        ActivityDetailEvent.CreateDiveSite -> goTo(CreateSiteScreen(uri))
        ActivityDetailEvent.CreateSpot -> goTo(CreateSiteScreen(uri, spot = true))
        ActivityDetailEvent.Trim -> goTo(TrimScreen(uri = uri))
        ActivityDetailEvent.OpenDiveSite -> current?.site?.let { goTo(SiteScreen(it.uri.value)) }
        is ActivityDetailEvent.OpenSite -> goTo(SiteScreen(event.uri.value))
        is ActivityDetailEvent.OpenRoute -> goTo(RouteScreen(event.uri.value))
        ActivityDetailEvent.OpenClubEvent ->
            current?.clubEvent?.let { linked -> linked.uri.rkey?.let { goTo(ClubEventScreen(linked.club.value, it)) } }
        ActivityDetailEvent.OpenClubOfEvent -> current?.clubEvent?.let { goTo(ClubScreen(it.club.value)) }
        ActivityDetailEvent.AddPeople -> goTo(AddPeopleScreen(uri))
        ActivityDetailEvent.Combine -> goTo(CombinePickerScreen(uri))
        ActivityDetailEvent.AddRecording -> goTo(ImportActivityScreen(combineInto = uri))
        ActivityDetailEvent.BringIn -> goTo(ImportActivityScreen(shared = uri))
        else -> Unit
    }
}

/**
 * Whether the viewer's owner tools apply to [shown]: their own activity, but not another app's record shown as theirs
 * (feed/formy-activities), which is theirs but not ours to change, so nothing here edits or deletes it (feed/formy-adoption).
 */
private fun managesRecord(isOwn: Boolean, shown: ActivityView?): Boolean = isOwn && shown != null && !shown.uri.isSharedActivity
