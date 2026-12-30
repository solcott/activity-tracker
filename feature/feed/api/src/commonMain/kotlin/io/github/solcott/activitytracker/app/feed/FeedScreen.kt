package io.github.solcott.activitytracker.app.feed

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.ContentShown
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.ActivityListEvent
import io.github.solcott.activitytracker.app.feedfilter.FeedFilter
import io.github.solcott.activitytracker.app.feedfilter.FeedFilterScreen
import io.github.solcott.activitytracker.app.goals.GoalGlance
import io.github.solcott.activitytracker.app.moderation.Revealed
import io.github.solcott.activitytracker.app.people.BlueskyGlimpse
import io.github.solcott.activitytracker.app.posts.PostEvent
import io.github.solcott.activitytracker.app.posts.QuoteFields
import io.github.solcott.activitytracker.app.report.Reporting
import io.github.solcott.activitytracker.app.shell.ShellAddKind
import io.github.solcott.activitytracker.data.activity.UploadSummary
import io.github.solcott.activitytracker.data.activity.WeekSummary
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.segments.GroupChoice
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ImportCardView
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.RepostedPostView
import io.github.solcott.activitytracker.lexicon.app.TimelineItem
import io.github.solcott.activitytracker.lexicon.app.UpcomingClubEvent
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.hasLoaded
import io.github.solcott.uistate.isLoading
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

@CircuitSerializable(SessionScope::class) data object FeedScreen : Screen

/** Whose activities the feed shows, picked from its title. Clubs will make this a sealed type, with the presenter listing the viewer's. */
enum class FeedScope {
    /** Athletes the viewer follows, plus the viewer's own. */
    Following,

    /** Only the viewer's own. */
    Mine,
}

@Immutable
data class FeedState(
    /**
     * The feed's activities and, on the unfiltered Following feed, import cards (feed/import-cards) and posts (feed/posts) in their places,
     * with whether a refresh is in flight or failed.
     */
    val content: ContentState<ImmutableList<TimelineItem>>,
    /** An action that failed (a like, the segments answer); load failures are [content]'s. */
    val error: UiError?,
    /**
     * What is uploading (data/outbox): the athlete's own activities apart from imported ones, other changes, refused ones, and the pauses.
     * Its rows open the upload queue ([FeedEvent.OpenUploads]).
     */
    val uploads: UploadSummary = UploadSummary(),
    /** The signed-in athlete, so the UI can leave likes off their own activities. */
    val viewerDid: String,
    /** Whether GPS recording is available here (phones only); otherwise only manual entry is offered. */
    val canRecord: Boolean,
    val scope: FeedScope,
    /** The scopes the title's menu offers. */
    val scopes: ImmutableList<FeedScope>,
    /** What [activities] are narrowed to, as [filterScreen] last reported it. */
    val filter: FeedFilter,
    /** The filter control, kept across changes so it keeps its state, and replaced only by [FeedEvent.ClearFilters]. */
    val filterScreen: FeedFilterScreen,
    /** Labeled photos the viewer revealed on this screen. */
    val revealed: Revealed = Revealed(),
    /** Whether to ask, once, whether to turn segment matching on ([FeedEvent.AnswerSegments]). */
    val askSegments: Boolean = false,
    /**
     * Whether to ask, once, whose activities the athlete's may be grouped with ([FeedEvent.AnswerGroups]); never while [askSegments] is
     * asking.
     */
    val askGroups: Boolean = false,
    /** Report on others' posts (feed/posts), with its sheet while open. */
    val reporting: Reporting = Reporting(),
    /** The quote sheet and the delete confirmation for the timeline's posts (feed/quote-posts). */
    val quote: QuoteFields = QuoteFields(),
    /** The athlete's own goals in progress, as tiles at the head of their Following feed (goals/goals-page); none on any other. */
    val goals: GoalGlance = GoalGlance(),
    /**
     * The athlete's week (goals/athlete-week), which the Your week card at the feed's head draws (ui/app-shell): the whole week whatever
     * the scope or filter, since it describes the athlete. Null until it's first built.
     */
    val week: WeekSummary? = null,
    /** The wide feed's side column (feed/feed-cards): loaded only once a UI says it shows one ([FeedEvent.SideShown]). */
    val side: FeedSide = FeedSide(),
    /** People the athlete follows on Bluesky who use the app, under the empty Following feed's message (graph/bluesky-suggestions). */
    val bluesky: BlueskyGlimpse = BlueskyGlimpse(),
    val eventSink: (FeedEvent) -> Unit,
) : CircuitUiState {
    /** [content]'s items: the last loaded, or none yet. */
    val items: ImmutableList<TimelineItem>
        get() = content.data

    /** [items]' activities, without the import cards. */
    val activities: ImmutableList<ActivityView>
        get() = items.mapNotNull { (it as? ActivityView) }.toImmutableList()

    /** Whether the feed says it is empty ([FeedTexts.empty]): it lists nothing and isn't loading. */
    val showsEmpty: Boolean
        get() = items.isEmpty() && !content.isLoading

    /**
     * [item]'s identity in the list: an activity's URI, an import card's author and batch, and a post's URI whether it comes as itself or
     * through a repost, since a post comes once a timeline.
     */
    fun keyOf(item: TimelineItem): String =
        when (item) {
            is ActivityView -> item.uri.value
            is ImportCardView -> "importCard:${item.author.did.value}/${item.batch}"
            is PostView -> "post:${item.uri.value}"
            is RepostedPostView -> "post:${item.post.uri.value}"
            is TimelineItem.Unknown -> "unknown:${item.hashCode()}"
        }

    /** The day headers over [items] (feed/feed-cards), by [keyOf]: each day's first item's, read in [zone] beside [now]'s day. */
    fun days(now: Instant, zone: TimeZone): FeedDayPlan = FeedDays.of(items, ::keyOf, now, zone)
}

sealed interface FeedEvent {
    data object Refresh : FeedEvent

    /** Your goals' heading: the Goals page. */
    data object OpenGoals : FeedEvent

    /** A goal tile: its page. */
    data class OpenGoal(val uri: String) : FeedEvent

    /** A goal tile's met moment started on screen ([GoalGlance.celebrates]), so it isn't played again this period. */
    data class GoalMetPlayed(val uri: String) : FeedEvent

    data class SetScope(val scope: FeedScope) : FeedEvent

    /** The filter control changed the filter. */
    data class FilterChanged(val filter: FeedFilter) : FeedEvent

    /** Drops the type and date filters from outside the control (the empty feed's Clear), keeping the scope. */
    data object ClearFilters : FeedEvent

    /** A tap on one of [FeedState.activities]. */
    data class Activity(val event: ActivityListEvent) : FeedEvent

    /** A tap on a post card (feed/posts). */
    data class Post(val event: PostEvent) : FeedEvent

    /** A tap on an import card: opens its batch ([ImportBatchScreen]). */
    data class OpenImportBatch(val card: ImportCardView) : FeedEvent

    data object Record : FeedEvent

    data object AddManual : FeedEvent

    data object Import : FeedEvent

    /** One of the shell's Add choices (ui/app-shell), from the folded Your week card's Add. */
    data class Add(val kind: ShellAddKind) : FeedEvent

    /** Opens the upload queue, from the uploading row or the refused one ([FeedState.uploads]). */
    data object OpenUploads : FeedEvent

    /**
     * The athlete's answer to [FeedState.askSegments]: turn segment matching [on], or leave it off. Either way, they're not asked again.
     */
    data class AnswerSegments(val on: Boolean) : FeedEvent

    /**
     * The athlete's answer to [FeedState.askGroups] (feed/group-activities): [GroupChoice.OFF] to decline, or whom to be grouped with.
     * Either way, they're not asked again.
     */
    data class AnswerGroups(val choice: GroupChoice) : FeedEvent

    /** Whether a UI shows the side column now (a wide window): the column's loads start only once it does. */
    data class SideShown(val shown: Boolean) : FeedEvent

    /** Tries the side column's loads again, from Coming up's Retry. */
    data object RetrySide : FeedEvent

    /** Find athletes' Return: opens Find athletes with [FeedSide.find]'s text, if it isn't blank. */
    data object Find : FeedEvent

    /** The bar's and the empty Following feed's Find athletes: opens the page. */
    data object OpenFind : FeedEvent

    /** A Coming up row: the event's page. */
    data class OpenEvent(val uri: String) : FeedEvent

    /** A row of the web column's Your clubs: the club's page. */
    data class OpenClub(val did: String) : FeedEvent
}

/**
 * The wide feed's side column (feed/feed-cards, ui/web-shell): Coming up, the next events across the athlete's clubs, Find athletes, and on
 * the web the athlete's clubs. Its words are [FeedSideTexts]'.
 */
@Immutable
data class FeedSide(
    /** The next events across the athlete's clubs, at most [FeedSideTexts.COMING_UP] of them, soonest first. */
    val upcoming: ContentState<ImmutableList<UpcomingClubEvent>> = ContentState(persistentListOf()),
    /** The athlete's clubs: the web column lists them, and with none Coming up doesn't show. */
    val clubs: ContentState<ImmutableList<ClubViewBasic>> = ContentState(persistentListOf()),
    /** Find athletes' field, whose Return sends [FeedEvent.Find]. */
    val find: TextFieldState = textFieldStateOf(),
) {
    /** Whether Coming up shows: unless the athlete's clubs have loaded and there are none. */
    val showsComingUp: Boolean
        get() = !(clubs.hasLoaded && clubs.data.isEmpty())

    /** Whether the web column lists Your clubs: once the clubs have loaded and there are some. */
    val showsClubs: Boolean
        get() = clubs.data.isNotEmpty()

    /** What Coming up shows: progress, the failure with Retry, or the events. */
    val upcomingShown: ContentShown
        get() = ContentShown.of(upcoming, UiError.Kind.LoadUpcomingEvents)

    /** [upcoming]'s events, a copy Swift can read. */
    val events: List<UpcomingClubEvent>
        get() = upcoming.data.toList()

    /** [clubs], a copy Swift can read. */
    val clubList: List<ClubViewBasic>
        get() = clubs.data.toList()

    /** Whether Coming up says none are coming up: the events have loaded and there are none. */
    val noneComingUp: Boolean
        get() = upcoming.hasLoaded && upcoming.data.isEmpty()

    /** What opening [upcoming]'s row sends; it also names `UpcomingClubEvent` for Swift. */
    fun openEvent(upcoming: UpcomingClubEvent): FeedEvent = FeedEvent.OpenEvent(upcoming.event.uri.value)
}
