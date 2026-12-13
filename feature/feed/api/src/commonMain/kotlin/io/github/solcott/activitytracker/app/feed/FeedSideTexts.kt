package io.github.solcott.activitytracker.app.feed

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.lexicon.app.UpcomingClubEvent
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * What the wide feed's side column says (feed/feed-cards, ui/web-shell), for the shared column and the native one
 * (dev/shared-display-text): its cards' headings, Find athletes' field and line, and each Coming up row's day and date.
 */
object FeedSideTexts {
    /** How many events Coming up lists. */
    const val COMING_UP = 3

    fun yourClubs(): AppText = AppText.named("feed_side_your_clubs")

    fun comingUp(): AppText = AppText.named("feed_side_coming_up")

    /** What Coming up says while no event is coming up in the athlete's clubs. */
    fun noEvents(): AppText = AppText.named("feed_side_no_events")

    fun findAthletes(): AppText = AppText.named("feed_side_find_athletes")

    /** Find athletes' field, while blank. */
    fun findHint(): AppText = AppText.named("feed_side_find_hint")

    /** The line under Find athletes' field. */
    fun findLine(): AppText = AppText.named("feed_side_find_line")

    /** A Coming up row's day and date, read in [zone]: "Sat, Dec 13". */
    fun date(upcoming: UpcomingClubEvent, zone: TimeZone): AppText =
        DateText.weekdayDate(upcoming.event.startsAt.toLocalDateTime(zone).date)

    /** A Coming up row's second line: the club's name. */
    fun club(upcoming: UpcomingClubEvent): AppText = AppText.written(upcoming.club.displayName)

    /** A Coming up row's line under its name: the day and date, then the club, "Sat, Dec 13 · Lone Peak Runners". */
    fun summary(upcoming: UpcomingClubEvent, zone: TimeZone): AppText = AppText.dotted(date(upcoming, zone), club(upcoming))
}
