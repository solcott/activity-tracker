package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.DiscardsChanges
import io.github.solcott.activitytracker.app.SavesChanges
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.ErrorTexts
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClubGoalMeasure
import io.github.solcott.activitytracker.lexicon.app.ClubGoalRecord
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.GetClubSpanTotals
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.clubGoalMeasureFits
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.hasLoaded
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate

/** The new club goal form (goals/club-goals) for [club], a DID; with [uri], Change of that `club.goal`. */
@CircuitSerializable(SessionScope::class) data class NewClubGoalScreen(val club: String, val uri: String? = null) : Screen

/** What the form edits, as first read: the club, and the goal being changed (null for a new one). */
@Immutable data class NewClubGoalSubject(val club: ClubViewBasic, val goal: ClubGoalRecord? = null, val ended: Boolean = false)

@Immutable
data class NewClubGoalState(
    val content: ContentState<NewClubGoalSubject?>,
    val isNew: Boolean,
    val name: TextFieldState,
    /** A `ClubStatSport` value, or null for every club sport. */
    val sport: String?,
    /** A `ClubGoalMeasure` value. */
    val measure: String,
    /** Kilometers or miles per [units], hours, meters or feet, or a number of activities: whole numbers or tenths. */
    val target: TextFieldState,
    val start: LocalDate?,
    val end: LocalDate?,
    val units: UnitSystem,
    /** The record the form would save, or null while a field is missing or breaks a rule; the presenter reads the fields as typed. */
    val draft: ClubGoalRecord?,
    /** The athlete tried to add it with a field missing. */
    val incomplete: Boolean = false,
    override val saving: Boolean = false,
    override val confirmDiscard: Boolean = false,
    /** Whether anything was entered or changed, which Cancel asks about. */
    val edited: Boolean = false,
    val error: UiError? = null,
    /** Saving needs a session as the club this device lacks (design D6): the form offers Sign in as the club, and saves after it. */
    val needsClubSignIn: Boolean = false,
    /** Sign in as the club waits on the browser. */
    val signingIn: Boolean = false,
    /**
     * The club's totals over the two spans as long as [start] to [end] before it, the last answer kept while a new one loads; null before
     * the first answer, after a failure, or while the span doesn't fit a club goal.
     */
    val recentSpans: GetClubSpanTotals.Output? = null,
    val eventSink: (NewClubGoalEvent) -> Unit = {},
) : CircuitUiState, SavesChanges, DiscardsChanges {
    override fun back() = eventSink(NewClubGoalEvent.Back)

    override fun discard() = eventSink(NewClubGoalEvent.Discard)

    override fun keepEditing() = eventSink(NewClubGoalEvent.KeepEditing)

    private val subject: NewClubGoalSubject?
        get() = content.data

    /** "New club goal" or "Change club goal". */
    val title: AppText
        get() = AppText.named(if (isNew) "club_goal_new_title" else "club_goal_change_title")

    /** The club the goal is for, by name. */
    val clubName: AppText?
        get() = subject?.club?.let { AppText.written(it.displayName) }

    /** A goal whose span has passed can't be changed: the form says so and offers no Save. */
    val isEnded: Boolean
        get() = subject?.ended == true

    /** The save bar names the goal and its sport ("10,000 km in December · Ride"), or asks for its fields. */
    override val changesTitle: AppText
        get() = draft?.let { AppText.written(it.name) } ?: AppText.named("goal_form_incomplete")

    /** Its sport, or why the last save failed: the form's own error row sits at its top, out of view of the bar just tapped. */
    override val changesLine: AppText
        get() = error?.let(ErrorTexts::of) ?: ClubGoalTexts.sport(sport)

    /**
     * Not while a field is missing or breaks a rule ([draft] null): the bar's title then says to fill in the goal, so a tap is never lost.
     */
    override val canSave: Boolean
        get() = content.hasLoaded && subject != null && draft != null && !isEnded && !saving && (isNew || edited)

    /** "Add goal", or "Save" when changing one. */
    val saveLabel: AppText
        get() = if (isNew) AppText.named("goal_add") else LabelText.save(saving)

    /** The club's own sports, offered after every club sport (null), which each UI lists first. */
    val clubSports: ImmutableList<String>
        get() = subject?.club?.sports.orEmpty().toImmutableList()

    fun sportName(sport: String?): AppText = ClubGoalTexts.sport(sport)

    fun isSportChosen(sport: String?): Boolean = this.sport == sport

    /** The measures [sport] can count: "other" has no distance or climbing. */
    val measures: ImmutableList<String>
        get() = ClubGoalMeasure.all.filter { clubGoalMeasureFits(it, sport) }.toImmutableList()

    fun measureName(measure: String): AppText =
        AppText.named(if (measure == ClubGoalMeasure.COUNT) "club_goal_measure_count" else "goal_measure_$measure")

    val targetLabel: AppText
        get() =
            if (measure == ClubGoalMeasure.COUNT) AppText.named("club_goal_target_activities")
            else GoalFormTexts.targetLabel(GoalKind.VOLUME, measure, units)

    val startShown: AppText?
        get() = start?.let { DateText.of(it) }

    val endShown: AppText?
        get() = end?.let { DateText.of(it) }

    /** Who will see the goal, by the club's visibility. */
    val whoSees: AppText?
        get() = subject?.club?.let { ClubGoalTexts.whoSees(public = it.visibility == ClubVisibility.PUBLIC) }

    /**
     * What the club did in the two most recent spans as long as the goal's ("In the last two 31-day spans the club did 9,105 km, then 8,240
     * km."), in the chosen measure; null until the AppView answers, after a failure, or while the span doesn't fit a club goal.
     */
    val recentLine: AppText?
        get() =
            recentSpans?.takeIf { NewClubGoalTexts.spanFits(start, end) }?.let { NewClubGoalTexts.recentSpans(it, measure, sport, units) }

    /** That a goal whose span has passed can't be changed. */
    val endedLine: AppText
        get() = AppText.named("club_goal_ended_cannot_change")
}

sealed interface NewClubGoalEvent {
    data object Back : NewClubGoalEvent

    data object Discard : NewClubGoalEvent

    data object KeepEditing : NewClubGoalEvent

    data object Retry : NewClubGoalEvent

    /** [sport] a `ClubStatSport` value, or null for every club sport. */
    data class SportChosen(val sport: String?) : NewClubGoalEvent

    data class MeasureChosen(val measure: String) : NewClubGoalEvent

    data class StartChanged(val date: LocalDate?) : NewClubGoalEvent

    data class EndChanged(val date: LocalDate?) : NewClubGoalEvent

    data object Save : NewClubGoalEvent

    data object DismissError : NewClubGoalEvent

    /** Signs in as the club when saving needs it, then saves. */
    data object SignInAsClub : NewClubGoalEvent
}
