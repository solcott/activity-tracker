package io.github.solcott.activitytracker.app.divesite

import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.segment.CreatePlaceTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the dive site form's strips and publish bar say (dive-sites/site-creation, dev/shared-display-text). */
class CreateDiveSiteTextsTest {
    private val loaded = CreateDiveSiteSamples.all.getValue(SampleKind.LOADED)
    private val unnamed = CreateDiveSiteSamples.all.getValue(SampleKind.INVALID)

    @Test
    fun aNamedSiteIsReadyToPublish() {
        assertEquals(AppText.named("create_dive_site_bar_line"), CreateDiveSiteTexts.barLine(loaded))
        assertTrue(loaded.canPublish)
        assertEquals(AppText.written("Ras Mohammed"), CreatePlaceTexts.nameSummary(loaded.name.text.toString()))
        assertEquals(StatText.elevation(100.0, UnitSystem.Metric), CreateDiveSiteTexts.radiusValue(loaded.radius, UnitSystem.Metric))
    }

    @Test
    fun anUnnamedSiteSaysToNameIt() {
        assertEquals(AppText.named("create_dive_site_bar_unnamed"), CreateDiveSiteTexts.barLine(unnamed))
        assertFalse(unnamed.canPublish)
        assertEquals(CreatePlaceTexts.unnamed, CreatePlaceTexts.nameSummary("  "))
    }

    @Test
    fun theAllowanceUsedSaysSoOnTheBar() {
        assertEquals(AppText.named("create_place_bar_limit"), CreateDiveSiteTexts.barLine(loaded.copy(limitReached = true)))
    }

    @Test
    fun radiusIsOpenAtFirstAndPublishSaysWhenItRuns() {
        assertTrue(CreateDiveSiteState().isOpen(CreateDiveSiteStrip.Radius))
        assertEquals(AppText.named("action_publishing"), CreatePlaceTexts.publish(publishing = true))
        assertEquals(AppText.named("segment_create_publish"), CreatePlaceTexts.publish(publishing = false))
    }
}
