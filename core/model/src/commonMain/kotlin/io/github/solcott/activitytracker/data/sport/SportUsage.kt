package io.github.solcott.activitytracker.data.sport

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.app.ActivityType

/**
 * How often the signed-in athlete tracked each activity type lately ([RecentActivityTypes.usage]), which the type pickers order their
 * categories and sports by: what the athlete does most comes first, and the rest keeps the catalog's order ([SportCategory] by popularity,
 * a category's sports as [SportCatalog] lists them). Only ever ordering; never shown or stored.
 */
@Immutable
class SportUsage(private val counts: Map<ActivityType, Int>) {
    /** How many times [type] itself was tracked. */
    fun of(type: ActivityType): Int = counts[type] ?: 0

    /** How many times any of [types] was tracked. */
    fun ofAll(types: Collection<ActivityType>): Int = types.sumOf(::of)

    /**
     * A category's [types] in the order a picker lists them: each sport with its sub-sports beside it, the sports the athlete tracked most
     * first (counting their sub-sports), and within a sport the bare sport first, then its sub-sports most tracked first. Ties keep the
     * given order, so an athlete with no activities sees the catalog's.
     */
    fun order(types: List<ActivityType>): List<ActivityType> {
        val families = types.groupBy { it.sport }
        return families.values.sortedByDescending(::ofAll).flatMap { family ->
            family.filter { it.subSport == null } + family.filter { it.subSport != null }.sortedByDescending(::of)
        }
    }

    /** [items] with those whose types ([typesOf]) the athlete tracked most first; ties keep the given order. */
    fun <T> orderByUse(items: List<T>, typesOf: (T) -> Collection<ActivityType>): List<T> = items.sortedByDescending { ofAll(typesOf(it)) }

    override fun equals(other: Any?): Boolean = other is SportUsage && other.counts == counts

    override fun hashCode(): Int = counts.hashCode()

    companion object {
        /** Nothing tracked: every picker in the catalog's order. */
        val None: SportUsage = SportUsage(emptyMap())

        /** Each of [tracked] counted once per activity, and each of [recent] that none of those is counted once more. */
        fun of(tracked: List<ActivityType>, recent: List<ActivityType> = emptyList()): SportUsage {
            val counts = tracked.groupingBy { it }.eachCount().toMutableMap()
            recent.forEach { if (it !in counts) counts[it] = 1 }
            return SportUsage(counts)
        }
    }
}
