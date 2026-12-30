package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.activitylist.ActivityCardContent
import io.github.solcott.activitytracker.app.record.DiveTexts
import io.github.solcott.activitytracker.app.record.DiveTypes
import io.github.solcott.activitytracker.app.record.EntryTexts
import io.github.solcott.activitytracker.app.record.LengthsTexts
import io.github.solcott.activitytracker.app.record.PoolTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.data.activity.trim.TrimRules
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.publishedTitle
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

/** Which sports Edit offers an activity (feed/activity-visibility): a dive stays a dive, and nothing else becomes one. */
object EditSport {
    /** The dive types the picker offers an activity of [type]. */
    fun dives(type: ActivityType): DiveTypes = if (type.sport == Sport.DIVE) DiveTypes.Only else DiveTypes.None

    /** Whether an activity of [current] may become [candidate]. */
    fun offers(current: ActivityType, candidate: ActivityType): Boolean = (current.sport == Sport.DIVE) == (candidate.sport == Sport.DIVE)
}

/** A part of Edit a change is in, as the save bar names it: a strip of About it, Who sees it, or the leaderboard switch. */
enum class EditPart {
    Sport,

    /** A manual entry's date and start (record/manual-entry). */
    When,

    /** A manual entry's duration, distance and other figures, or those typed into a recording (feed/figure-corrections). */
    Figures,

    /** The title or the description. */
    Title,

    /** A climb's crag (sites/crags). */
    Crag,

    /** The venue a session was at (sites/venues). */
    Venue,

    /** A typed swim's pool and lengths, with the distance they give (record/manual-entry). */
    Pool,

    /** A recorded swim's lengths and pool (feed/length-editor). */
    Lengths,

    /** A climb's ticks (climbing/route-ticks). */
    Routes,

    /** A workout's sets (feed/set-editor). */
    Sets,

    /** The photos, or what the feed card shows. */
    Photos,
    Gear,
    DiveSite,

    /** A typed dive's depths, water and tanks (feed/dive-editor). */
    Dive,

    /** The activity's audience or any detail category's. */
    Visibility,
    Leaderboards,
}

/** One unsaved change on Edit, by the [part] it's in (a class, since a list of enums can't reach Swift). */
@Immutable
data class EditChange(val part: EditPart) {
    /** Its name in the save bar's line. */
    val name: AppText
        get() =
            when (part) {
                EditPart.Sport -> AppText.named("edit_change_sport")
                EditPart.When -> EntryTexts.whenTitle
                EditPart.Figures -> EntryTexts.figuresTitle
                EditPart.Title -> AppText.named("edit_change_title")
                EditPart.Crag -> AppText.named("edit_change_crag")
                EditPart.Venue -> AppText.named("edit_change_venue")
                EditPart.Pool -> PoolTexts.title
                EditPart.Lengths -> LengthsTexts.title
                EditPart.Routes -> AppText.named("edit_change_routes")
                EditPart.Sets -> AppText.named("edit_change_sets")
                EditPart.Photos -> AppText.named("edit_change_photos")
                EditPart.Gear -> AppText.named("edit_change_gear")
                EditPart.DiveSite -> AppText.named("edit_change_dive_site")
                EditPart.Dive -> DiveTexts.title
                EditPart.Visibility -> AppText.named("edit_change_visibility")
                EditPart.Leaderboards -> AppText.named("edit_change_leaderboards")
            }

    companion object {
        /** The changes made, in the order Edit shows their parts, each part once. */
        fun of(changed: Set<EditPart>): ImmutableList<EditChange> =
            EditPart.entries.filter { it in changed }.map(::EditChange).toImmutableList()
    }
}

/**
 * The recording's rows on Edit: Trim, Combine and People where offered, each with its one-line summary, all unavailable while Edit has
 * unsaved changes ([locked]): a trim or combine rebuilds the record from what's stored, so saving afterwards would undo it.
 */
@Immutable
data class EditRecording(
    val offersTrim: Boolean,
    val offersCombine: Boolean,
    val offersPeople: Boolean,
    /** The activity's elapsed time, in seconds. */
    val elapsedSeconds: Long,
    val distanceMeters: Long?,
    /** The device it was recorded on, when the record names one. */
    val device: String?,
    /** How many recordings a combined activity is made of; 0 for one that isn't combined. */
    val members: Int,
    /** The names of the people added to it, or null when they couldn't be read. */
    val invitees: ImmutableList<String>?,
    val locked: Boolean = false,
) {
    /** Whether any row is offered. */
    val offersAny: Boolean
        get() = offersTrim || offersCombine || offersPeople

    /** Trim's line: the elapsed time, then the distance when there is one ("1:42:10 · 42.3 km"). */
    fun trimSummary(units: UnitSystem): AppText {
        val time = AppText.written(StatText.duration(elapsedSeconds))
        val distance = distanceMeters?.takeIf { it > 0 } ?: return time
        return AppText.dotted(time, StatText.distance(distance.toDouble(), units))
    }

    /** Combine's line: how many recordings a combined activity is made of, else its device; null when the record names none. */
    fun combineSummary(): AppText? =
        if (members > 1) AppText.count("edit_recordings", members) else device?.takeIf { it.isNotBlank() }?.let(AppText::written)

    /** People's line: the names of those added, or "No one added"; null when they couldn't be read. */
    fun peopleSummary(): AppText? = invitees?.let { names ->
        AppText.joined(names.map { LabelText.name(it) }) ?: AppText.named("edit_people_none")
    }

    companion object {
        /**
         * The rows [view] offers: Trim by [TrimRules] once its [streams] have answered, Combine while [canCombine], People while the
         * session [canInvite]; null when it offers none.
         */
        @Suppress("LongParameterList") // One per row's rule.
        fun of(
            view: ActivityView,
            streamsAnswered: Boolean,
            streams: ActivityStreamData?,
            canCombine: Boolean,
            canInvite: Boolean,
            invitees: List<String>?,
            locked: Boolean,
        ): EditRecording? {
            val record: ActivityRecord = view.record
            val canTrim =
                streamsAnswered &&
                    TrimRules.canTrim(view.effectiveRecord(), isOwner = true, isCombinedMember = view.combinedInto != null, streams)
            return EditRecording(
                    offersTrim = canTrim,
                    offersCombine = canCombine,
                    offersPeople = canInvite,
                    elapsedSeconds = record.elapsedTime,
                    distanceMeters = record.distance,
                    device = record.device,
                    members = record.combined?.members.orEmpty().size,
                    invitees = invitees?.toImmutableList(),
                    locked = locked,
                )
                .takeIf { it.offersAny }
        }
    }
}

/**
 * The activity as its audience would see it with Edit's changes so far, for a wide window's side pane: its card's title and figures, its
 * map only while the Map category is as wide as the activity, and its start only while Start time is.
 */
@Immutable
class EditPreview(val activity: ActivityView, val visibility: VisibilityFields) {
    private val card = ActivityCardContent(activity, isOwn = false)

    /** Whose view it is: "As followers see it". */
    val heading: AppText
        get() = EditActivityTexts.previewTitle(visibility.activity)

    val type: ActivityType
        get() = card.type

    /** Whether the audience sees the map: the activity has one and Map is as wide as the activity. */
    val showsMap: Boolean
        get() = card.routeMap != null && asWide(DetailCategory.MAP)

    /** The map the audience sees, or null. */
    val routeMap: RouteMap?
        get() = card.routeMap.takeIf { showsMap }

    /** Whether the audience sees when it started: Start time is as wide as the activity. */
    val showsStart: Boolean
        get() = asWide(DetailCategory.START_TIME)

    fun title(): AppText = card.title()

    /** The card's first three figures. */
    fun stats(units: UnitSystem): List<LabeledText> = card.stats(units).take(PREVIEW_FIGURES)

    /** When it started, as the card says it; null while Start time is narrower than the activity. */
    fun start(now: Instant, zone: TimeZone): AppText? = if (showsStart) card.start(now, zone) else null

    private fun asWide(category: String): Boolean {
        val tier = visibility.categories.firstOrNull { it.category == category }?.visibility ?: return true
        return Visibility.known(tier) == Visibility.known(visibility.activity)
    }

    override fun equals(other: Any?): Boolean = other is EditPreview && other.activity == activity && other.visibility == visibility

    override fun hashCode(): Int = activity.hashCode() * 31 + visibility.hashCode()

    companion object {
        /** [view] with the edited [title] (blank shows the sport's name, as saved) and [type], seen at [visibility]. */
        fun of(view: ActivityView, title: String, type: ActivityType, visibility: VisibilityFields): EditPreview =
            EditPreview(
                view.copy(
                    record =
                        view.record.copy(
                            title = ActivityRecord.publishedTitle(title),
                            sport = type.sport,
                            subSport = type.subSport,
                        ),
                    visibility = visibility.activity,
                ),
                visibility,
            )
    }
}

private const val PREVIEW_FIGURES = 3
