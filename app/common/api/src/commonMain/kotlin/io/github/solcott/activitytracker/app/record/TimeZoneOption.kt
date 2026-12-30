package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText

/** A region zone ("America/Cancun") and its offset from UTC ("UTC-05:00") when the activity started. */
@Immutable data class TimeZoneOption(val id: String, val offset: String)

/** What a time zone field says, on import and in Edit activity's When strip, and how typing finds a zone. */
object TimeZoneTexts {
    val label: AppText = AppText.named("import_time_zone")

    /** "America/New York (UTC-04:00)". */
    fun option(zone: TimeZoneOption): AppText =
        AppText.named("import_time_zone_option", AppText.written(cityName(zone)), AppText.written(zone.offset))

    /** Those of [zones] that [query] finds by part of their city ("cancun", "new york") or offset ("utc+8"); all for a blank query. */
    fun find(zones: List<TimeZoneOption>, query: String): List<TimeZoneOption> {
        val key = searchKey(query.trim())
        return if (key.isEmpty()) zones.toList() else zones.filter { key in searchKey("${cityName(it)} ${it.offset}") }
    }

    /** Zone ids spell spaces as underscores. */
    private fun cityName(zone: TimeZoneOption) = zone.id.replace('_', ' ')

    /** Folds case, and lets "utc+8" find "UTC+08:00". */
    private fun searchKey(text: String): String = text.lowercase().replace("+0", "+").replace("-0", "-")
}
