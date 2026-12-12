package io.github.solcott.activitytracker.app.feed

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.ActivityListEvent
import io.github.solcott.activitytracker.app.feedfilter.FeedFilter
import io.github.solcott.activitytracker.app.feedfilter.FeedFilterScreen
import io.github.solcott.activitytracker.app.goals.GoalGlance
import io.github.solcott.activitytracker.app.moderation.Revealed
import io.github.solcott.activitytracker.app.posts.PostEvent
import io.github.solcott.activitytracker.app.posts.QuoteFields
import io.github.solcott.activitytracker.app.report.Reporting
import io.github.solcott.activitytracker.app.shell.ShellAddKind
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.activity.UploadSummary
import io.github.solcott.activitytracker.data.activity.WeekSummary
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.segments.GroupChoice
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ImportCardView
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.RepostedPostView
import io.github.solcott.activitytracker.lexicon.app.TimelineItem
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.isLoading
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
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
    fun dayHeaders(now: Instant, zone: TimeZone): Map<String, AppText> = FeedDays.headers(items, ::keyOf, now, zone)
}

sealed interface FeedEvent {
    data object Refresh : FeedEvent

    /** Your goals' heading: the Goals page. */
    data object OpenGoals : FeedEvent

    /** A goal tile: its page. */
    data class OpenGoal(val uri: String) : FeedEvent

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
}
