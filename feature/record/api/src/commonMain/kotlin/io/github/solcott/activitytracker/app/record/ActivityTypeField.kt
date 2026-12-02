package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.sport.SportTypeGroup
import io.github.solcott.activitytracker.app.sport.SportTypeGroups
import io.github.solcott.activitytracker.app.sport.SportTypeSearch
import io.github.solcott.activitytracker.app.text.TextSource
import io.github.solcott.activitytracker.data.sport.SportCatalog
import io.github.solcott.activitytracker.data.sport.SportUsage
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import kotlinx.collections.immutable.ImmutableList

/**
 * The activity type picker of the record, manual entry and import forms: the [selected] type, the quick row of [quickTypes], and every type
 * by category in [usage]'s order ([groups]). A pick goes to [eventSink], which the type's holder fills.
 */
@Immutable
data class ActivityTypeField(
    val selected: ActivityType,
    /** Recently tracked types, then the common ones. */
    val quickTypes: ImmutableList<ActivityType>,
    val eventSink: (ActivityTypeEvent) -> Unit = {},
    /** How often the athlete tracked each type lately, which orders [groups]. */
    val usage: SportUsage = SportUsage.None,
) {
    /** The quick row as the picker offers it: [outdoorOnly] leaves out types that can't use GPS, for recording. */
    fun offeredQuickTypes(outdoorOnly: Boolean): List<ActivityType> = quickTypes.filter { !(outdoorOnly && SportCatalog.isIndoor(it)) }

    /**
     * The few chips Record's Ready step offers ([count], most recent first, [outdoorOnly] as for [offeredQuickTypes]), with the full picker
     * one tap away. The chosen type is always among them: a type picked from the full picker takes the last chip, so the others don't move.
     */
    fun recentChoices(outdoorOnly: Boolean, count: Int = RECENT_CHOICES): List<ActivityType> {
        val recent = offeredQuickTypes(outdoorOnly).take(count)
        return if (selected in recent) recent else recent.take(count - 1) + selected
    }

    /** The categories the picker lists, the athlete's most tracked first, with the types [matches] keeps ([SportTypeGroups.matching]). */
    fun groups(outdoorOnly: Boolean, matches: (ActivityType) -> Boolean): ImmutableList<SportTypeGroup> =
        SportTypeGroups.matching(outdoorOnly, usage, matches)

    /** [groups] for [query] ([SportTypeSearch.matches], the labels read by [source]): every type while nothing is typed. */
    fun groups(query: String, source: TextSource, outdoorOnly: Boolean): ImmutableList<SportTypeGroup> =
        SportTypeGroups.matching(query, source, outdoorOnly, usage)
}

private const val RECENT_CHOICES = 4

sealed interface ActivityTypeEvent {
    data class Select(val type: ActivityType) : ActivityTypeEvent
}
