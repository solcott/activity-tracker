package io.github.solcott.activitytracker.app.gear

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.GearSportTotals
import io.github.solcott.activitytracker.lexicon.app.GearStarting
import io.github.solcott.activitytracker.lexicon.app.GearTotals
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.GearUsage
import io.github.solcott.activitytracker.lexicon.app.GearYearTotals
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.mainTotal
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.TimeZone

/**
 * Every string the gear item page's shared text names exists (dev/shared-display-text), as `SharedTextNamesTest` holds for
 * `:app-common-api`.
 */
class GearPageTextNamesTest {
    @Test
    fun everyPageTextNamesAString() {
        val page = GearSamples.pageWithParts.copy(retired = true)
        val component = page.components.first()
        val past = page.previous.first()
        val texts =
            UnitSystem.entries.map { units -> GearPageTexts.componentLine(component, units) } +
                listOfNotNull(
                    GearPageTexts.kindLine(page.gear),
                    GearPageTexts.notes(page),
                    GearPageTexts.componentDates(component, TimeZone.UTC),
                    GearPageTexts.componentDates(past, TimeZone.UTC),
                    GearPageTexts.mountDates(GearSamples.chainPage.mounts.first(), TimeZone.UTC),
                    GearPageTexts.componentActions(component),
                    GearPageTexts.pickerTitle(GearMountPicker(persistentListOf())),
                    GearPageTexts.pickerTitle(GearMountPicker(persistentListOf(), replacing = component)),
                    GearPageTexts.previousSummary(page.previous),
                    GearPageTexts.collectionsSummary(emptyList()),
                    GearPageTexts.linksSummary(listOf(LinkedSensor("e", "Garmin", "Edge 840", serialTail = "4821")), listOf("MOUNTAIN")),
                ) +
                ledgerTexts()
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    /** Every ledger line for an item of each main total, with years folded into Earlier, a selected year and starting usage. */
    private fun ledgerTexts(): List<AppText> {
        val totals = GearTotals(activities = 3, movingTime = 7_200, distance = 64_800, elevationGain = 820, elevationLoss = 900, days = 2)
        val years = (2018..2026).map { GearYearTotals(it, totals = totals) }
        val sports = listOf(GearSportTotals(Sport.RIDE, totals = totals), GearSportTotals(Sport.RUN, totals = totals))
        val types = listOf(GearType.BIKE, GearType.SKI, GearType.DIVE_GEAR, GearType.HELMET)
        return UnitSystem.entries.flatMap { units ->
            types.flatMap { type ->
                val page =
                    GearSamples.pageWithParts.copy(
                        gear = GearSamples.pageWithParts.gear.copy(type = type),
                        usage =
                            GearUsage(
                                totals.copy(dives = 2, bottomTime = 3_000),
                                bySport = sports,
                                byYear = years,
                                starting = GearStarting(2_000_000, time = 360_000),
                            ),
                    )
                val ledger = GearLedger.of(page, units)
                val parts = GearListTexts.totalParts(GearType.mainTotal(type), totals.copy(dives = 2), units)
                listOf(ledger.hero, ledger.heroLabel, ledger.heroNote, ledger.yearNoteAt(0), parts.value, parts.unit) +
                    (ledger.figures + ledger.table).flatMap { listOf(it.label, it.value) } +
                    ledger.years.flatMap { listOf(it.label, it.value, it.spoken) } +
                    ledger.sports.flatMap { listOf(it.label, it.value, it.count) }
            }
        }
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
