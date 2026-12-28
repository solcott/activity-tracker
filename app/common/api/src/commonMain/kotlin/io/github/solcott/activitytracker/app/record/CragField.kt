package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * The activity form's Crag strip (sites/crags): the crags near the activity's track ([nearby], nearest first, the one its time picks marked
 * [CragOption.fromTrack]) or, with none, the athlete's own ([yours], most visited first), the crag the activity visits as edited ([chosen],
 * null for none) and where that came from ([source]), and a search over every crag by name ([query], answered in [results]). Picks go to
 * [eventSink], which the strip's holder fills.
 */
@Immutable
data class CragField(
    val nearby: ImmutableList<CragOption> = persistentListOf(),
    /** The crags the athlete has been to; empty when the track has crags to offer. */
    val yours: ImmutableList<CragOption> = persistentListOf(),
    val chosen: CragOption? = null,
    val source: CragSource = CragSource.None,
    /** The crags the strip lists are still loading. */
    val loading: Boolean = false,
    /** The activity has a usable track the AppView matched crags near; without one the strip lists [yours]. */
    val hasTrack: Boolean = false,
    val query: TextFieldState = textFieldStateOf(""),
    val results: ImmutableList<CragOption> = persistentListOf(),
    /** The search has a query and found nothing. */
    val noResults: Boolean = false,
    val eventSink: (CragEvent) -> Unit = {},
) {
    /** Whether [option] is the crag the activity visits as edited. */
    fun isChosen(option: CragOption): Boolean = option.uri == chosen?.uri

    /** Whether None is chosen. */
    val noneChosen: Boolean
        get() = chosen == null
}

/** Where the Crag strip's choice came from. */
enum class CragSource {
    /** The track's time at the crag picked it. */
    Track,

    /** The athlete picked it. */
    Pick,

    /** No crag: none picked by the track, or the athlete chose None. */
    None,
}

/**
 * One crag the strip offers: its [uri], [name], how far from the track it is in metres ([distance], null for a search result), whether the
 * track's time picks it ([fromTrack]), whether its mark is a boulder field's ([boulder]) and the athlete's [visits] there for one of their
 * own crags.
 */
@Immutable
data class CragOption(
    val uri: String,
    val name: String,
    val area: String? = null,
    val distance: Int? = null,
    val fromTrack: Boolean = false,
    val boulder: Boolean = false,
    val visits: Int? = null,
)

sealed interface CragEvent {
    /** Picks the crag at [uri], or None for null. */
    data class Pick(val uri: String?) : CragEvent
}

/** What the Crag strip says (sites/crags), for the shared and the native strip. */
object CragStripTexts {
    val title: AppText = AppText.named("crag_strip_title")
    val none: AppText = AppText.named("crag_strip_none")
    val search: AppText = AppText.named("crag_strip_search")
    val searchHint: AppText = AppText.named("crag_strip_search_hint")
    val nearbyTitle: AppText = AppText.named("crag_strip_nearby")
    val yoursTitle: AppText = AppText.named("crag_strip_yours")
    val noResults: AppText = AppText.named("crag_strip_no_results")

    /** The closed strip's line: "Left Flank · from your track", "Left Flank · your pick", or "None". */
    fun summary(field: CragField): AppText {
        val chosen = field.chosen ?: return AppText.named("crag_strip_none_chosen")
        val name = AppText.written(chosen.name)
        return when (field.source) {
            CragSource.Track -> AppText.named("crag_strip_from_track", name)
            CragSource.Pick -> AppText.named("crag_strip_chosen", name)
            CragSource.None -> name
        }
    }

    /** The key the strip's None choice is listed under. */
    const val NONE_KEY: String = "none"

    /** The key of the strip's choice: the chosen crag's URI, or [NONE_KEY]. */
    fun selected(field: CragField): String = field.chosen?.uri ?: NONE_KEY

    /** The heading over [listed]: "Your crags" for the athlete's own; null for the track's, or with neither. */
    fun listedTitle(field: CragField): AppText? = yoursTitle.takeIf { field.yours.isNotEmpty() }

    /** The crags near the track as choices, nearest first, or the athlete's own, most visited first, then None. */
    fun listed(field: CragField, units: UnitSystem): List<ChoiceOption> =
        (field.nearby + field.yours).map { choice(it, units) } + ChoiceOption(NONE_KEY, none)

    /** The search's answers as choices. */
    fun results(field: CragField, units: UnitSystem): List<ChoiceOption> = field.results.map { choice(it, units) }

    /** The pick a choice's [key] sends: its crag, or None for [NONE_KEY]. */
    fun pick(key: String): CragEvent = CragEvent.Pick(key.takeIf { it != NONE_KEY })

    private fun choice(option: CragOption, units: UnitSystem): ChoiceOption =
        ChoiceOption(option.uri, AppText.written(option.name), line(option, units))

    /**
     * An option's line: the track's pick and its distance ("Your track · 40 m"), how far from the track it is, the athlete's visits, or its
     * area.
     */
    fun line(option: CragOption, units: UnitSystem): AppText? {
        val distance = option.distance?.let { StatText.distance(it.toDouble(), units) }
        return when {
            option.fromTrack -> AppText.dotted(listOfNotNull(AppText.named("crag_strip_track_pick"), distance))
            distance != null -> AppText.named("crag_strip_distance", distance)
            option.visits != null -> AppText.count("crag_strip_visits", option.visits)
            else -> option.area?.let(AppText::written)
        }
    }
}
