package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.sport.SportTypeGroup
import io.github.solcott.activitytracker.app.sport.SportTypeGroups
import io.github.solcott.activitytracker.app.sport.SportTypeSearch
import io.github.solcott.activitytracker.app.text.TextSource
import io.github.solcott.activitytracker.data.sport.SportCatalog
import io.github.solcott.activitytracker.data.sport.SportCategory
import io.github.solcott.activitytracker.data.sport.SportUsage
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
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
    /** Which dive types are offered: Edit keeps a dive a dive and never makes anything else one. */
    val dives: DiveTypes = DiveTypes.Any,
) {
    /** Whether the picker offers [type] at all, by [dives]. */
    fun offers(type: ActivityType): Boolean =
        when (dives) {
            DiveTypes.Any -> true
            DiveTypes.Only -> type.sport == Sport.DIVE
            DiveTypes.None -> type.sport != Sport.DIVE
        }

    /** The quick row as the picker offers it: [outdoorOnly] leaves out types that can't use GPS, for recording. */
    fun offeredQuickTypes(outdoorOnly: Boolean): List<ActivityType> = quickTypes.filter {
        offers(it) && !(outdoorOnly && SportCatalog.isIndoor(it))
    }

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
        SportTypeGroups.matching(outdoorOnly, usage) { offers(it) && matches(it) }

    /** [groups] for [query] ([SportTypeSearch.matches], the labels read by [source]): every type while nothing is typed. */
    fun groups(query: String, source: TextSource, outdoorOnly: Boolean): ImmutableList<SportTypeGroup> =
        groups(outdoorOnly) { SportTypeSearch.matches(it, query, source) }

    /** Whether the folded picker opens [category] at first: the one holding the [selected] type ([SportTypeGroups.startsOpen]). */
    fun startsOpen(category: SportCategory, outdoorOnly: Boolean): Boolean =
        SportTypeGroups.startsOpen(category, groups(outdoorOnly) { true }) { it == selected }
}

private const val RECENT_CHOICES = 4

/** Which dive types a type picker offers ([ActivityTypeField.dives]). */
enum class DiveTypes {
    /** Every type, dives among them. */
    Any,

    /** Dive types alone. */
    Only,

    /** Every type but dives. */
    None,
}

sealed interface ActivityTypeEvent {
    data class Select(val type: ActivityType) : ActivityTypeEvent
}
