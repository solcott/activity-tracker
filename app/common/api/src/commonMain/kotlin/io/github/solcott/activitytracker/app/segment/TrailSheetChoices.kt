package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.TrailCondition
import kotlinx.io.bytestring.ByteString

// What a rider's trail report sheet and a steward's status sheet both offer (segments/trail-reports, segments/trail-updates).

/** A condition tag in a sheet: its [value] (a [TrailCondition]), [label], whether it's [selected], and whether it's Closed ([warns]). */
@Immutable
data class TagToggle(val value: String, val label: AppText, val selected: Boolean = false) {
    val warns: Boolean
        get() = value == TrailCondition.CLOSED
}

/**
 * A photo picked for a report or an update: [key] names it in events; it shows from [url] (a held or served URL) or, picked just now, from
 * its [picked] bytes; [alt] its text.
 */
@Immutable
data class ReportPhotoChoice(
    val key: String,
    val url: String?,
    val alt: String?,
    val fromNonPublic: Boolean = false,
    val picked: ByteString? = null,
) {
    companion object {
        /** How many more photos a sheet holding [count] may take, at most [max]. */
        fun room(count: Int, max: Int): Int = (max - count).coerceAtLeast(0)
    }
}
