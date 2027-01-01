package io.github.solcott.activitytracker.app.visibility

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.rememberRetainedLatest
import io.github.solcott.activitytracker.data.activity.ActivityDefaults
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.known
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList

/**
 * The visibility choice of a form for a new activity (record, manual entry, import). It starts at the athlete's defaults once they load,
 * unless the athlete chose already; until either, it is [mustChoose] and held at Only me, never Public, and the form can't save. Chosen
 * that way the details stay Only me until the athlete widens them, since their defaults may be narrower. Narrowing the activity's
 * visibility narrows wider categories with it. Changing it affects only this activity (or import), never the defaults. Only the categories
 * the activity has data in are [offered]; the others keep their tier in [current], so one offered again shows as the athlete left it, and
 * publish nothing. Show in club feeds (clubs/club-feed) starts from the athlete's club feed default and is offered only to an athlete in a
 * club; [applyTo] puts both on a draft.
 */
@Stable
class NewActivityVisibility
internal constructor(
    private val canChoose: Boolean,
    private val approvesFollowers: () -> Boolean,
    private val offered: () -> Set<String> = { DetailCategory.all.toSet() },
    private val runningForm: () -> Boolean = { true },
    private val spacesUnsupported: Boolean = false,
) {
    internal var choice by mutableStateOf(if (canChoose) VisibilityChoice(Visibility.SELF) else VisibilityChoice.PUBLIC)
    internal var chosen by mutableStateOf(false)

    /** Neither the athlete nor their defaults say who sees the activity, so it can't be saved. */
    val mustChoose: Boolean
        get() = canChoose && !chosen && defaults == null

    /** The defaults were asked for and aren't known, rather than still being read. */
    internal var defaultsUnread by mutableStateOf(false)

    /** The athlete's defaults once loaded, which "Use my defaults" applies; null before. */
    internal var defaults by mutableStateOf<VisibilityChoice?>(null)

    /** Whether the activity is kept off club feeds: the default until the athlete switches it. */
    internal var clubsHidden by mutableStateOf(false)

    /** Whether the activity is to be kept off club feeds, for a save that builds its own draft ([applyTo] otherwise). */
    val clubsHiddenNow: Boolean
        get() = clubsHidden

    internal var clubsChosen by mutableStateOf(false)

    /** Whether Show in club feeds is offered: the athlete is in a club. */
    internal var clubsOffered by mutableStateOf(false)

    /** Whether the athlete keeps new activities off club feeds by default, which a batch import takes. */
    var clubsDefault by mutableStateOf(false)
        internal set

    /** What the form shows. */
    val fields: VisibilityFields
        get() =
            DetailCategory.all
                .filter { it in offered() && !mustChoose }
                .let { shown ->
                    fieldsOf(choice, canChoose, ::onEvent, approvesFollowers(), shown, spacesUnsupported)
                        .copy(
                            runningForm = runningForm(),
                            mustChoose = mustChoose,
                            defaultsUnread = defaultsUnread,
                            defaults = defaults.defaultsFor(shown),
                            clubsShown = (!clubsHidden).takeIf { clubsOffered },
                        )
                }

    /** What to publish with, once it isn't [mustChoose]. */
    val current: VisibilityChoice
        get() = choice

    /** [draft] with this choice: its visibility and categories, and whether it's kept off club feeds. */
    fun applyTo(draft: ActivityDraft): ActivityDraft = draft.withVisibility(choice).copy(clubsHidden = clubsHidden)

    /** Starts the form at the athlete's [loaded] defaults, unless they chose already. */
    internal fun startAt(loaded: VisibilityChoice) {
        defaults = loaded
        if (!chosen) choice = loaded
    }

    fun onEvent(event: VisibilityEvent) {
        when {
            // Where club feeds list it changes no one's view of it, so it's offered whether or not the athlete can choose an audience.
            event is VisibilityEvent.ClubsShownChanged ->
                if (clubsOffered) {
                    clubsChosen = true
                    clubsHidden = !event.shown
                }
            !canChoose -> Unit
            event is VisibilityEvent.CategoryChanged && event.category !in offered() -> Unit
            // No detail is offered before the activity's audience is chosen.
            mustChoose && event !is VisibilityEvent.ActivityChanged -> Unit
            else -> {
                chosen = true
                choice = choice.after(event, offered(), defaults)
            }
        }
    }
}

/**
 * A [NewActivityVisibility] offering [offered] (the categories the activity has data in, `ActivityDraft.heldCategories`), its cadence named
 * for running form when [runningForm]. It's retained, so the choice is still there after another page was on top (record/manual-entry).
 */
@Composable
fun rememberNewActivityVisibility(
    defaults: ActivityDefaults,
    offered: ImmutableSet<String>,
    runningForm: Boolean = false,
    approvesFollowers: () -> Boolean = { false },
): NewActivityVisibility {
    val currentOffered = rememberRetainedLatest(offered)
    val currentRunningForm = rememberRetainedLatest(runningForm)
    val currentApproves = rememberRetainedLatest(approvesFollowers)
    val state = rememberRetained {
        NewActivityVisibility(
            defaults.canChoose,
            { currentApproves.value() },
            { currentOffered.value },
            { currentRunningForm.value },
            defaults.spacesUnsupported,
        )
    }
    LaunchedEffect(state) {
        // What this device last knew shows at once, and stands when the PDS can't be reached.
        defaults.takeIf { it.canChoose }?.lastKnown()?.let(state::startAt)
        defaults.load()?.let(state::startAt)
        state.defaultsUnread = state.defaults == null
        val clubs = defaults.clubFeed()
        state.clubsOffered = clubs.offered
        state.clubsDefault = clubs.hidden
        if (!state.clubsChosen) state.clubsHidden = clubs.hidden
    }
    return state
}

/**
 * [choice] as a form shows it: each of [offered] (every category unless said) at its visibility, capped at the activity's. Changes go to
 * [eventSink].
 */
@Suppress("LongParameterList") // The choice, and what the form says of who may see it.
fun fieldsOf(
    choice: VisibilityChoice,
    canChoose: Boolean,
    eventSink: (VisibilityEvent) -> Unit,
    approvesFollowers: Boolean = false,
    offered: List<String> = DetailCategory.all,
    spacesUnsupported: Boolean = false,
): VisibilityFields {
    val tiers = choice.tiers
    return VisibilityFields(
        activity = Visibility.known(choice.activity),
        categories = offered.map { CategoryVisibility(it, tiers.getValue(it)) }.toImmutableList(),
        canChoose = canChoose,
        approvesFollowers = approvesFollowers,
        spacesUnsupported = spacesUnsupported,
        eventSink = eventSink,
    )
}

/** Each of [offered] at its tier in these defaults, for "Use my defaults" ([VisibilityFields.defaults]); null without defaults. */
fun VisibilityChoice?.defaultsFor(offered: List<String>): ImmutableList<CategoryVisibility>? =
    this?.tiers?.let { tiers -> offered.map { CategoryVisibility(it, tiers.getValue(it)) }.toImmutableList() }

/**
 * This choice after [event] on a form offering [offered]: the activity or one category changed, or every offered category matched to the
 * activity or set to its tier in [defaults] (left as it is when there are none).
 */
fun VisibilityChoice.after(event: VisibilityEvent, offered: Collection<String>, defaults: VisibilityChoice?): VisibilityChoice =
    when (event) {
        is VisibilityEvent.ActivityChanged -> withActivity(event.visibility)
        is VisibilityEvent.CategoryChanged -> withCategory(event.category, event.visibility)
        VisibilityEvent.MatchActivity -> matchingActivity(offered)
        VisibilityEvent.UseDefaults -> defaults?.let { withDefaultsFor(offered, it) } ?: this
        // Not part of who may see it: its holder keeps it.
        is VisibilityEvent.ClubsShownChanged -> this
    }
