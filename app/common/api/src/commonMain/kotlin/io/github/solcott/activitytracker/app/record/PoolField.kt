package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.units.UnitFactors.CM_PER_M
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.PoolLengths
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import io.github.solcott.activitytracker.lexicon.app.admits
import kotlin.math.roundToLong
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The pools the Pool strip names, each its length in centimeters; [Other]'s is typed. */
@Suppress("MagicNumber") // Each pool's length, named by its entry.
enum class PoolKind(val centimeters: Int?) {
    Meters25(2_500),
    Meters50(5_000),
    Yards25(2_286),
    Other(null);

    companion object {
        /** The kind a pool of [centimeters] is. */
        fun of(centimeters: Int): PoolKind = entries.firstOrNull { it.centimeters == centimeters } ?: Other
    }
}

/** A pool's length, said in yards or in meters. */
@Immutable
data class PoolSize(val centimeters: Int, val inYards: Boolean) {
    /** The meters [count] lengths of it come to, to the nearest one. */
    fun meters(count: Int): Long = (count.toLong() * centimeters / CM_PER_M.toDouble()).roundToLong()

    companion object {
        /** A pool of [centimeters] in the unit it was built in: yards when it's whole yards. */
        fun of(centimeters: Int): PoolSize = PoolSize(centimeters, inYards = PoolLengths.wholeYards(centimeters) != null)
    }
}

/** Where the pool a strip starts from is from (record/manual-entry). */
enum class PoolSource {
    /** The athlete's latest swim at the entry's venue. */
    LastSwimThere,

    /** The venue's own pool length. */
    Venue,

    /** Their latest pool swim anywhere. */
    LastSwim,
}

/** A pool to start from, until the athlete picks one: its [source], and the venue's name when that is known and what it's from. */
@Immutable data class PoolSuggestion(val centimeters: Int, val source: PoolSource, val venue: String? = null)

/**
 * The activity forms' Pool strip (record/manual-entry), for a pool swim typed by hand: its pool and how many lengths were swum. Everything
 * goes to [eventSink], which the strip's holder fills.
 */
@Immutable
data class PoolField(
    /** The pool chosen, or the one [suggested]; null for none. */
    val kind: PoolKind? = null,
    /** Another pool's length, in yards or meters ([otherInYards]). */
    val other: EntryFigureField = EntryFigureField(),
    val otherInYards: Boolean = false,
    val lengths: EntryFigureField = EntryFigureField(),
    /** The pool and the lengths as they'd be saved; null for none, so while a pool is only suggested. */
    val pool: PoolSize? = null,
    val count: Int? = null,
    /** Where the pool is from, while the athlete hasn't picked one. */
    val suggested: PoolSuggestion? = null,
    /** Lengths need a pool, and none is chosen. */
    val needsPool: Boolean = false,
    /** The pool can be taken off again: one is chosen, with no lengths in it. */
    val canClear: Boolean = false,
    /** The form's own, which the distance is also said in. */
    val units: UnitSystem = UnitSystem.Metric,
    val eventSink: (PoolEvent) -> Unit = {},
) {
    /** The named pools and Other, in order. */
    val pools: ImmutableList<PoolChoice>
        get() = PoolKind.entries.map { PoolChoice(it, it == kind) }.toImmutableList()

    /** Another pool's length is typed. */
    val typesOther: Boolean
        get() = kind == PoolKind.Other

    /** The entry's distance is what its lengths come to, so it isn't typed. */
    val givesDistance: Boolean
        get() = pool != null && count != null

    companion object {
        /** 5 to 100 m, in centimeters. */
        const val MIN_POOL: Long = 500
        const val MAX_POOL: Long = 10_000
        const val MAX_LENGTHS: Long = 10_000

        /** Whether an activity of [type] is a swim a venue's pool admits: Swim and Pool Swim, not open water. */
        fun isPoolSwim(type: ActivityType): Boolean =
            type.sport == Sport.SWIM && VenueFacility.admits(VenueFacility.POOL, type.sport, type.subSport)
    }
}

/** A pool to pick. */
@Immutable
data class PoolChoice(val kind: PoolKind, val selected: Boolean) {
    val name: AppText
        get() = PoolTexts.name(kind)

    /** What a screen reader calls it: "25 meters". */
    val spokenName: AppText
        get() = PoolTexts.spokenName(kind)

    /** What choosing it sends. */
    val pick: PoolEvent
        get() = PoolEvent.PoolPicked(kind)
}

sealed interface PoolEvent {
    data class PoolPicked(val kind: PoolKind) : PoolEvent

    /** Reads another pool's length in yards or in meters; the digits stay. */
    data class OtherInYards(val yards: Boolean) : PoolEvent

    /** Takes the pool off a swim with no lengths. */
    data object ClearPool : PoolEvent
}
