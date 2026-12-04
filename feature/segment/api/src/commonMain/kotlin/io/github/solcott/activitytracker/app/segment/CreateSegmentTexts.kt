package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.SegmentView

/**
 * What the create-segment form says (segments/segment-creation, dev/shared-display-text), chosen here for the shared and the native form.
 */
@Suppress("TooManyFunctions") // One per line of the form, its strips and its bar, so both UIs read the same words.
object CreateSegmentTexts {
    /** The slider's title. */
    val range: AppText = AppText.named("segment_create_range")

    /** The slider's two ends, as assistive technology names them. */
    val startThumb: AppText = AppText.named("segment_create_start")
    val endThumb: AppText = AppText.named("segment_create_end")

    /** Where an end of the stretch is: "480 m along the route". */
    fun along(meters: Double, units: UnitSystem): AppText = AppText.named("segment_create_along", StatText.distance(meters, units))

    /**
     * What the chosen stretch is: its length and sport group ("960 m · Ride"), or why it can't be a segment (too short for its sport group,
     * too long, or across a privacy zone, a hidden end or a break). [selectionFails] says which.
     */
    fun selection(state: CreateSegmentState, units: UnitSystem): AppText {
        val sport = state.sport?.let(SegmentTexts::sportGroup) ?: AppText.written("")
        return when (val selection = state.selection) {
            is SelectionCheck.Ok -> AppText.dotted(StatText.distance(selection.meters, units), sport)
            is SelectionCheck.TooShort ->
                AppText.named("segment_create_too_short", sport, StatText.distance(selection.minMeters.toDouble(), units))
            is SelectionCheck.TooLong -> AppText.named("segment_create_too_long", StatText.distance(selection.maxMeters.toDouble(), units))
            SelectionCheck.CrossesGap -> AppText.named("segment_create_crosses_gap")
        }
    }

    /** Whether [selection] says why the stretch can't be a segment, which the forms show as an error. */
    fun selectionFails(state: CreateSegmentState): Boolean = state.selection !is SelectionCheck.Ok

    /** The Stretch strip's title. */
    val stretchTitle: AppText = AppText.named("segment_create_stretch")

    /** The Stretch strip's trailing value: the chosen range along the route ("0.40 km – 1.36 km"), which the slider sets. */
    fun stretchValue(state: CreateSegmentState, units: UnitSystem): AppText =
        AppText.named(
            "segment_create_range_value",
            StatText.distance(state.start.toDouble(), units),
            StatText.distance(state.end.toDouble(), units),
        )

    /** The stretch's length when it can be a segment, else none. */
    private fun length(state: CreateSegmentState, units: UnitSystem): AppText? =
        (state.selection as? SelectionCheck.Ok)?.let { StatText.distance(it.meters, units) }

    /** The Stretch strip's summary: why the stretch can't be a segment, which the forms show in the error colour; null when it can. */
    fun stretchSummary(state: CreateSegmentState, units: UnitSystem): AppText? = selection(state, units).takeIf { selectionFails(state) }

    /** The Name strip's label with the segment's sport group ("Name · Ride"). */
    fun nameTitle(state: CreateSegmentState): AppText {
        val name = AppText.named("segment_create_name")
        return state.sport?.let { AppText.dotted(name, SegmentTexts.sportGroup(it)) } ?: name
    }

    /** The Name strip's summary: the name as typed, trimmed, or "Not named yet". */
    fun nameSummary(name: String): AppText =
        name.trim().takeIf { it.isNotEmpty() }?.let(AppText::written) ?: AppText.named("create_place_unnamed")

    /** The Who sees it strip's title. */
    val visibilityTitle: AppText = AppText.named("activity_form_visibility")

    /** The Who sees it strip's summary: "Public, whatever this activity's visibility". */
    val visibilitySummary: AppText = AppText.named("segment_create_who")

    /**
     * The figures under the map in [units]: the stretch's Length and where it starts along the route ("0.40 km"), the length left out when
     * the stretch can't be a segment.
     */
    fun figures(state: CreateSegmentState, units: UnitSystem): List<SegmentFigure> =
        listOfNotNull(
            length(state, units)?.let { SegmentFigure(it, AppText.named("segment_create_figure_length")) },
            SegmentFigure(StatText.distance(state.start.toDouble(), units), AppText.named("segment_create_figure_start")),
        )

    /** The publish bar's first line: "Publishes the segment". */
    val barTitle: AppText = AppText.named("segment_create_bar_title")

    /**
     * The publish bar's second line: what it makes public ("Line and name · public whatever this activity's visibility"), or why Publish is
     * unavailable: the stretch's problem, today's allowance used, or "Name the segment to publish".
     */
    fun barLine(state: CreateSegmentState, units: UnitSystem): AppText =
        when {
            selectionFails(state) -> selection(state, units)
            state.limitReached -> AppText.named("create_place_bar_limit")
            !state.named -> AppText.named("segment_create_bar_unnamed")
            else -> AppText.named("segment_create_bar_line")
        }

    /** Publish, or "Publishing…" while it runs. */
    fun publish(publishing: Boolean): AppText = AppText.named(if (publishing) "action_publishing" else "segment_create_publish")

    /** Why no segment can be made from the activity. */
    fun unavailable(reason: CreateSegmentUnavailable): AppText =
        AppText.named(
            when (reason) {
                CreateSegmentUnavailable.NoRoute -> "segment_create_no_route"
                CreateSegmentUnavailable.NoSportGroup -> "segment_create_no_sport"
                CreateSegmentUnavailable.AllHidden -> "segment_create_all_hidden"
            },
        )

    /** What publishing makes public, then, when the segment [namesActivity], that it links to the activity: one paragraph. */
    fun publicNote(namesActivity: Boolean): AppText {
        val public = AppText.named("segment_create_public")
        return AppText.sentences(listOfNotNull(public, AppText.named("segment_create_links_activity").takeIf { namesActivity })) ?: public
    }

    /** An existing segment the stretch duplicates: its name and length ("Ridge climb · 1.0 km"). */
    fun duplicate(segment: SegmentView, units: UnitSystem): AppText =
        AppText.dotted(AppText.written(segment.currentName), StatText.distance(segment.distanceMeters.toDouble(), units))
}
