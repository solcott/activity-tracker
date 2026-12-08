package io.github.solcott.activitytracker.data.segments

import io.github.solcott.activitytracker.lexicon.app.GroupMode

/** The athlete's grouping choice as read (feed/group-activities): never chosen (no record), off, or with whom. */
enum class GroupChoice(val mode: String?) {
    NEVER_ASKED(null),
    OFF(GroupMode.OFF),
    /** Grouped only with opted-in athletes they follow or who follow them. */
    CONNECTED(GroupMode.CONNECTED),
    /** Grouped with any opted-in athlete. */
    ANYONE(GroupMode.ANYONE);

    val isOn: Boolean
        get() = this == CONNECTED || this == ANYONE

    companion object {
        /** The choice a stored [mode] means; an unknown one counts as [OFF]. */
        fun of(mode: String): GroupChoice = entries.firstOrNull { it.mode == mode && it != NEVER_ASKED } ?: OFF
    }
}
