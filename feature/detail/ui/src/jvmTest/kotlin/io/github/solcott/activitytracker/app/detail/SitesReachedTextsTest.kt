package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatWhole
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** The activity page's Summits and passes card (sites/summits): its rows' texts, and the card on the page opening each site. */
@OptIn(ExperimentalTestApi::class)
class SitesReachedTextsTest {
    private val activity = ActivityDetailSamples.page.activity.copy(sitesReached = ActivityDetailSamples.summitsReached)

    @Test
    fun rowsKeepTheOrderReachedAndSayWhatEachIsAndHowFarIn() {
        val rows = SitesReachedTexts.rows(activity, UnitSystem.Metric)
        assertEquals(listOf("Gilbert Peak", "Anderson Pass", "Kings Peak"), rows.map { (it.name as AppText.Written).text })
        assertEquals(
            AppText.named("activity_site_reached_summit", AppText.count("duration_minutes", 57)),
            rows[0].line,
        )
        assertEquals(
            AppText.named("activity_site_reached_pass", AppText.named("unit_hours_minutes", AppText.written("1"), AppText.written("25"))),
            rows[1].line,
        )
        assertTrue(rows[1].pass)
        assertNull(rows[1].elevation, "a pass with no elevation known shows none")
        assertEquals(AppText.written(formatWhole(4098)), rows[0].elevation?.value)
    }

    @Test
    fun elevationFollowsTheAthletesUnits() {
        val feet = SitesReachedTexts.rows(activity, UnitSystem.Imperial).first().elevation
        assertEquals(AppText.written(formatWhole(13_445)), feet?.value)
        assertEquals(AppText.named("place_sign_elevation_ft"), feet?.unit)
    }

    @Test
    fun anActivityThatReachedNoneHasNoRows() {
        assertTrue(SitesReachedTexts.rows(activity.copy(sitesReached = null), UnitSystem.Metric).isEmpty())
    }

    @Test
    fun everyNameTheCardChoosesHasItsString() {
        val texts =
            UnitSystem.entries.flatMap { units ->
                SitesReachedTexts.rows(activity, units).flatMap { listOfNotNull(it.line, it.elevation?.value, it.elevation?.unit) }
            } + SitesReachedTexts.title
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    @Test
    fun theCardListsEachSiteAndARowOpensIt() = runComposeUiTest {
        val events = mutableListOf<ActivityDetailEvent>()
        val page = ActivityDetailSamples.page.copy(activity = activity, segments = persistentListOf(), eventSink = { events += it })
        setContent { AppPreview { SitesReachedCard(page) } }
        onNodeWithText("Summits and passes").assertExists()
        onNodeWithText("Pass · 1 h 25 min in").assertExists()
        onNodeWithText("Anderson Pass").performClick()
        assertEquals(listOf<ActivityDetailEvent>(ActivityDetailEvent.OpenSite(ActivityDetailSamples.summitsReached[1].site.uri)), events)
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Written,
            is AppText.Zone,
            is AppText.Time -> emptyList()
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
        }
}
