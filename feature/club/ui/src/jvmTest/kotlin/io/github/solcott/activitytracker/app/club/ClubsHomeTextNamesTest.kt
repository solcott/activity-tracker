package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every string the Clubs tab, Discover and the club row choose exists (dev/shared-display-text). */
class ClubsHomeTextNamesTest {
    @Test
    fun everyNameTheClubsTabAndItsRowsChooseHasItsString() {
        val one = ClubsHomeSamples.all.getValue("loaded")
        val three = ClubsHomeSamples.variants.getValue("threeInvites")
        val clubs = ClubsHomeSamples.nearby + one.clubs + one.requested
        val searches = ClubDiscoverSamples.all.values + ClubDiscoverSamples.variants.values
        val texts =
            listOfNotNull(
                one.yoursHeading,
                one.inviteTitle,
                one.inviteLine,
                one.inviteLabel,
                one.inviteView,
                three.inviteTitle,
                three.inviteLabel,
            ) +
                one.viewLabels +
                searches.flatMap { listOfNotNull(ClubSearchTexts.heading(it), ClubSearchTexts.prompt(it), ClubSearchTexts.empty(it)) } +
                listOf(ClubSearchTexts.sportChoice(null), ClubSearchTexts.sportChoice("ride")) +
                clubs.flatMap { club ->
                    ClubRowKind.entries.flatMap { kind ->
                        listOfNotNull(
                            ClubRowTexts.rowLabel(club, kind, UnitSystem.Metric, ranked = true),
                            ClubRowTexts.rowBadge(club, kind),
                        )
                    }
                }
        val known = Res.allStringResources.keys + Res.allPluralStringResources.keys
        val missing = texts.flatMap(::names).distinct().filterNot { it in known || it.startsWith("segment_sport_") }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
