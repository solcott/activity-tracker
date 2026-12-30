package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.ChangeTexts
import io.github.solcott.activitytracker.app.DiscardsChanges
import io.github.solcott.activitytracker.app.SavesChanges
import io.github.solcott.activitytracker.app.SignInAgainNotice
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.record.ActivityTypeField
import io.github.solcott.activitytracker.app.record.CragField
import io.github.solcott.activitytracker.app.record.DiveField
import io.github.solcott.activitytracker.app.record.EntryFields
import io.github.solcott.activitytracker.app.record.EntryTexts
import io.github.solcott.activitytracker.app.record.GearField
import io.github.solcott.activitytracker.app.record.LengthsField
import io.github.solcott.activitytracker.app.record.SetsField
import io.github.solcott.activitytracker.app.record.TicksField
import io.github.solcott.activitytracker.app.record.VenueField
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.hasLoaded
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Edits the signed-in athlete's activity at [uri] in three cards (feed/activity-visibility): About it (its sport, title, description,
 * photos, gear, a dive's site and a climb's crag), Who sees it, and The recording (trimming, combining and adding people, which open their
 * own screens, and whether segment leaderboards rank it).
 */
@CircuitSerializable(SessionScope::class) data class EditActivityScreen(val uri: String) : Screen

@Immutable
data class EditActivityState(
    /** The activity the form is filled from: loading or failed until it is, then loaded. */
    val content: ContentState<Unit>,
    /** The sport, as edited ([EditSport]: a dive stays a dive); null while the activity loads. */
    val sport: ActivityTypeField?,
    val title: TextFieldState,
    /** Null while the activity loads. */
    val details: ActivityDetailsFields?,
    override val saving: Boolean,
    /** Why a save failed. */
    val error: UiError?,
    /** The athlete went back with unsaved changes; ask before dropping them. */
    override val confirmDiscard: Boolean,
    /** Who may see the activity and each detail category it has data for; null while it loads. */
    val visibility: VisibilityFields? = null,
    /** Saving would narrow a Public activity: copies already published (on the firehose, in other apps) can't be recalled, so ask first. */
    val confirmNarrowing: Boolean = false,
    /**
     * The activity being narrowed is posted to Bluesky (feed/bluesky-cross-post): the question also offers to delete the post, keeping it
     * by default.
     */
    val narrowingPost: Boolean = false,
    /** The session may delete that post; one signed in before the app could post says to sign in again instead of offering it. */
    val canDeletePost: Boolean = true,
    /**
     * Saving an activity from before detail categories would make its core charts (elevation, distance) as visible as the activity (a
     * `Visibility` value), wider than its charts are now: ask first. Null when it wouldn't.
     */
    val confirmCoreCharts: String? = null,
    /**
     * Whether the activity is excluded from segment leaderboards (segments/segment-leaderboards), as edited; null when that isn't offered:
     * it has no segment track, or its choice can't be read now.
     */
    val leaderboardExclusion: Boolean? = null,
    /** The gear the activity lists, as edited; null while it loads. */
    val gear: GearField? = null,
    /** The crag a climb visits, as edited (sites/crags); null while it loads and for a sport that visits no crag. */
    val crag: CragField? = null,
    /** The venue an indoor session was at, as edited (sites/venues); null while it loads and for a sport no venue admits. */
    val venue: VenueField? = null,
    /** A climb's ticks, as edited (climbing/route-ticks); null while it loads and for an activity that takes none (an indoor climb). */
    val ticks: TicksField? = null,
    /** A workout's sets, as edited (feed/set-editor); null while it loads and for a sport without sets that has none. */
    val sets: SetsField? = null,
    /**
     * A recorded swim's lengths and pool, as edited (feed/length-editor); null while it loads, for one recorded without lengths, and for a
     * combined activity, whose recordings' are corrected.
     */
    val lengths: LengthsField? = null,
    /**
     * What a recorded dive's computer left out or may have been set wrong, as edited (feed/dive-editor); null while it loads, for any other
     * activity, and for a combined one, whose recordings' are corrected.
     */
    val recordedDive: DiveField? = null,
    /**
     * When a manual entry happened and its figures, as edited, which the When and Figures strips show (record/manual-entry); null while it
     * loads. For a recording it holds what its device left out or may have got wrong (feed/figure-corrections), which the Figures strip
     * alone shows; null when nothing of it can change.
     */
    val entry: EntryFields? = null,
    /**
     * The title and description fit their limits ([ActivityTextLimits]). The presenter fills it from them as they change, so a new state
     * follows typing over or back under a limit (a native Save redraws only on one).
     */
    val textsFit: Boolean = ActivityTextLimits.fits(title.text.toString(), details?.description?.text?.toString().orEmpty()),
    /** What's unsaved, by part, in the form's order: the save bar counts and names them. */
    val changes: ImmutableList<EditChange> = persistentListOf(),
    /** The recording's rows, unavailable while [changes] isn't empty; null when none is offered. */
    val recording: EditRecording? = null,
    /** The activity as its audience would see it, for a wide window's side pane; null while it loads. */
    val preview: EditPreview? = null,
    /** A visibility change saved earlier is still waiting to upload (feed/activity-visibility): Who sees it says so. */
    val visibilityWaiting: Boolean = false,
    val eventSink: (EditActivityEvent) -> Unit,
) : CircuitUiState, SavesChanges, DiscardsChanges {
    /** A save refused for a permission the session lacks, as a notice with Sign in again ([EditActivityEvent.SignInAgain]); else null. */
    val signInAgainNotice: SignInAgainNotice?
        get() = SignInAgainNotice.forFailure(error)

    /** The narrowing question offers to delete the Bluesky post too. */
    val offersPostDelete: Boolean
        get() = narrowingPost && canDeletePost

    override fun back() = eventSink(EditActivityEvent.Back)

    override fun discard() = eventSink(EditActivityEvent.Discard)

    override fun keepEditing() = eventSink(EditActivityEvent.KeepEditing)

    /** The Dive strip (feed/dive-editor): a recorded dive's, or a typed one's; null for neither. */
    val dive: DiveField?
        get() = recordedDive ?: entry?.dive

    /** The sport as edited, which names an untitled activity; null while it loads. */
    val type: ActivityType?
        get() = sport?.selected

    /** Save can be pressed: the activity has loaded, something changed, nothing is saving, and the title, description and figures fit. */
    override val canSave: Boolean
        get() =
            ChangeTexts.canSave(
                loaded = details != null,
                changed = changes.isNotEmpty(),
                valid = textsFit && blocked == null,
                saving = saving,
            )

    /**
     * Whether Title and description stays open whichever strip is: a text past its limit is what holds Save back, and the mentions' list is
     * the description's, which shows with it.
     */
    val keepsTitleOpen: Boolean
        get() = !textsFit || details?.mentions?.open == true

    /** Whether the save bar shows: the activity has loaded and its form is seeded. */
    val showsSaveBar: Boolean
        get() = content.hasLoaded && details != null

    /** Whether The recording card shows: it offers a row, or the leaderboard switch. */
    val showsRecording: Boolean
        get() = recording != null || leaderboardExclusion != null

    /** Why Save waits for a figure or the pool; null when it doesn't. */
    private val blocked: AppText?
        get() = entry?.blocked ?: lengths?.blocked ?: recordedDive?.blocked

    /** The save bar's first line: how many changes there are, or "Can't save yet" while a figure holds Save back. */
    override val changesTitle: AppText
        get() = if (blocked != null) EntryTexts.cantSave else EditActivityTexts.changesTitle(changes)

    /** The save bar's second line: what changed, or which figures to check. */
    override val changesLine: AppText
        get() = ChangeTexts.line(changes.map { it.name }, problem = blocked)
}

sealed interface EditActivityEvent {
    /** Sign in again, from the notice a refused save shows. */
    data object SignInAgain : EditActivityEvent

    data object Save : EditActivityEvent

    /** Leaves, or asks first ([EditActivityState.confirmDiscard]) when there are unsaved changes. */
    data object Back : EditActivityEvent

    data object Discard : EditActivityEvent

    data object KeepEditing : EditActivityEvent

    /** Retries a failed load. */
    data object Retry : EditActivityEvent

    /** Saves after the warning that narrowing a Public activity can't recall published copies. */
    data object ConfirmNarrowing : EditActivityEvent

    /** Saves after that warning and also deletes the activity's Bluesky post ([EditActivityState.narrowingPost]). */
    data object ConfirmNarrowingDeletingPost : EditActivityEvent

    /** Back to editing without saving, from that warning. */
    data object CancelNarrowing : EditActivityEvent

    /** Saves after the warning that the core charts will become as visible as the activity ([EditActivityState.confirmCoreCharts]). */
    data object ConfirmCoreCharts : EditActivityEvent

    /** Back to editing without saving, from that warning. */
    data object CancelCoreCharts : EditActivityEvent

    /** Excludes the activity from segment leaderboards, or ranks it again; saved with the rest. */
    data class LeaderboardExclusionChanged(val excluded: Boolean) : EditActivityEvent

    /** Opens the trim screen for this activity; refused while there are unsaved changes ([EditRecording.locked]). */
    data object OpenTrim : EditActivityEvent

    /** Opens the combine picker for this activity; refused while there are unsaved changes. */
    data object OpenCombine : EditActivityEvent

    /** Opens Add people for this activity; refused while there are unsaved changes. */
    data object OpenPeople : EditActivityEvent
}

/** What the edit form says that follows a rule (dev/shared-display-text), chosen here for the shared and the native form. */
object EditActivityTexts {
    /**
     * The narrowing question's message: with a post, that it stays on Bluesky unless deleted too, or that deleting it takes signing in
     * again.
     */
    fun narrowingBody(state: EditActivityState): AppText =
        when {
            !state.narrowingPost -> AppText.named("activity_visibility_narrowing_body")
            state.canDeletePost -> AppText.named("activity_visibility_narrowing_body_posted")
            else -> AppText.named("activity_visibility_narrowing_body_posted_sign_in")
        }

    /** The narrowing question's action that also deletes the Bluesky post. */
    val narrowingDeletePost: AppText = AppText.named("activity_visibility_narrowing_delete_post")

    /** The warning that saving makes an older activity's core charts as visible as the activity, naming that [visibility]. */
    fun coreChartsBody(visibility: String): AppText = AppText.named("core_charts_widening_body", LabelText.visibility(visibility))

    /** The save bar's first line: how many changes there are ("2 changes"), or "No changes". */
    fun changesTitle(changes: List<EditChange>): AppText = ChangeTexts.title(changes.size)

    /** The save bar's second line: what changed, by part ("Title, Who sees it"), as [ChangeTexts.line] lists names. */
    fun changesLine(changes: List<EditChange>): AppText = ChangeTexts.line(changes.map { it.name })

    /** Under The recording's rows while there are unsaved changes. */
    val saveFirst: AppText = AppText.named("edit_save_first")

    /** The three cards' headings. */
    val aboutTitle: AppText = AppText.named("edit_about_it")
    val audienceTitle: AppText = AppText.named("edit_change_visibility")

    /** Under Who sees it, while a visibility change saved earlier is still waiting to upload. */
    val visibilityWaiting: AppText = AppText.named("visibility_change_waiting")
    val recordingTitle: AppText = AppText.named("edit_the_recording")

    /** Who sees it's first row, the activity's own audience. */
    val activityAudienceTitle: AppText = AppText.named("edit_audience_activity")

    /** The recording's rows. */
    val trimTitle: AppText = AppText.named("edit_row_trim")
    val combineTitle: AppText = AppText.named("edit_row_combine")
    val peopleTitle: AppText = AppText.named("edit_row_people")

    /** The activity's audiences, each with who that is (DESIGN.md "Choices in a strip"). */
    fun activityOptions(fields: VisibilityFields): List<ChoiceOption> = VisibilityTexts.options(fields.approvesFollowers)

    /** A detail category's audiences: those wider than the activity listed but unavailable, saying why. */
    fun categoryOptions(fields: VisibilityFields): List<ChoiceOption> =
        VisibilityTexts.options(fields.approvesFollowers, cap = fields.activity, cappedReason = AppText.named("edit_audience_capped"))

    /** The wide pane's preview heading, whose view it shows: "As followers see it" for a `Visibility` value. */
    fun previewTitle(visibility: String): AppText =
        when (Visibility.known(visibility)) {
            Visibility.FOLLOWERS -> AppText.named("edit_preview_followers")
            Visibility.MUTUALS -> AppText.named("edit_preview_mutuals")
            Visibility.SELF -> AppText.named("edit_preview_self")
            else -> AppText.named("edit_preview_public")
        }
}
