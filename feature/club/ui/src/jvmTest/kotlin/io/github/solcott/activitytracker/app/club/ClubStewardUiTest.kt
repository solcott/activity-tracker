package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Looking after trails (clubs/trail-stewards): Our trails, the status sheet, Manage club's Stewardship and the application. */
@OptIn(ExperimentalTestApi::class)
class ClubStewardUiTest {
    private fun show(content: @Composable () -> Unit, checks: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { AppPreview { content() } }
        checks()
    }

    @Test
    fun ourTrailsRowIsOneStopOpeningTheTrailWithChangeStatusForAPoster() {
        val events = mutableListOf<ClubEvent>()
        val state = ClubTrailsSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })
        show({ ClubUi(state) }) {
            val row = hasContentDescription("Clark's Trail", substring = true)
            onNode(hasScrollToIndexAction()).performScrollToNode(row)
            onNode(row).assert(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
            // The row's own click, as a screen reader sends it: a tap at its centre can land on a wide pill.
            onNode(row).performSemanticsAction(SemanticsActions.OnClick)
            val change = onNode(row).fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == "Change status" }
            assertTrue(change.action())
            onNodeWithText("Post to several").performClick()
        }
        assertTrue(events.any { it is ClubEvent.OpenTrail && it.row.name == "Clark's Trail" })
        assertTrue(events.any { it is ClubEvent.ChangeTrailStatus })
        assertEquals(ClubEvent.PostToSeveral, events.last())
    }

    @Test
    fun aRacesCourseIsListedUnderItsNameAndPostsForTheCourse() {
        val events = mutableListOf<ClubEvent>()
        val state = ClubTrailsSamples.variants.getValue("races").copy(eventSink = { events += it })
        show({ ClubUi(state) }) {
            onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Corner Canyon Classic"))
            onNodeWithText("Corner Canyon Classic").assertExists()
            onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Post for the course"))
            onNodeWithText("Post for the course").performClick()
        }
        assertEquals(ClubEvent.PostForRace(state.trailGroups.races.single().event), events.last())
    }

    @Test
    fun theStatusSheetOffersScheduleWithStartsAndEnds() {
        show({ ClubUi(ClubTrailsSamples.variants.getValue("sheetRace")) }) {
            onNodeWithText("Schedule").assertExists()
            onAllNodesWithText("Starts").onFirst().assertExists()
            onAllNodesWithText("Ends").onFirst().assertExists()
            onNodeWithText("Kept within the race window and 6 hours after it").assertExists()
        }
    }

    @Test
    fun anApprovedStewardsHeaderSaysHowManyTrailsAndItsDomain() {
        show({ ClubUi(ClubTrailsSamples.variants.getValue("stewardAbout")) }) {
            onNodeWithText("Steward of 4 trails").assertExists()
            onNodeWithContentDescription("drapertrails.org", substring = true).assertExists()
        }
    }

    @Test
    fun aRiderReadsOurTrailsWithNoWayToPost() {
        show({ ClubUi(ClubTrailsSamples.variants.getValue("rider")) }) {
            val row = hasContentDescription("Clark's Trail", substring = true)
            onNode(hasScrollToIndexAction()).performScrollToNode(row)
            onNode(row).assert(SemanticsMatcher.keyNotDefined(SemanticsActions.CustomActions))
            onNodeWithText("Post to several").assertDoesNotExist()
        }
    }

    @Test
    fun theStatusSheetPostsAndPicksTrailsFirstForSeveral() {
        val events = mutableListOf<TrailStatusEvent>()
        val closing = ClubTrailsSamples.variants.getValue("sheetClosed")
        show({ ClubUi(closing.copy(statusSheet = closing.statusSheet!!.copy(eventSink = { events += it }))) }) {
            onNodeWithText("Reopens").assertExists()
            onNodeWithText("Open").performClick()
            onNodeWithText("Post").performClick()
        }
        assertEquals(listOf(TrailStatusEvent.SetClosed(false), TrailStatusEvent.Post), events)

        show({ ClubUi(ClubTrailsSamples.variants.getValue("sheetPicking")) }) {
            onNodeWithText("Ghost Falls").assertExists()
            onNodeWithText("Done").assertIsEnabled()
        }
    }

    @Test
    fun stewardshipOffersTheDomainSetupThenApply() {
        val events = mutableListOf<ClubSettingsEvent>()
        val noDomain = ClubSettingsSamples.variants.getValue("stewardship-noDomain").copy(eventSink = { events += it })
        show({ ClubSettingsUi(noDomain) }) {
            onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Use your own domain"))
            onNodeWithText("Use your own domain").performClick()
            onNodeWithText("Apply").assertDoesNotExist()
        }
        assertEquals(ClubSettingsEvent.OpenDomainSetup, events.last())

        val verified = ClubSettingsSamples.variants.getValue("stewardship-verified").copy(eventSink = { events += it })
        show({ ClubSettingsUi(verified) }) {
            onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Apply"))
            onNodeWithText("None yet").assertExists()
            onNodeWithText("Apply").performClick()
            onNodeWithContentDescription("drapertrails.org", substring = true).assertExists()
        }
        assertEquals(ClubSettingsEvent.ApplyToSteward, events.last())

        show({ ClubSettingsUi(ClubSettingsSamples.variants.getValue("stewardship-waiting")) }) {
            onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Who can post updates"))
            onNodeWithText("Apply").assertDoesNotExist()
        }
    }

    /** Each rule's ⋯ menu says whose it is, so a screen reader tells one from the next. */
    @Test
    fun aRulesMenuIsNamedByItsRule() {
        val state = ClubSettingsSamples.all.getValue(SampleKind.LOADED).copy(part = ClubSettingsPart.Club)
        val rule = state.rules.first()
        show({ ClubSettingsUi(state) }) {
            onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Shown when someone joins", substring = true))
            onNodeWithText("Shown when someone joins", substring = true).performClick()
            onNode(hasContentDescription("Actions for 1. ${rule.title}")).assertExists()
        }
    }

    /** A club linked to an organization opens it from Manage club's Organization row (clubs/organization-accounts). */
    @Test
    fun theOrganizationRowOpensTheOrganization() {
        val events = mutableListOf<ClubSettingsEvent>()
        val approved = ClubSettingsSamples.variants.getValue("stewardship-approved").copy(eventSink = { events += it })
        show({ ClubSettingsUi(approved) }) {
            val row = hasText("Staff of Salt Lake County Parks")
            onNode(hasScrollToIndexAction()).performScrollToNode(row)
            onNode(row).performClick()
        }
        assertEquals(ClubSettingsEvent.OpenOrganization, events.last())
    }

    @Test
    fun theDomainSheetChecksThenUsesTheDomain() {
        val events = mutableListOf<ClubSettingsEvent>()
        show({ ClubSettingsUi(ClubSettingsSamples.variants.getValue("domainNotReady").copy(eventSink = { events += it })) }) {
            onNodeWithText("_atproto.drapertrails.org").assertExists()
            onNodeWithText("did=${ClubStewardSamples.CLUB}").assertExists()
            onNodeWithText("Use this domain").assertIsNotEnabled()
            onNodeWithText("Check").performClick()
        }
        assertEquals(ClubSettingsEvent.CheckDomain, events.last())

        show({ ClubSettingsUi(ClubSettingsSamples.variants.getValue("domainReady").copy(eventSink = { events += it })) }) {
            onNodeWithText("It points at the club.").assertExists()
            onNodeWithText("Use this domain").performClick()
        }
        assertEquals(ClubSettingsEvent.UseDomain, events.last())
    }

    @Test
    fun theApplicationSubmitsOnlyOnceFilledIn() {
        show({ StewardshipApplicationUi(StewardshipApplicationSamples.all.getValue("blank")) }) {
            // The publish bar says what it sends, or why it can't yet (adopt-save-bar).
            onNodeWithText("Sends your application").assertExists()
            onNodeWithText("Add a trail or an area to submit").assertExists()
            onNodeWithText("Submit").assertIsNotEnabled()
        }
        val events = mutableListOf<StewardshipApplicationEvent>()
        val filled = StewardshipApplicationSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })
        show({ StewardshipApplicationUi(filled) }) {
            onNodeWithText("1 trail · Area").assertExists()
            onNodeWithText("Ghost Falls").performSemanticsAction(SemanticsActions.OnClick)
            onNodeWithText("Clear area").performSemanticsAction(SemanticsActions.OnClick)
            onNodeWithText("Submit").performClick()
        }
        assertEquals(
            listOf(
                StewardshipApplicationEvent.TogglePick(filled.results[1]),
                StewardshipApplicationEvent.ClearArea,
                StewardshipApplicationEvent.Submit,
            ),
            events,
        )
    }
}
