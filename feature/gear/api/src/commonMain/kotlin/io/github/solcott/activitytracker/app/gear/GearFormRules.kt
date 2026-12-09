package io.github.solcott.activitytracker.app.gear

/** The rules the gear form and the collection form share, so their Save and Name and notes behave alike (gear/gear-items). */
internal object GearFormRules {
    /** Save can be pressed: once the form [shows] it, not while [saving], and for a saved one only with [changes]. */
    fun canSave(shows: Boolean, saving: Boolean, isNew: Boolean, changes: List<GearChange>): Boolean =
        shows && !saving && (isNew || changes.isNotEmpty())

    /** Name and notes opens by itself on a new one, and after a save refused for want of a name. */
    fun opensName(isNew: Boolean, nameMissing: Boolean): Boolean = isNew || nameMissing
}
