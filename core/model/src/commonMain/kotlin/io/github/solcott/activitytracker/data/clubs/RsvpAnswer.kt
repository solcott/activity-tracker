package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.github.solcott.activitytracker.lexicon.community.of

/** What a member answers an event. */
enum class RsvpAnswer(val status: String) {
    GOING(CalendarRsvpStatus.GOING),
    MAYBE(CalendarRsvpStatus.INTERESTED),
    NOT_GOING(CalendarRsvpStatus.NOT_GOING);

    companion object {
        /** The answer a `CalendarRsvpStatus` value shows as; null for none or one no one knows. */
        fun of(status: String?): RsvpAnswer? = status?.let { s -> entries.firstOrNull { it.status == CalendarRsvpStatus.of(s) } }
    }
}
