package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.app.text.AppText
import kotlinx.collections.immutable.persistentListOf

/** The save bar's two lines for an edit form ([SavesChanges]), from the names of what changed, as the form titles them. */
object ChangeTexts {
    /** How many names a change line lists before "and N more". */
    const val MAX_NAMED = 3

    /** "2 changes", or "No changes". */
    fun title(count: Int): AppText = if (count == 0) AppText.named("edit_no_changes") else AppText.count("edit_changes", count)

    /** "Photo, Display name, Bio and 1 more": at most [max] names, then how many more; "Nothing to save yet" with none. */
    fun line(names: List<AppText>, max: Int = MAX_NAMED): AppText {
        val shown = AppText.joined(names.take(max)) ?: return AppText.named("edit_nothing_to_save")
        val more = names.size - max
        return if (more <= 0) shown else AppText.Plural("edit_changes_and_more", more, persistentListOf(shown, AppText.whole(more)))
    }

    /** The second line while [problem] holds Save back ("Fix Max heart rate to save"), else [names] as [line] gives them. */
    fun line(names: List<AppText>, problem: AppText?): AppText = problem ?: line(names)

    /**
     * Whether an edit form's Save can be pressed ([SavesChanges.canSave]): what it edits has [loaded], something [changed], every field
     * holds a value it takes ([valid]), and no save is running ([saving]).
     */
    fun canSave(loaded: Boolean, changed: Boolean, valid: Boolean, saving: Boolean): Boolean = loaded && changed && valid && !saving
}
