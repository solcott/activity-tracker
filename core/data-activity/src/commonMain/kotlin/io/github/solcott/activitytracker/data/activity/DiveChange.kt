package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import kotlinx.serialization.Serializable

/** A figure that is a token, as an edit leaves it: its new [value], or null for one the athlete cleared. */
@Serializable data class TokenEdit(val value: String? = null)

/**
 * The figures of a typed dive an edit changed (feed/dive-editor), each null when it didn't, in the record's units: centimeters, tenths of a
 * degree, seconds and millibar. The [tanks] change as one list, empty once the last is removed. On a recorded dive only what its form
 * offers changes (`corrected`), and its tanks as [recordedTanks].
 */
@Serializable
data class DiveChange(
    val maxDepth: FigureEdit? = null,
    val avgDepth: FigureEdit? = null,
    /** The water's temperature: it takes the place of the average temperature an older typed dive holds. */
    val minTemperature: FigureEdit? = null,
    val visibility: FigureEdit? = null,
    val bottomTime: FigureEdit? = null,
    val diveNumber: FigureEdit? = null,
    val waterType: TokenEdit? = null,
    val tanks: List<ActivityDiveTank>? = null,
    val recordedTanks: RecordedTanksChange? = null,
) {
    val isEmpty: Boolean
        get() = this == NONE

    /** This change followed by a [later] one, whose figures win. */
    fun then(later: DiveChange): DiveChange =
        DiveChange(
            maxDepth = later.maxDepth ?: maxDepth,
            avgDepth = later.avgDepth ?: avgDepth,
            minTemperature = later.minTemperature ?: minTemperature,
            visibility = later.visibility ?: visibility,
            bottomTime = later.bottomTime ?: bottomTime,
            diveNumber = later.diveNumber ?: diveNumber,
            waterType = later.waterType ?: waterType,
            tanks = later.tanks ?: tanks,
            recordedTanks = later.recordedTanks?.let { recordedTanks?.then(it) ?: it } ?: recordedTanks,
        )

    private companion object {
        val NONE = DiveChange()
    }
}

/**
 * This dive with [change] laid over it, on an activity now [seconds] long; null once nothing is left in it. New tanks bring their gases,
 * and the air use is worked out again when a figure it comes from changed (a new duration, [timeChanged], is one) and is gone when it no
 * longer can be. A dive computer's own stays otherwise, and so does everything the form doesn't offer.
 */
internal fun ActivityDive?.with(change: DiveChange?, seconds: Long, timeChanged: Boolean): ActivityDive? {
    if (change == null && !timeChanged) return this
    val stored = this ?: ActivityDive()
    val edit = change ?: DiveChange()
    val typed =
        stored.copy(
            maxDepth = edit.maxDepth.over(stored.maxDepth),
            avgDepth = edit.avgDepth.over(stored.avgDepth),
            minTemperature = edit.minTemperature.over(stored.minTemperature),
            visibility = edit.visibility.over(stored.visibility),
            bottomTime = edit.bottomTime.over(stored.bottomTime),
            diveNumber = edit.diveNumber.over(stored.diveNumber),
            waterType = if (edit.waterType == null) stored.waterType else edit.waterType.value,
            tanks = if (edit.tanks == null) stored.tanks else edit.tanks.take(ActivityDive.MAX_TANKS).ifEmpty { null },
            gases = if (edit.tanks == null) stored.gases else DiveTanks.gases(edit.tanks),
        )
    val breathed = timeChanged || edit.tanks != null || edit.avgDepth != null
    val whole =
        // The pressure rate is of the same tanks, depth and time, and only a dive computer gives it.
        if (breathed) typed.copy(rmv = DiveTanks.airUse(typed.tanks.orEmpty(), typed.avgDepth, seconds), sac = null) else typed
    return whole.orNull()
}

/** This draft with the figures of a dive typed into a new entry (feed/dive-editor), its tanks' gases and the air use they give. */
fun ActivityDraft.withDive(typed: DiveChange?): ActivityDraft = copy(dive = dive.with(typed, elapsed.inWholeSeconds, timeChanged = false))

/** This dive with [site] as its site's name, none when blank; null once nothing is left in it. */
internal fun ActivityDive?.withSite(site: String): ActivityDive? =
    (this ?: ActivityDive()).copy(site = site.trim().take(ActivityDive.MAX_SITE_LENGTH).ifEmpty { null }).orNull()

private fun ActivityDive.orNull(): ActivityDive? = takeIf { it != ActivityDive() }
