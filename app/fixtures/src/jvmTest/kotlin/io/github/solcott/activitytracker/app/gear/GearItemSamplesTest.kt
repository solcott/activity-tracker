package io.github.solcott.activitytracker.app.gear

import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/** What the gear item page's samples decide, which its previews and snapshots on both platforms rely on (gear/gear-usage). */
class GearItemSamplesTest {
    private val samples = GearSamples.all + GearSamples.variants

    @Test
    fun onlyTheOwnersPagesManageComponents() {
        for ((kind, state) in samples) {
            val owner = state.page?.isOwner == true
            assertEquals(owner, state.showsEdit, kind)
            assertEquals(owner, state.managesComponents, kind)
        }
        assertFalse(GearSamples.componentsFollower.managesComponents)
        assertTrue(GearSamples.componentsFollower.showsComponents)
    }

    @Test
    fun onlyTheFailedMountShowsByComponents() {
        for ((kind, state) in samples) assertEquals(kind == "mountFailed", state.componentsError != null, kind)
        assertNull(GearSamples.mountFailed.activitiesError)
        assertFalse(GearSamples.mountSaving.mountEnabled)
    }

    @Test
    fun theUnmountStartsTheDayAfterChainFourWentOn() {
        assertEquals(LocalDate(2026, 7, 2), GearSamples.unmounting.unmountFirstDay(TimeZone.UTC))
        assertNotNull(GearSamples.replacing.picker?.replacing)
        assertTrue(GearSamples.mountingNone.picker?.candidates?.isEmpty() == true)
    }

    @Test
    fun theLedgerSamplesShowWhatTheirPagesNeed() {
        val bike = GearLedger.of(GearSamples.pageWithParts, UnitSystem.Metric)
        assertEquals(GearTexts.distance(3_200_000, UnitSystem.Metric), bike.hero)
        assertEquals(3, bike.years.size)
        assertEquals(2, bike.sports.size)
        assertEquals(1, GearSamples.pageWithParts.components.size)
        assertEquals(1, GearSamples.pageWithParts.previous.size)
        assertEquals(AppText.named("gear_page_elevation_loss"), GearLedger.of(GearSamples.skisPage, UnitSystem.Metric).heroLabel)
        val shoes = GearLedger.of(GearSamples.shoesPage, UnitSystem.Metric)
        assertFalse(shoes.showsYears)
        assertFalse(shoes.showsSports)
        assertNull(GearSamples.mountedChainPage.mounts.single().to, "mounted now")
    }

    @Test
    fun theEditSamplesShowTheSaveBarsStates() {
        val edit = EditGearSamples.all + EditGearSamples.variants
        assertFalse(edit.getValue(SampleKind.LOADED).canSave)
        assertTrue(edit.getValue("oneChange").canSave)
        assertFalse(edit.getValue("retireWaits").canRetire)
        assertFalse(edit.getValue("new").named)
        assertTrue(edit.getValue("confirmDiscard").confirmDiscard)
        val collection = EditGearCollectionSamples.all.getValue("reordered")
        assertTrue(collection.canSave)
        assertTrue(EditGearCollectionSamples.variants.getValue("full").full)
        assertEquals(2, GearListSamples.all.getValue(SampleKind.LOADED).content.data.retired.size)
        assertEquals(2, GearListSamples.all.getValue(SampleKind.LOADED).content.data.ignoredSensors)
        assertTrue(GearListSamples.variants.getValue("noCollections").content.data.collections.isEmpty())
        assertTrue(IgnoredSensorsSamples.all.getValue(SampleKind.LOADED).sensors.any { it.weak })
    }
}
