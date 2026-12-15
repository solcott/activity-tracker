package io.github.solcott.activitytracker.app.detail

import io.github.solcott.activitytracker.app.club.RaceSamples
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRace
import kotlinx.collections.immutable.persistentListOf

/** The activity page's Race card (segments/race-boards, design 3B), apart from [ActivityDetailSamples]. */
object ActivityDetailRaceSamples {
    /** Corner Canyon Classic as the athlete's own ride from May 16 finished it in 1:58:30 (segments/race-boards). */
    private fun finishedRace(shown: Boolean): ActivityRace =
        ActivityRace(
            RaceSamples.classic.uri,
            name = RaceSamples.classic.name,
            elapsedSeconds = 7_110,
            shownOnResults = shown,
            optIn = Fixed.uri(Fixed.ALICE, Nsid.FEED_RACE_RESULTS_OPT_IN, "3kopt").takeIf { shown },
        )

    /**
     * The athlete's own ride that finished a race (segments/race-boards, design 3B): its Race card with the switch off, on, and with the
     * sign-in-again note for a session that can't make the choice.
     */
    val variants: Map<String, ActivityDetailState>
        get() {
            fun own(shown: Boolean, canChoose: Boolean = true): ActivityDetailState {
                val race = finishedRace(shown)
                val page =
                    ActivityDetailSamples.page.copy(
                        viewerDid = Fixed.ALICE,
                        isOwn = true,
                        partners = persistentListOf(),
                        races = persistentListOf(ActivityRaceCard(race, shown = race.shownOnResults)),
                        canChooseRace = canChoose,
                    )
                return ActivityDetailState(ContentStates.loaded(page), eventSink = {})
            }
            return mapOf(
                "raceOff" to own(shown = false),
                "raceOn" to own(shown = true),
                "raceSignIn" to own(shown = false, canChoose = false),
            )
        }
}
