package io.github.solcott.activitytracker.app.ui

/**
 * The time zone [zoneId] as the device's locale names it at the moment [epochSeconds], daylight time included: its short name ("MST") or,
 * when [long], its full one ("Mountain Standard Time"); [zoneId] itself when the platform doesn't know it (`AppText.Zone`).
 */
expect fun zoneName(zoneId: String, epochSeconds: Long, long: Boolean): String
