package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.lexicon.app.ActivityRace

/**
 * The racer's choice to be shown on a race's results (segments/race-boards, design 3B), in the words every place that offers it shares: the
 * race page's RSVP bar and the board's notice (the club feature's `RaceTexts`) and the athlete's own activity's Race card (the detail
 * feature), which can't see each other's texts.
 */
object RaceChoiceTexts {
    /** "Show me on this race's results": the switch's label wherever it shows. */
    val showMe: AppText = AppText.named("race_show_me")

    /** "Race": the activity page's heading over its Race cards. */
    val heading: AppText
        get() = ClubEventTexts.race

    /** "Finished in 1:58:30": an activity's time over the race's course. */
    fun finished(elapsedSeconds: Int): AppText =
        AppText.named("race_finished_in", AppText.written(StatText.duration(elapsedSeconds.toLong().coerceAtLeast(0))))

    /** "Corner Canyon Classic · Finished in 1:58:30": the race an activity finished, and its time, as one line. */
    fun line(race: ActivityRace): AppText = AppText.dotted(AppText.written(race.name), finished(race.elapsedSeconds))
}
