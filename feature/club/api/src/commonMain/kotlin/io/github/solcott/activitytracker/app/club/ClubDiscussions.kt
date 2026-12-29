package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.SignInAgainNotice
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.PhotoDescriptions
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.interactions.CommentsState
import io.github.solcott.activitytracker.app.interactions.CommentsTexts
import io.github.solcott.activitytracker.app.mentions.MentionPickerState
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.report.Reporting
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.StartText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClubPinKind
import io.github.solcott.activitytracker.lexicon.app.ClubThreadEmbedView
import io.github.solcott.activitytracker.lexicon.app.ClubThreadRecord
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.pagedStateOf
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime

// Club discussions (clubs/club-discussions): the club page's Discussions, the New thread sheet and a thread's page. Their text that follows
// a rule is chosen in ClubDiscussionTexts, for the shared and the native UI.

/** What Discussions, a thread's row and its page say that follows a rule. */
@Suppress("TooManyFunctions") // One per line of the rows, the sheet and the page, so both UIs ask the same.
object ClubDiscussionTexts {
    /** When the thread last moved, as a comment's time reads: "5 minutes ago" today, "Yesterday at 6:12 PM" before. */
    fun lastActivity(thread: ClubThreadView, now: Instant, zone: TimeZone): AppText = CommentsTexts.posted(thread.lastActivity, now, zone)

    /**
     * A row's trailing last activity, short so a title keeps its room (design D5): "5 minutes ago" today, then "Yesterday", "May 29", and
     * the year only before this one ("Dec 30, 2025"). The row's spoken text keeps [lastActivity].
     */
    fun lastActivityShort(thread: ClubThreadView, now: Instant, zone: TimeZone): AppText {
        val day = thread.lastActivity.toLocalDateTime(zone).date
        val today = now.toLocalDateTime(zone).date
        return when {
            day >= today -> CommentsTexts.posted(thread.lastActivity, now, zone)
            day == today.minus(DatePeriod(days = 1)) -> AppText.named("start_yesterday")
            day.year == today.year -> DateText.monthDay(day.month.number, day.day)
            else -> DateText.of(day)
        }
    }

    /** A row's line under its title: the author and the thread's last activity, "Alice · 5 minutes ago". */
    fun byline(thread: ClubThreadView, now: Instant, zone: TimeZone): AppText =
        AppText.dotted(LabelText.shownName(thread.author), lastActivity(thread, now, zone))

    /** The thread page's line under its title: the author and when it was posted. */
    fun posted(thread: ClubThreadView, now: Instant, zone: TimeZone): AppText =
        AppText.dotted(LabelText.shownName(thread.author), CommentsTexts.posted(thread.createdAt, now, zone))

    /** "3 replies" under a row. */
    fun replies(thread: ClubThreadView): AppText = AppText.count("club_thread_replies", thread.replyCount)

    /** A row's last line: its [byline] and its [replies], "Alice · 5 minutes ago · 3 replies". */
    fun meta(thread: ClubThreadView, now: Instant, zone: TimeZone): AppText = AppText.dotted(byline(thread, now, zone), replies(thread))

    /** The neutral badge on an announcement, or null for any other thread. */
    fun badge(thread: ClubThreadView): AppText? = announcement.takeIf { thread.pin == ClubPinKind.ANNOUNCEMENT }

    val announcement: AppText = AppText.named("club_thread_announcement")

    /** The Pin icon's spoken name before a pinned row. */
    val pinned: AppText = AppText.named("club_thread_pinned")

    /** The mark on a row with activity since the viewer's last visit. */
    val newMark: AppText = AppText.named("club_thread_new")

    /** What Discussions says with no threads. */
    val empty: AppText = AppText.named("club_threads_empty")

    /** What Discussions says to a member when the club hasn't turned them on. */
    val off: AppText = AppText.named("club_discussions_off")

    /** What Discussions says to an owner or admin of a club without them, over Turn on discussions. */
    val turnOnNote: AppText = AppText.named("club_discussions_turn_on_note")

    val turnOn: AppText = AppText.named("club_discussions_turn_on")

    val newThread: AppText = AppText.named("club_thread_new_thread")

    /** What the thread page says of an embed the viewer may not see, without saying what it was. */
    val unavailable: AppText = AppText.named("club_thread_embed_unavailable")

    /** The embed's line on the thread page: an activity's title, a segment's or dive site's name, or [unavailable]. */
    fun embed(embed: ClubThreadEmbedView): AppText =
        when (embed) {
            is ClubThreadEmbedView.Activity -> activityName(embed.activity)
            is ClubThreadEmbedView.Segment -> AppText.written(embed.segment.name)
            is ClubThreadEmbedView.Site -> AppText.written(embed.site.name)
            is ClubThreadEmbedView.DiveSite -> AppText.written(embed.diveSite.name)
            is ClubThreadEmbedView.Unavailable,
            is ClubThreadEmbedView.Unknown -> unavailable
        }

    /** What kind of thing an embed is, over its name: Activity, Segment, Dive site; null for one the viewer may not see. */
    fun embedKind(embed: ClubThreadEmbedView): AppText? =
        when (embed) {
            is ClubThreadEmbedView.Activity -> AppText.named("club_thread_embed_activity")
            is ClubThreadEmbedView.Segment -> AppText.named("club_thread_embed_segment")
            is ClubThreadEmbedView.Site,
            is ClubThreadEmbedView.DiveSite -> AppText.named("club_thread_embed_dive_site")
            is ClubThreadEmbedView.Unavailable,
            is ClubThreadEmbedView.Unknown -> null
        }

    /** An activity's name in the embed picker and on the page: its title, else its sport. */
    fun activityName(activity: ActivityView): AppText =
        activity.record.title?.takeIf { it.isNotBlank() }?.let(AppText::written) ?: LabelText.sport(activity.record.sport)

    /**
     * A choice's name in the embed picker and the strip's summary: an activity's title, else its sport; a segment's or dive site's name.
     */
    fun embedName(choice: ClubThreadEmbedChoice): AppText =
        when (choice) {
            is ClubThreadEmbedChoice.Activity -> activityName(choice.activity)
            is ClubThreadEmbedChoice.Segment -> AppText.written(choice.segment.currentName)
            is ClubThreadEmbedChoice.DiveSite -> AppText.written(choice.site.currentName)
        }

    /**
     * A choice's line under its name: when an activity started, as its card reads, or a segment's sport; null for a dive site, whose name
     * is all there is.
     */
    fun embedChoiceLine(choice: ClubThreadEmbedChoice, now: Instant, zone: TimeZone): AppText? =
        when (choice) {
            is ClubThreadEmbedChoice.Activity -> StartText.of(choice.activity.record, now, zone)
            is ClubThreadEmbedChoice.Segment -> LabelText.sport(choice.segment.record.sport)
            is ClubThreadEmbedChoice.DiveSite -> null
        }

    /**
     * The embed strip's one picker, grouped by kind: None alone first, then the athlete's recent activities, their starred segments and the
     * sites of their recent dives, each group only when it has any, so a kind with nothing is left out.
     */
    fun embedGroups(draft: ClubThreadDraft, now: Instant, zone: TimeZone): List<ClubThreadEmbedGroup> {
        fun group(title: String, kind: (ClubThreadEmbedChoice) -> Boolean) =
            draft.embedChoices
                .filter(kind)
                .takeIf { it.isNotEmpty() }
                ?.let { choices ->
                    ClubThreadEmbedGroup(
                        AppText.named(title),
                        choices.map { ChoiceOption(it.key, embedName(it), embedChoiceLine(it, now, zone)) }.toImmutableList(),
                    )
                }
        return listOfNotNull(
            ClubThreadEmbedGroup(null, persistentListOf(ChoiceOption(NO_EMBED, AppText.named("club_thread_none")))),
            group("club_thread_embed_activities") { it is ClubThreadEmbedChoice.Activity },
            group("club_thread_embed_segments") { it is ClubThreadEmbedChoice.Segment },
            group("club_thread_embed_dive_sites") { it is ClubThreadEmbedChoice.DiveSite },
        )
    }

    /** The key of [embedGroups]' chosen one. */
    fun chosenEmbed(draft: ClubThreadDraft): String = draft.embed?.key ?: NO_EMBED

    /** What choosing the [embedGroups] choice [key] sends. */
    fun chooseEmbed(key: String): ClubThreadDraftEvent = ClubThreadDraftEvent.ChooseEmbed(key.takeUnless { it == NO_EMBED })

    /** The key of the embed choice that shares nothing. */
    const val NO_EMBED: String = ""

    /** The thread menu's items for the page as the viewer may act on it, in order. */
    fun menu(page: ClubThreadPage): List<ClubThreadMenuItem> = buildList {
        if (page.canPin) {
            if (page.thread.pin == null) add(ClubThreadMenuItem.Pin)
            if (page.thread.pin != ClubPinKind.ANNOUNCEMENT) add(ClubThreadMenuItem.MarkAnnouncement)
            if (page.thread.pin != null) add(ClubThreadMenuItem.Unpin)
        }
        if (page.isOwn) add(ClubThreadMenuItem.Delete)
        if (page.canReport && !page.isOwn) add(ClubThreadMenuItem.Report)
    }

    /** A menu item's label. */
    fun menuLabel(item: ClubThreadMenuItem): AppText =
        AppText.named(
            when (item) {
                ClubThreadMenuItem.Pin -> "club_thread_pin"
                ClubThreadMenuItem.Unpin -> "club_thread_unpin"
                ClubThreadMenuItem.MarkAnnouncement -> "club_thread_mark_announcement"
                ClubThreadMenuItem.Delete -> "club_thread_delete"
                ClubThreadMenuItem.Report -> "action_report"
            },
        )

    /** The title field's counter, "110/120", once it nears or passes its limit (as an activity's title does); null before that. */
    fun titleCounter(draft: ClubThreadDraft): AppText? = counter(draft.titleLength, ClubThreadRecord.MAX_TITLE_GRAPHEMES)

    /** The text field's counter, "2,980/3,000", once it nears or passes its limit; null before that. */
    fun textCounter(draft: ClubThreadDraft): AppText? = counter(draft.textLength, ClubThreadRecord.MAX_TEXT_GRAPHEMES)

    /** The photos strip's summary: "2 of 4 photos", or "None". */
    fun photosSummary(draft: ClubThreadDraft): AppText =
        if (draft.photos.isEmpty()) {
            AppText.named("club_thread_none")
        } else {
            AppText.Plural(
                "details_photos_count",
                ClubThreadRecord.MAX_IMAGES,
                persistentListOf(AppText.whole(draft.photos.size), AppText.whole(ClubThreadRecord.MAX_IMAGES)),
            )
        }

    /** The embed strip's summary: the chosen activity's, segment's or dive site's name, or "None". */
    fun embedSummary(draft: ClubThreadDraft): AppText = draft.embed?.let(::embedName) ?: AppText.named("club_thread_none")

    private fun counter(count: Int, max: Int): AppText? =
        if (count < max * COUNTER_FROM) null else AppText.named("details_length", AppText.whole(count), AppText.whole(max))

    /** A counter shows from this share of a limit, as on the activity forms. */
    private const val COUNTER_FROM = 0.9
}

/**
 * One thing the New thread sheet can share (clubs/club-discussions): one of the athlete's recent activities, a segment they starred or the
 * dive site of one of their recent dives. [key] is its AT-URI, which tells every choice apart.
 */
@Immutable
sealed interface ClubThreadEmbedChoice {
    val key: String

    @Immutable
    data class Activity(val activity: ActivityView) : ClubThreadEmbedChoice {
        override val key: String
            get() = activity.uri.value
    }

    @Immutable
    data class Segment(val segment: SegmentView) : ClubThreadEmbedChoice {
        override val key: String
            get() = segment.uri.value
    }

    @Immutable
    data class DiveSite(val site: SiteView) : ClubThreadEmbedChoice {
        override val key: String
            get() = site.uri.value
    }
}

/** One group of the embed picker: its [title] (null for the group holding None alone) over its [options]. */
@Immutable
data class ClubThreadEmbedGroup(val title: AppText?, val options: ImmutableList<ChoiceOption>) {
    /** The options, a copy Swift can read. */
    val optionItems: List<ChoiceOption>
        get() = options.toList()
}

/**
 * The New thread sheet (clubs/club-discussions "Writing a thread"): the title and text fields, the photos and what it shares as summary
 * strips, and why the last post failed. [titleLength] and [textLength] are the fields' grapheme counts as the presenter last read them, so
 * a native view's Post follows typing.
 */
@Immutable
data class ClubThreadDraft(
    val title: TextFieldState = textFieldStateOf(),
    val text: TextFieldState = textFieldStateOf(),
    val titleLength: Int = 0,
    val textLength: Int = 0,
    val photos: ImmutableList<PickedPhoto> = persistentListOf(),
    /** The [photos]' description sheet and reminder (feed/photo-descriptions). */
    val descriptions: PhotoDescriptions = PhotoDescriptions(),
    /**
     * What it can share, by kind: the athlete's recent activities newest first, then their starred segments newest starred first, then the
     * sites of their recent dives; each kind empty while it loads or when there is none.
     */
    val embedChoices: ImmutableList<ClubThreadEmbedChoice> = persistentListOf(),
    val embed: ClubThreadEmbedChoice? = null,
    /** The [text]'s mentions (feed/mentions); its title takes none. */
    val mentions: MentionPickerState = MentionPickerState(),
    val posting: Boolean = false,
    /** Why the last post failed; what was typed stays. */
    val error: UiError? = null,
    val eventSink: (ClubThreadDraftEvent) -> Unit = {},
) {
    val titleFits: Boolean
        get() = titleLength <= ClubThreadRecord.MAX_TITLE_GRAPHEMES

    val textFits: Boolean
        get() = textLength <= ClubThreadRecord.MAX_TEXT_GRAPHEMES

    /** Whether more photos can be added. */
    val canAddPhotos: Boolean
        get() = photos.size < ClubThreadRecord.MAX_IMAGES

    /** How many more photos can be picked. */
    val photosLeft: Int
        get() = ClubThreadRecord.MAX_IMAGES - photos.size

    /** Post is enabled: the title isn't empty, nothing is over its limit, and nothing is being posted. */
    val canPost: Boolean
        get() = titleLength > 0 && titleFits && textFits && !posting

    /** Why the last post failed, as a notice: signing in again (a session from before discussions) with Sign in again; null for none. */
    val signInNotice: SignInAgainNotice?
        get() = SignInAgainNotice.of(error, needsSignIn = false)

    /** The embed choices, a copy Swift can read. */
    val embedChoiceItems: List<ClubThreadEmbedChoice>
        get() = embedChoices.toList()

    /** Whether [choice] is the one shared. */
    fun isChosen(choice: ClubThreadEmbedChoice): Boolean = embed?.key == choice.key
}

sealed interface ClubThreadDraftEvent {
    /** Photos picked and compressed; any past the limit are left out. */
    data class PhotosPicked(val photos: ImmutableList<PickedPhoto>) : ClubThreadDraftEvent {
        /** For Swift, whose export gives no initialiser to a class that takes an immutable collection. */
        constructor(photos: List<PickedPhoto>) : this(photos.toImmutableList())
    }

    data class RemovePhoto(val index: Int) : ClubThreadDraftEvent

    /** Shares the choice [uri] (an activity, segment or dive site among [ClubThreadDraft.embedChoices]), or nothing when null. */
    data class ChooseEmbed(val uri: String?) : ClubThreadDraftEvent

    /** Posts the thread, then closes the sheet; a refusal keeps it open with what was typed. */
    data object Post : ClubThreadDraftEvent

    /** Closes the sheet, dropping the draft. */
    data object Cancel : ClubThreadDraftEvent

    /** Signs in again, after a post refused for a session from before discussions. */
    data object SignInAgain : ClubThreadDraftEvent
}

/** What a thread's menu offers (clubs/club-discussions): Pin, Unpin and Mark as announcement to owners and admins, Delete to its author. */
enum class ClubThreadMenuItem {
    Pin,
    Unpin,
    MarkAnnouncement,
    Delete,

    /** Someone else's thread: the report sheet, sent to the club's moderators by default (clubs/club-moderation). */
    Report,
}

/**
 * One item of a thread's menu as both UIs draw it, in [ClubThreadPage.menuOptions]' order: its [label], whether it reads as [destructive]
 * (Delete), and the [event] choosing it sends. A class, since a list of enums can't reach Swift.
 */
@Immutable
data class ClubThreadMenuOption(val item: ClubThreadMenuItem) {
    val label: AppText
        get() = ClubDiscussionTexts.menuLabel(item)

    val destructive: Boolean
        get() = item == ClubThreadMenuItem.Delete

    val event: ClubThreadEvent
        get() = ClubThreadEvent.Menu(item)
}

/**
 * A club discussion thread's page. [club] is the club's DID or handle, [thread] the `club.thread`'s AT-URI. [comment]: the AT-URI of the
 * comment or reply it opens at, scrolled to and highlighted once (feed/comments).
 */
@CircuitSerializable(SessionScope::class)
data class ClubThreadScreen(val club: String, val thread: String, val comment: String? = null) : Screen

/**
 * The thread page (ui/content-loading): [content]'s status is the thread's load, its data the page, null until it first loads. [notFound]:
 * the AppView doesn't serve it to the viewer (deleted, or they can't read the club's discussions). [threads] is the club's thread list,
 * which a wide window keeps in its side pane.
 */
@Immutable
data class ClubThreadState(
    val club: String,
    val content: ContentState<ClubThreadPage?> = ContentState(null),
    val notFound: Boolean = false,
    val threads: PagedState<ClubThreadView, Unit> = pagedStateOf(),
    /** Report on others' comments and threads. */
    val reporting: Reporting = Reporting(),
    /** The appeal's note, while the sheet is up. */
    val appealNote: TextFieldState = textFieldStateOf(),
    /**
     * Why the club couldn't be read, said with Retry: without it the viewer can't be told to be a member, so the thread is read only and
     * the side pane lists nothing.
     */
    val clubError: UiError? = null,
    val eventSink: (ClubThreadEvent) -> Unit = {},
) : CircuitUiState {
    /** Why the side pane lists nothing new: the club or its threads couldn't be read ([ClubThreadEvent.RetryThreads] tries again). */
    val threadsError: UiError?
        get() = clubError ?: (threads.refresh as? LoadStatus.Failed)?.let { UiError(UiError.Kind.LoadClubThreads, it.error) }

    /** The loaded page, typed for Swift; null until the thread first loads. */
    val page: ClubThreadPage?
        get() = content.data

    /** The side pane's threads, a copy Swift can read. */
    val threadItems: List<ClubThreadView>
        get() = threads.items.toList()

    /** Whether [thread] is the one open, so the side pane marks its row. */
    fun isOpen(thread: ClubThreadView): Boolean = page?.thread?.uri == thread.uri
}

/**
 * The loaded thread page: the thread with the viewer's like and comment changes laid over it, its comments block and field, and what the
 * viewer may do to it.
 */
@Immutable
data class ClubThreadPage(
    val thread: ClubThreadView,
    val comments: CommentsState,
    val viewerDid: Did,
    /** Whether the viewer is a member, who may comment and like; others read only. */
    val canInteract: Boolean,
    /** Whether the viewer is an owner or admin, who pin threads. */
    val canPin: Boolean,
    /** Whether Delete waits for the viewer to confirm it. */
    val confirmDelete: Boolean = false,
    /** Whether a pin, unpin or delete is on its way. */
    val acting: Boolean = false,
    /** Why the last like, pin, unpin or delete failed. */
    val error: UiError? = null,
    /** Whether pinning waits for the viewer to sign in as the club again: their session as it predates discussions, or there's none. */
    val pinNeedsClubSignIn: Boolean = false,
    val signingInAsClub: Boolean = false,
    /** Whether the viewer may report it: a member, on someone else's thread. */
    val canReport: Boolean = false,
    /**
     * What the club did about the thread, when the viewer is its author and the club hid or took it down (clubs/club-moderation): the
     * notice over it, with Appeal.
     */
    val notice: ModerationNotice? = null,
    /** Whether the appeal sheet is up, and whether the appeal is on its way. */
    val appealing: Boolean = false,
    val sendingAppeal: Boolean = false,
    /** Whether the viewer opened a thread the club hid (its collapse's Show). */
    val revealed: Boolean = false,
    /** The club's name, which a taken-down thread's placeholder names. */
    val clubName: String = "",
    /** The author's role in the club (Owner, Admin, Moderator), the post card's badge beside their name; null for a member or unknown. */
    val authorRole: AppText? = null,
) {
    val isOwn: Boolean
        get() = thread.author.did == viewerDid

    /** How the thread shows: a hidden one stays collapsed until the viewer opens it here. */
    /** "Taken down by Lone Peak Riders", in a taken-down thread's place. */
    val takenDownLine: AppText
        get() = ClubModerationTexts.takenDownBy(clubName)

    val shown: ClubThreadShown
        get() = ClubLabels.shown(thread, viewerDid.value).takeUnless { it == ClubThreadShown.Hidden && revealed } ?: ClubThreadShown.Whole

    /** The menu's items, in order; empty for no menu. */
    val menu: List<ClubThreadMenuItem>
        get() = ClubDiscussionTexts.menu(this)

    /** The menu's items as both UIs draw them, in order; empty for no menu. */
    val menuOptions: ImmutableList<ClubThreadMenuOption>
        get() = menu.map(::ClubThreadMenuOption).toImmutableList()

    /** Whether the like button takes a tap: a member's, on someone else's thread. */
    val offersLike: Boolean
        get() = canInteract && !isOwn

    val liked: Boolean
        get() = thread.viewer?.like != null

    /** What the thread says, with its mentions; null for none. */
    val text: MentionText?
        get() = thread.text?.let { MentionText.of(it, thread.facets) }

    /** The thread's photos, each with its shape and description, a copy Swift can read. */
    val photos: List<ClubThreadPhoto>
        get() = thread.images.orEmpty().map(::ClubThreadPhoto)
}

/** A thread's photo as both UIs draw it: [url], its width over height ([ratio], 4:3 when it wasn't given) and [alt] text. */
@Immutable
class ClubThreadPhoto(image: ActivityMediaView.Image) {
    val url: String = image.fullsize
    val ratio: Float = image.aspectRatio?.let { it.width.toFloat() / it.height } ?: DEFAULT_RATIO
    val alt: String? = image.alt

    private companion object {
        const val DEFAULT_RATIO = 4f / 3f
    }
}

sealed interface ClubThreadEvent {
    data object Back : ClubThreadEvent

    data object Retry : ClubThreadEvent

    /** Likes the thread, or takes the viewer's like back. */
    data object Like : ClubThreadEvent

    /** A menu item chosen; Delete asks first. */
    data class Menu(val item: ClubThreadMenuItem) : ClubThreadEvent

    /** Deletes the viewer's own thread, once confirmed, and leaves the page. */
    data object ConfirmDelete : ClubThreadEvent

    data object DismissDelete : ClubThreadEvent

    data object DismissError : ClubThreadEvent

    /** Signs in as the club again, so the viewer can pin. */
    data object SignInAsClub : ClubThreadEvent

    data class OpenProfile(val did: String) : ClubThreadEvent

    /** Opens what the thread's text mentions: a person's DID or a place's URI. */
    data class OpenMention(val target: String) : ClubThreadEvent

    /** Opens what the thread shares. */
    data object OpenEmbed : ClubThreadEvent

    /** Opens another of the club's threads from the side pane, in this one's place. */
    data class OpenThread(val uri: String) : ClubThreadEvent

    /** The author's notice: opens the appeal sheet, sends it, or closes it. */
    data object Appeal : ClubThreadEvent

    data object SendAppeal : ClubThreadEvent

    data object CloseAppeal : ClubThreadEvent

    /** Opens a thread the club hid, behind its collapse. */
    data object ShowHidden : ClubThreadEvent

    data object LoadMoreThreads : ClubThreadEvent

    data object RetryThreads : ClubThreadEvent
}
