package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.app.visibility.after
import io.github.solcott.activitytracker.app.visibility.defaultsFor
import io.github.solcott.activitytracker.app.visibility.fieldsOf
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityDefaults
import io.github.solcott.activitytracker.data.activity.ActivityManager
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.visibilityOrPublic

/**
 * Who may see an activity being edited: as saved ([saved], once [seed]ed) and as the athlete has it now ([choice]), each category capped at
 * the activity. Only the categories it has data in are offered, and Gear while the form lists gear ([listsGear]). Show in club feeds
 * (clubs/club-feed) is offered to an athlete in a club and saved with the activity's other fields ([clubsHiddenChanged]).
 */
@Stable
class EditVisibility
internal constructor(
    private val canChoose: Boolean,
    private val approvesFollowers: () -> Boolean,
    private val listsGear: () -> Boolean = { false },
    private val listsTicks: () -> Boolean = { false },
    private val spacesUnsupported: Boolean = false,
) {
    private var saved by mutableStateOf<VisibilityChoice?>(null)
    private var choice by mutableStateOf<VisibilityChoice?>(null)
    private var offered by mutableStateOf(emptyList<String>())
    private var runningForm by mutableStateOf(false)
    private var keptPublicBy by mutableStateOf<String?>(null)

    /** The athlete's defaults once loaded, which "Use my defaults" applies to the categories; null before. */
    internal var defaults by mutableStateOf<VisibilityChoice?>(null)

    private var savedClubsHidden by mutableStateOf(false)
    private var clubsHidden by mutableStateOf(false)

    /** Whether Show in club feeds is offered: the athlete is in a club. */
    internal var clubsOffered by mutableStateOf(false)

    /** Whether the activity is to be kept off club feeds, if the athlete changed it; null otherwise. */
    val clubsHiddenChanged: Boolean?
        get() = clubsHidden.takeIf { it != savedClubsHidden }

    /**
     * [view] as loaded, with its [streams] (null when it has none or they can't load): each category with data at the tier it's served at
     * now, read from where it appears ([DetailCategory.currentTiers]).
     */
    fun seed(view: ActivityView, streams: GetActivityStreams.Output?) {
        val visibility = view.visibilityOrPublic
        val tiers = DetailCategory.currentTiers(visibility, view, streams)
        saved = VisibilityChoice(visibility, tiers)
        choice = saved
        savedClubsHidden = view.record.clubsHidden == true
        clubsHidden = savedClubsHidden
        offered = DetailCategory.all.filter { it in tiers }
        runningForm = streams?.channels.orEmpty().any { it in DetailCategory.RUNNING_FORM_CHANNELS }
        // Another app's public copy at this rkey stays public whatever is chosen (feed/formy-adoption); its name, or "" for none.
        keptPublicBy = view.viewer?.sharedCore?.takeIf { it.public }?.let { it.name.orEmpty() }
    }

    // Gear picked and ticks added on the form are data too: their categories are offered from the first one.
    private val offeredNow: List<String>
        get() {
            val gear = listsGear()
            val ticks = listsTicks()
            return DetailCategory.all.filter {
                it in offered || (gear && it == DetailCategory.GEAR) || (ticks && it == DetailCategory.TICKS)
            }
        }

    /** What the form shows; null until loaded. */
    val fields: VisibilityFields?
        get() = choice?.let {
            fieldsOf(it, canChoose, ::onEvent, approvesFollowers(), offeredNow)
                .copy(
                    runningForm = runningForm,
                    spacesUnsupported = spacesUnsupported,
                    defaults = defaults.defaultsFor(offeredNow),
                    // An activity already kept off shows the switch even outside clubs, so it can be put back.
                    clubsShown = (!clubsHidden).takeIf { clubsOffered || savedClubsHidden },
                    keptPublicBy = keptPublicBy,
                )
        }

    /** The choice as the athlete has it now; null until loaded. */
    val current: VisibilityChoice?
        get() = choice

    /** The choice to save, if the athlete changed it. */
    val changed: VisibilityChoice?
        get() = choice?.takeIf { it != saved }

    /** Saving would make a Public activity less visible, which can't recall copies already published: the athlete is asked first. */
    var confirmingNarrowing by mutableStateOf(false)
        private set

    private val narrowsPublic: Boolean
        get() = saved?.activity == Visibility.PUBLIC && choice?.activity != Visibility.PUBLIC

    /** Runs [save], unless it would narrow a Public activity: then asks first ([confirmingNarrowing]). */
    fun save(save: () -> Unit) {
        if (narrowsPublic) confirmingNarrowing = true else save()
    }

    /** The athlete confirmed narrowing ([save]) or went back to editing. */
    fun narrowingAnswered(confirmed: Boolean, save: () -> Unit) {
        confirmingNarrowing = false
        if (confirmed) save()
    }

    /**
     * While the athlete is asked whether the core charts of an activity from before categories may become as visible as it, that
     * visibility; null otherwise.
     */
    var confirmingCoreCharts by mutableStateOf<String?>(null)
        private set

    private var coreChartsConfirmed = false

    /**
     * Whether the save may widen core charts: false once the PDS couldn't be read to ask ([asksAboutCoreCharts], offline), so the queued
     * move keeps them where they are if it would.
     */
    var mayWidenCoreCharts = true
        private set

    /**
     * Whether saving the [changed] choice for [activity] must first ask ([confirmingCoreCharts]): it would widen the core charts of an
     * activity from before categories ([ActivityManager.coreChartsWiden]), and the athlete hasn't agreed yet.
     */
    suspend fun asksAboutCoreCharts(activity: ActivityView, manager: ActivityManager): Boolean {
        val widens = changed?.takeIf { !coreChartsConfirmed }?.let { manager.coreChartsWiden(activity, it) }
        mayWidenCoreCharts = widens != null || coreChartsConfirmed
        val widening = changed?.takeIf { widens == true }
        confirmingCoreCharts = widening?.capped()?.activity
        return widening != null
    }

    /** The athlete agreed to widen the core charts ([asksAboutCoreCharts]), so [save] runs, or went back to editing. */
    fun coreChartsAnswered(confirmed: Boolean, save: () -> Unit) {
        confirmingCoreCharts = null
        coreChartsConfirmed = confirmed
        if (confirmed) save()
    }

    fun onEvent(event: VisibilityEvent) {
        when {
            event is VisibilityEvent.ClubsShownChanged -> clubsHidden = !event.shown
            !canChoose -> Unit
            event is VisibilityEvent.CategoryChanged && event.category !in offeredNow -> Unit
            else -> choice = choice?.after(event, offeredNow, defaults)
        }
    }
}

/** An [EditVisibility] for the session [defaults] describe, which loads them for "Use my defaults". */
@Composable
internal fun rememberEditVisibility(
    defaults: ActivityDefaults,
    approvesFollowers: () -> Boolean,
    listsGear: () -> Boolean = { false },
    listsTicks: () -> Boolean = { false },
): EditVisibility {
    val state = remember { EditVisibility(defaults.canChoose, approvesFollowers, listsGear, listsTicks, defaults.spacesUnsupported) }
    LaunchedEffect(state) {
        state.defaults = runSuspendCatching { defaults.load() }.getOrNull()
        state.clubsOffered = defaults.clubFeed().offered
    }
    return state
}
