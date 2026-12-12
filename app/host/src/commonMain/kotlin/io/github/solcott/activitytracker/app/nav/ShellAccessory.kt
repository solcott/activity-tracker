package io.github.solcott.activitytracker.app.nav

/**
 * When iOS's tab bar accessory shows and as what (ui/app-shell): the feed's dusk pill on Feed while nothing records, and the recording on
 * every tab while one runs. A UI asks this rather than writing the rule itself.
 */
object ShellAccessory {
    /** Whether the accessory is the feed's pill (the week and Add): on Feed, while nothing records. The feed's bar then has no Add. */
    fun showsFeedPill(tab: TopLevelDestination, recording: Boolean): Boolean = tab == TopLevelDestination.Feed && !recording

    /** Whether the accessory shows at all: the feed's pill, or the recording on any tab. */
    fun shows(tab: TopLevelDestination, recording: Boolean): Boolean = recording || showsFeedPill(tab, recording)
}
