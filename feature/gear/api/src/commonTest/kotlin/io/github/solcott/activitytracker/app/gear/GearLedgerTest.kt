package io.github.solcott.activitytracker.app.gear

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.GearSportTotals
import io.github.solcott.activitytracker.lexicon.app.GearStarting
import io.github.solcott.activitytracker.lexicon.app.GearTotals
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.GearUsage
import io.github.solcott.activitytracker.lexicon.app.GearView
import io.github.solcott.activitytracker.lexicon.app.GearYearTotals
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** The gear page's ledger, which both UIs lay out (gear/gear-usage, "The gear page leads with its main total", "A year's share"). */
class GearLedgerTest {
    private val metric = UnitSystem.Metric

    private fun view(type: String, kind: String? = null) =
        GearView(AtUri("at://did:plc:alice/app.activitytracker.gear.item/x"), name = "Item", type = type, kind = kind)

    @Suppress("LongParameterList") // Every total, named at each call.
    private fun totals(
        activities: Long = 0,
        movingTime: Long = 0,
        distance: Long = 0,
        elevationGain: Long = 0,
        elevationLoss: Long = 0,
        days: Long = 0,
        dives: Long? = null,
        bottomTime: Long? = null,
    ) =
        GearTotals(
            activities,
            movingTime = movingTime,
            distance = distance,
            elevationGain = elevationGain,
            elevationLoss = elevationLoss,
            days = days,
            dives = dives,
            bottomTime = bottomTime,
        )

    private fun page(
        type: String,
        totals: GearTotals,
        byYear: List<GearYearTotals> = emptyList(),
        bySport: List<GearSportTotals> = emptyList(),
        starting: GearStarting? = null,
    ) = GearPage(view(type), GearUsage(totals, bySport = bySport, byYear = byYear, starting = starting), retired = false, isOwner = true)

    private fun labels(figures: List<LabeledText>) = figures.map { it.label }

    private val activities = AppText.named("gear_page_activity_count")
    private val movingTime = AppText.named("gear_page_moving_time")
    private val days = AppText.named("gear_page_days")
    private val distance = AppText.named("gear_page_distance")
    private val elevationGain = AppText.named("gear_page_elevation_gain")
    private val vertical = AppText.named("gear_page_elevation_loss")
    private val dives = AppText.named("gear_page_dives")
    private val bottomTime = AppText.named("gear_page_bottom_time")

    @Test
    fun theMetresDescendedAreDescentBesideADistanceAndVerticalWhereTheyLead() {
        val climbed = totals(activities = 4, movingTime = 14_400, distance = 80_000, elevationGain = 1_200, elevationLoss = 1_150, days = 4)
        val bike = GearLedger.of(page(GearType.BIKE, climbed), metric)
        assertEquals(listOf(elevationGain, AppText.named("stat_descent")), labels(bike.table))
        val skis = GearLedger.of(page(GearType.SKI, climbed), metric)
        assertEquals(vertical, skis.heroLabel)
    }

    @Test
    fun aBikeLeadsWithDistanceAndNamesItsStartingUsage() {
        val bike =
            page(
                GearType.BIKE,
                totals(activities = 42, movingTime = 180_000, distance = 3_200_000, elevationGain = 21_000, days = 38),
                byYear =
                    listOf(
                        GearYearTotals(2026, totals = totals(activities = 30, distance = 720_000)),
                        GearYearTotals(2025, totals = totals(activities = 12, distance = 480_000)),
                    ),
                bySport =
                    listOf(
                        GearSportTotals("ride", totals = totals(activities = 30, distance = 900_000), subSport = "gravel"),
                        GearSportTotals("ride", totals = totals(activities = 12, distance = 300_000), subSport = "road"),
                    ),
                starting = GearStarting(distance = 2_000_000),
            )
        val ledger = GearLedger.of(bike, metric)

        assertEquals(GearTexts.distance(3_200_000, metric), ledger.hero)
        assertEquals(distance, ledger.heroLabel)
        assertEquals(
            AppText.dotted(distance, AppText.named("gear_ledger_starting", GearTexts.distance(2_000_000, metric))),
            ledger.heroNote,
        )
        assertEquals(listOf(activities, movingTime, days), labels(ledger.figures))
        assertEquals(AppText.whole(42), ledger.figures[0].value)
        assertEquals(listOf(elevationGain), labels(ledger.table))
        assertEquals(StatText.elevation(21_000.0, metric), ledger.table[0].value)

        assertEquals(listOf(2025, 2026), ledger.years.map { it.year }, "oldest first")
        assertEquals(listOf(480_000f / 720_000f, 1f), ledger.years.map { it.fraction })
        assertEquals(GearTexts.distance(480_000, metric), ledger.years[0].value)
        assertEquals(
            AppText.named(
                "gear_ledger_year_description",
                AppText.written("2025"),
                GearTexts.distance(480_000, metric),
                AppText.Plural("gear_total_activities", 12, persistentListOf(AppText.whole(12))),
            ),
            ledger.years[0].spoken,
        )
        assertEquals(
            listOf(
                LabelText.activityType(ActivityType("ride", "gravel")),
                LabelText.activityType(ActivityType("ride", "road")),
            ),
            ledger.sports.map { it.label },
        )
        assertEquals(GearTexts.distance(900_000, metric), ledger.sports[0].value)
    }

    @Test
    fun selectingAYearNamesItsShareOfTheHero() {
        val bike =
            page(
                GearType.BIKE,
                totals(activities = 3, distance = 3_200_000),
                byYear =
                    listOf(
                        GearYearTotals(2026, totals = totals(activities = 1, distance = 1_720_000)),
                        GearYearTotals(2025, totals = totals(activities = 2, distance = 1_480_000)),
                    ),
            )
        val ledger = GearLedger.of(bike, metric)

        assertEquals(
            AppText.named("gear_ledger_year_note", AppText.written("2025"), GearTexts.distance(1_480_000, metric), ledger.hero),
            ledger.yearNote(ledger.years[0]),
        )
        assertEquals(ledger.heroNote, ledger.yearNote(null), "nothing selected names the hero's own line")
        assertEquals(ledger.yearNote(ledger.years[1]), ledger.yearNoteAt(1))
        assertEquals(ledger.heroNote, ledger.yearNoteAt(-1))
    }

    @Test
    fun skisLeadWithVerticalThenDaysUsed() {
        val skis = page(GearType.SKI, totals(activities = 16, movingTime = 90_000, distance = 210_000, elevationLoss = 41_000, days = 14))
        val ledger = GearLedger.of(skis, metric)

        assertEquals(StatText.elevation(41_000.0, metric), ledger.hero)
        assertEquals(vertical, ledger.heroLabel)
        assertEquals(vertical, ledger.heroNote, "no starting usage: the label alone")
        assertEquals(listOf(days, activities, movingTime), labels(ledger.figures))
        assertEquals(AppText.whole(14), ledger.figures[0].value)
        assertEquals(listOf(distance), labels(ledger.table))
    }

    @Test
    fun aDiveSetLeadsWithDivesAndSkipsAZeroDistance() {
        val set = page(GearType.DIVE_GEAR, totals(activities = 12, movingTime = 36_000, days = 6, dives = 12, bottomTime = 34_000))
        val ledger = GearLedger.of(set, metric)

        assertEquals(AppText.whole(12), ledger.hero)
        assertEquals(dives, ledger.heroLabel)
        assertEquals(listOf(days, movingTime, bottomTime), labels(ledger.figures), "distance is zero, so bottom time takes its place")
        assertEquals(listOf(activities), labels(ledger.table))
    }

    @Test
    fun aHelmetLeadsWithTimeAndGivesDistancesPlaceToTheNext() {
        val helmet = page(GearType.HELMET, totals(activities = 20, movingTime = 72_000, elevationGain = 4_000, days = 18))
        val ledger = GearLedger.of(helmet, metric)

        assertEquals(GearTexts.hours(72_000), ledger.hero)
        assertEquals(movingTime, ledger.heroLabel)
        assertEquals(listOf(activities, days, elevationGain), labels(ledger.figures))
        assertTrue(ledger.table.isEmpty())
    }

    @Test
    fun aNewItemStillShowsItsThreeCoreFigures() {
        val ledger = GearLedger.of(page(GearType.BIKE, totals()), metric)

        assertEquals(listOf(activities, movingTime, days), labels(ledger.figures))
        assertTrue(ledger.table.isEmpty())
    }

    @Test
    fun oneYearAndOneSportShowNoBreakdowns() {
        val shoes =
            page(
                GearType.SHOES,
                totals(activities = 5, distance = 50_000),
                byYear = listOf(GearYearTotals(2026, totals = totals(activities = 5, distance = 50_000))),
                bySport = listOf(GearSportTotals("run", totals = totals(activities = 5, distance = 50_000))),
            )
        val ledger = GearLedger.of(shoes, metric)

        assertTrue(ledger.years.isEmpty())
        assertTrue(ledger.sports.isEmpty())
        assertFalse(ledger.showsYears)
        assertFalse(ledger.showsSports)
    }

    @Test
    fun sevenYearsFoldTheEarliestIntoEarlier() {
        val years = (2020..2026).map { GearYearTotals(it, totals = totals(activities = 1, distance = (it - 2019) * 100_000L)) }.reversed()
        val ledger = GearLedger.of(page(GearType.BIKE, totals(activities = 7, distance = 2_800_000), byYear = years), metric)

        assertEquals(GearLedger.MAX_YEARS, ledger.years.size)
        val earlier = ledger.years.first()
        assertTrue(earlier.earlier)
        assertEquals(AppText.named("gear_ledger_earlier"), earlier.label)
        assertEquals(GearTexts.distance(300_000, metric), earlier.value, "2020 and 2021 together")
        assertEquals(listOf(2022, 2023, 2024, 2025, 2026), ledger.years.drop(1).map { it.year })
        assertEquals(1f, ledger.years.last().fraction)
    }
}
