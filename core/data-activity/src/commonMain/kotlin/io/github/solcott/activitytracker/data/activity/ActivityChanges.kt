package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.AtUri

/**
 * An edit's changes to the fields their category places, each null when unchanged: the [gear], in place of the activity's, the [crag] and
 * [venue] picks, by the Map category (sites/crags, sites/venues), the [ticks] (climbing/route-ticks), the [sets] (feed/set-editor), and the
 * [figures], those of a manual entry, each by its own category (record/manual-entry), or, with [recording], typed into a recording
 * (feed/figure-corrections). [rebuild] is what rebuilding the combined activity it's in needs ([ActivityManager.readForRebuild]).
 */
@Suppress("LongParameterList") // One per field a category places.
class ActivityChanges(
    val gear: List<AtUri>? = null,
    val crag: CragChange? = null,
    val ticks: TicksChange? = null,
    val venue: VenueChange? = null,
    val sets: SetsChange? = null,
    val figures: FiguresChange? = null,
    val rebuild: CombinedRebuild? = null,
    val recording: RecordingCharts? = null,
) {
    /** Whether any field changed. */
    val any: Boolean
        get() = gear != null || crag != null || ticks != null || venue != null || sets != null || figures != null
}
