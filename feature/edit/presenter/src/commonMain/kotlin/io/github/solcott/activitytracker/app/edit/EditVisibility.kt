package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.rememberRetainedLatest
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.app.visibility.after
import io.github.solcott.activitytracker.app.visibility.defaultsFor
import io.github.solcott.activitytracker.app.visibility.fieldsOf
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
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
 * the activity. Only the categories it has data in are offered, Gear while the form lists gear ([listsGear]), and Map while it names a
 * venue ([namesVenue], feed/detail-visibility), starting at the athlete's Map default when the activity had no map data. Sets follows the
 * form's sets the same way ([listsSets], null while they can't be read, feed/set-editor), and is no longer offered once none is left. Show
 * in club feeds (clubs/club-feed) is offered to an athlete in a club and saved with the activity's other fields ([clubsHiddenChanged]).
 */
@Stable
class EditVisibility
@Suppress("LongParameterList") // One question per category whose presence the form decides.
internal constructor(
    private val canChoose: Boolean,
    private val approvesFollowers: () -> Boolean,
    private val listsGear: () -> Boolean = { false },
    private val listsTicks: () -> Boolean = { false },
    private val spacesUnsupported: Boolean = false,
    private val namesVenue: () -> Boolean = { false },
    private val listsSets: () -> Boolean? = { null },
    /**
     * The categories the activity's figures are in, with those typed so far: a manual entry's, or a recording's whose figures can be typed
     * (feed/figure-corrections). Null when none can be, or while they can't be read.
     */
    private val entryHolds: () -> Set<String>? = { null },
) {
    private var saved by mutableStateOf<VisibilityChoice?>(null)
    private var choice by mutableStateOf<VisibilityChoice?>(null)
    // Of the prefilled categories, those the athlete set themselves (or matched or defaulted every category), no longer prefilled.
    private var chosen by mutableStateOf(emptySet<String>())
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
        chosen = emptySet()
        savedClubsHidden = view.record.clubsHidden == true
        clubsHidden = savedClubsHidden
        offered = DetailCategory.all.filter { it in tiers }
        runningForm = streams?.channels.orEmpty().any { it in DetailCategory.RUNNING_FORM_CHANNELS }
        // Another app's public copy at this rkey stays public whatever is chosen (feed/formy-adoption); its name, or "" for none.
        keptPublicBy = view.viewer?.sharedCore?.takeIf { it.public }?.let { it.name.orEmpty() }
    }

    // Gear picked, ticks added and a venue named on the form are data too: their categories are offered from the first one.
    private val offeredNow: List<String>
        get() {
            val gear = listsGear()
            val ticks = listsTicks()
            val venue = namesVenue()
            val sets = listsSets()
            val figures = entryHolds()
            return DetailCategory.all.filter {
                (it in offered && !(it == DetailCategory.SETS && sets == false) && !(it in FIGURES && figures?.contains(it) == false)) ||
                    (it in FIGURES && figures?.contains(it) == true) ||
                    (sets == true && it == DetailCategory.SETS) ||
                    (gear && it == DetailCategory.GEAR) ||
                    (ticks && it == DetailCategory.TICKS) ||
                    (venue && it == DetailCategory.MAP)
            }
        }

    /**
     * [choice] as the form has it now: Map, newly offered by a venue named on an activity with no map data and not yet chosen, starts at
     * the athlete's Map default (capped at the activity), as a new activity's would, and Sets does from the first set. Each category a
     * manual entry's figures are in does from the first of them (record/manual-entry). Once the venue is unnamed again, or no set or figure
     * is left, the category leaves the choice with it, even after another change kept its prefill.
     */
    private val shown: VisibilityChoice?
        get() {
            var now = choice ?: return null
            val figures = entryHolds()?.let { held -> FIGURES.map { it to (it in held) } }.orEmpty()
            for ((category, listed) in listOf(DetailCategory.MAP to namesVenue(), DetailCategory.SETS to (listsSets() == true)) + figures) {
                if (category in offered) continue
                val default = defaults?.tiers?.get(category)
                now =
                    when {
                        !listed -> now.copy(details = now.details - category)
                        category !in chosen && default != null -> now.withCategory(category, default)
                        else -> now
                    }
            }
            return now
        }

    /** What the form shows; null until loaded. */
    val fields: VisibilityFields?
        get() = shown?.let {
            fieldsOf(it, canChoose, ::onEvent, approvesFollowers(), offeredNow, spacesUnsupported)
                .copy(
                    runningForm = runningForm,
                    defaults = defaults.defaultsFor(offeredNow),
                    // An activity already kept off shows the switch even outside clubs, so it can be put back.
                    clubsShown = (!clubsHidden).takeIf { clubsOffered || savedClubsHidden },
                    keptPublicBy = keptPublicBy,
                )
        }

    /** The choice as the athlete has it now; null until loaded. */
    val current: VisibilityChoice?
        get() = shown

    /** The choice to save, if the athlete changed it. */
    val changed: VisibilityChoice?
        get() = shown?.takeIf { it != saved }

    /** Saving would make a Public activity less visible, which can't recall copies already published: the athlete is asked first. */
    var confirmingNarrowing by mutableStateOf(false)
        private set

    private val narrowsPublic: Boolean
        get() = saved?.activity == Visibility.PUBLIC && shown?.activity != Visibility.PUBLIC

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
            else -> {
                // One that's gone from the form is forgotten: back again, it starts at the default, never at the activity's audience.
                chosen = chosen.filterTo(mutableSetOf()) { it in offeredNow } + PREFILLED.filter { sets(event, it) && it in offeredNow }
                choice = shown?.after(event, offeredNow, defaults)
            }
        }
    }
}

/** The categories a form's own field may offer, which start at the athlete's default. */
private val FIGURES = listOf(DetailCategory.HEART_RATE, DetailCategory.POWER, DetailCategory.SPEED, DetailCategory.CALORIES)
private val PREFILLED = listOf(DetailCategory.MAP, DetailCategory.SETS) + FIGURES

/** Whether [event] sets [category]'s audience: choosing it, or matching or defaulting every category. */
private fun sets(event: VisibilityEvent, category: String): Boolean =
    when (event) {
        is VisibilityEvent.CategoryChanged -> event.category == category
        VisibilityEvent.MatchActivity,
        VisibilityEvent.UseDefaults -> true
        else -> false
    }

/**
 * An [EditVisibility] for the session [defaults] describe, which loads them for "Use my defaults". It's retained, so the choice is still
 * there after another page was on top (record/manual-entry).
 */
@Composable
internal fun rememberEditVisibility(
    defaults: ActivityDefaults,
    approvesFollowers: () -> Boolean,
    listsGear: () -> Boolean = { false },
    listsTicks: () -> Boolean = { false },
    namesVenue: () -> Boolean = { false },
    listsSets: () -> Boolean? = { null },
    entryHolds: () -> Set<String>? = { null },
): EditVisibility {
    val currentApproves = rememberRetainedLatest(approvesFollowers)
    val currentGear = rememberRetainedLatest(listsGear)
    val currentTicks = rememberRetainedLatest(listsTicks)
    val currentVenue = rememberRetainedLatest(namesVenue)
    val currentSets = rememberRetainedLatest(listsSets)
    val currentEntry = rememberRetainedLatest(entryHolds)
    val state = rememberRetained {
        EditVisibility(
            defaults.canChoose,
            { currentApproves.value() },
            { currentGear.value() },
            { currentTicks.value() },
            defaults.spacesUnsupported,
            { currentVenue.value() },
            { currentSets.value() },
            { currentEntry.value() },
        )
    }
    LaunchedEffect(state) {
        // Unread, "Use my defaults" isn't offered: Public in their place could widen the activity's details.
        state.defaults = runSuspendCatching { defaults.loadIfReadable() }.getOrNull()
        state.clubsOffered = defaults.clubFeed().offered
    }
    return state
}
