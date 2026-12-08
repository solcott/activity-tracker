package io.github.solcott.activitytracker.data.moderation

/** A report's limits (moderation/reports), which the report sheet and the data layer share. */
object ReportLimits {
    /** The note's limit in the sheet; a photo's position is added in front, within the lexicon's 2000. */
    const val MAX_NOTE_LENGTH = 1900
}
