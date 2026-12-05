package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import io.github.solcott.activitytracker.app.detail.timeFormat
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringArrayResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.format
import kotlinx.datetime.format.DateTimeFormat
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringArrayResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.getStringArray
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/**
 * This text as the shared UI's strings read it (dev/shared-display-text). Shared code chooses the string and its arguments
 * (`:app-common-api`'s `StatText`, `LabelText`, `ErrorTexts`); this only reads the resource, which needs a composition. A name with no
 * string reads as its fallback, or as the name itself, as it does in the native iOS UI.
 */
// Compose's resource readers take a string's arguments as varargs, and a choice of text holds them as a list.
@Suppress("SpreadOperator")
@Composable
fun AppText.string(): String =
    when (this) {
        is AppText.Written -> text
        is AppText.Named -> {
            val resource = Res.allStringResources[name]
            when {
                resource != null -> stringResource(resource, *args.map { it.string() }.toTypedArray())
                else -> arrayItem(name) ?: fallback?.string() ?: name
            }
        }
        is AppText.Plural -> {
            val resource = Res.allPluralStringResources[name]
            if (resource != null) pluralStringResource(resource, quantity, *args.map { it.string() }.toTypedArray()) else name
        }
        is AppText.Time -> format(LocalTimeZone.current, timeFormat())
        is AppText.Zone -> zoneName(zoneId, epochSeconds, long)
    }

/**
 * This text as [string] reads it, but outside composition, for a UI that has too many texts to read in one (a chart's readout for each of
 * its points). A time of day reads in [zone] (unless it carries its own offset) with [timeFormat], which the caller read in composition.
 */
@Suppress("SpreadOperator") // As in string().
suspend fun AppText.load(zone: TimeZone, timeFormat: DateTimeFormat<LocalDateTime>): String =
    when (this) {
        is AppText.Written -> text
        is AppText.Named -> {
            val resource = Res.allStringResources[name]
            when {
                resource != null -> getString(resource, *args.map { it.load(zone, timeFormat) }.toTypedArray())
                else -> loadArrayItem(name) ?: fallback?.load(zone, timeFormat) ?: name
            }
        }
        is AppText.Plural -> {
            val resource = Res.allPluralStringResources[name]
            if (resource != null) getPluralString(resource, quantity, *args.map { it.load(zone, timeFormat) }.toTypedArray()) else name
        }
        is AppText.Time -> format(zone, timeFormat)
        is AppText.Zone -> zoneName(zoneId, epochSeconds, long)
    }

/** The time of day, in its own offset when it carries one, else in [zone]. */
private fun AppText.Time.format(zone: TimeZone, timeFormat: DateTimeFormat<LocalDateTime>): String {
    val shown = utcOffsetMinutes?.let { UtcOffset(seconds = it * SECONDS_PER_MINUTE).asTimeZone() } ?: zone
    return Instant.fromEpochSeconds(epochSeconds).toLocalDateTime(shown).format(timeFormat)
}

/**
 * The item a name like `segment_rank_ordinals_2` names: the `<string-array>` before the last `_` and the index after it, the name the iOS
 * String Catalog gives each item too. Null when no array has that name or index.
 */
@Composable private fun arrayItem(name: String): String? = arrayRef(name)?.let { stringArrayResource(it.resource).getOrNull(it.index) }

/** [arrayItem], outside composition. */
private suspend fun loadArrayItem(name: String): String? = arrayRef(name)?.let { getStringArray(it.resource).getOrNull(it.index) }

/** Whether [name] is an item of a shared `<string-array>`, as [arrayItem] reads it. */
fun isStringArrayItem(name: String): Boolean = arrayRef(name) != null

/** A `<string-array>` and an index into it, as a name like `segment_rank_ordinals_2` gives them. */
private class ArrayRef(val resource: StringArrayResource, val index: Int)

/** The array before [name]'s last `_` and the index after it, or null when no array has that name or the rest isn't a number. */
private fun arrayRef(name: String): ArrayRef? {
    val split = name.lastIndexOf('_')
    val index = name.substring(split + 1).toIntOrNull()
    val resource = if (split > 0) Res.allStringArrayResources[name.substring(0, split)] else null
    return if (resource == null || index == null) null else ArrayRef(resource, index)
}
