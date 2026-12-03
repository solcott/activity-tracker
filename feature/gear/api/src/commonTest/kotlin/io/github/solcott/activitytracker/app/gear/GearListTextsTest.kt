package io.github.solcott.activitytracker.app.gear

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.GearMainTotal
import io.github.solcott.activitytracker.lexicon.app.GearTotals
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** What the gear list says and when it shows its collections, which both UIs ask (ui/settings-layout, "The Gear list is native on iOS"). */
class GearListTextsTest {
    private val bike = GearRow("3kgear1", "Gravel bike", GearType.BIKE, null, Visibility.PUBLIC, null)
    private val totals = GearTotals(activities = 1, movingTime = 0, distance = 3_200_000, elevationGain = 0, elevationLoss = 0, days = 1)

    private fun joined(a: AppText, b: AppText) = AppText.named("gear_total_joined", a, b)

    @Test
    fun theDetailIsTheKindOrTypeAndWhoMaySeeIt() {
        assertEquals(
            joined(GearTexts.type(GearType.BIKE), LabelText.visibility(Visibility.PUBLIC)),
            GearListTexts.detail(bike, showRetired = false),
        )
        assertEquals(
            joined(GearTexts.kind(GearType.BIKE, "gravel"), LabelText.visibility(Visibility.SELF)),
            GearListTexts.detail(bike.copy(kind = "gravel", visibility = Visibility.SELF), showRetired = false),
        )
    }

    @Test
    fun aSectionIsHeadedByItsTypeOrRetired() {
        assertEquals(GearTexts.type(GearType.BIKE), GearListTexts.section(GearType.BIKE))
        assertEquals(AppText.named("gear_retired"), GearListTexts.section(null))
    }

    @Test
    fun retiredShowsOnlyWhereAsked() {
        val retired = bike.copy(retired = true)
        val detail = joined(GearTexts.type(GearType.BIKE), LabelText.visibility(Visibility.PUBLIC))
        assertEquals(detail, GearListTexts.detail(retired, showRetired = false))
        assertEquals(joined(detail, AppText.named("gear_retired")), GearListTexts.detail(retired, showRetired = true))
        assertEquals(detail, GearListTexts.detail(bike, showRetired = true))
    }

    @Test
    fun theTotalWaitsForTheTotals() {
        assertNull(GearListTexts.total(bike, UnitSystem.Metric))
        assertEquals(
            GearTexts.mainTotal(bike.mainTotal, totals, UnitSystem.Imperial),
            GearListTexts.total(bike.copy(totals = totals), UnitSystem.Imperial),
        )
    }

    @Test
    fun aCollectionCountsItsItems() =
        assertEquals(
            AppText.Plural("gear_collection_count", 4, persistentListOf(AppText.written("4"))),
            GearListTexts.collectionCount(GearCollectionRow("c", "Race kit", 4)),
        )

    @Test
    fun collectionsShowOnceThereIsGearAndExplainThemselvesUntilOneExists() {
        val empty = GearLists()
        assertFalse(empty.showsCollections)
        assertFalse(empty.explainsCollections)
        val gear = GearLists(active = persistentListOf(GearGroup(GearType.BIKE, persistentListOf(bike))))
        assertTrue(gear.showsCollections)
        assertTrue(gear.explainsCollections)
        val collected = gear.copy(collections = persistentListOf(GearCollectionRow("c", "Race kit", 1)))
        assertTrue(collected.showsCollections)
        assertFalse(collected.explainsCollections)
    }

    @Test
    fun theTotalSplitsIntoValueOverUnit() {
        assertNull(GearListTexts.totalParts(bike, UnitSystem.Metric))
        assertEquals(
            GearTotalParts(AppText.whole(3_200), AppText.named("unit_symbol_km")),
            GearListTexts.totalParts(bike.copy(totals = totals), UnitSystem.Metric),
        )
        assertEquals(
            GearTotalParts(AppText.whole(1_988), AppText.named("unit_symbol_mi")),
            GearListTexts.totalParts(bike.copy(totals = totals), UnitSystem.Imperial),
        )
        val snow = totals.copy(days = 14, elevationLoss = 41_000)
        assertEquals(
            GearTotalParts(AppText.whole(41_000), AppText.named("unit_symbol_m")),
            GearListTexts.totalParts(GearMainTotal.DAYS_AND_VERTICAL, snow, UnitSystem.Metric),
            "vertical, as the gear page leads with",
        )
        assertEquals(
            GearTotalParts(AppText.whole(12), AppText.Plural("gear_unit_dives", 12, persistentListOf())),
            GearListTexts.totalParts(GearMainTotal.DIVES, totals.copy(dives = 12), UnitSystem.Metric),
        )
        assertEquals(
            GearTotalParts(AppText.whole(120), AppText.named("gear_unit_hours")),
            GearListTexts.totalParts(GearMainTotal.TIME, totals.copy(movingTime = 432_000), UnitSystem.Metric),
        )
    }

    @Test
    fun theRetiredStripNamesTheRetiredItems() {
        assertNull(GearListTexts.retiredSummary(emptyList()))
        assertEquals(
            AppText.joined(listOf(AppText.written("Old road bike"), AppText.written("Race flats"))),
            GearListTexts.retiredSummary(listOf(bike.copy(name = "Old road bike"), bike.copy(name = "Race flats"))),
        )
        assertNull(GearListTexts.ignoredCount(0))
        assertEquals(AppText.whole(2), GearListTexts.ignoredCount(2))
    }
}
