package io.github.solcott.activitytracker.app

import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.gear.GearListScreen
import io.github.solcott.activitytracker.app.moderation.ModerationScreen
import io.github.solcott.activitytracker.app.sensors.SensorsTexts
import io.github.solcott.activitytracker.app.settings.PrivacyZonesScreen
import io.github.solcott.activitytracker.app.settings.SegmentsAndGroupsScreen
import io.github.solcott.activitytracker.app.settings.SettingsEvent
import io.github.solcott.activitytracker.app.settings.SettingsIndex
import io.github.solcott.activitytracker.app.settings.SettingsPresenter
import io.github.solcott.activitytracker.app.settings.SettingsScreen
import io.github.solcott.activitytracker.app.settings.SettingsSources
import io.github.solcott.activitytracker.app.settings.SettingsState
import io.github.solcott.activitytracker.app.settings.SettingsTexts
import io.github.solcott.activitytracker.app.settings.TrainingZonesScreen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.moderation.ModerationRepository
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.PrivacyZone
import io.github.solcott.activitytracker.lexicon.app.PrivacyZonesRecord
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorKind
import io.github.solcott.activitytracker.sensors.PairedSensors
import io.github.solcott.activitytracker.sensors.SensorHub
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive

/** Settings' list (ui/settings-layout): units, the rows' summaries, opening pages and moderation. */
/** The repositories Settings' search reads through. */
internal fun SessionTestFixture.Repos.sources() =
    SettingsSources(units, defaults, privacy, segmentPrefs, leaderboardBrackets, groupPrefs, blueskySearch, organizations)

class SettingsPresenterTest {
    private val fixture = SessionTestFixture()

    private suspend fun SessionTestFixture.settings(
        navigator: FakeNavigator = FakeNavigator(SettingsScreen),
        moderation: ModerationRepository? = null,
        sensorHub: SensorHub = SettingsSensorHub(isSupported = false),
        pairedSensors: PairedSensors = SettingsPairedSensors(),
        block: suspend app.cash.turbine.ReceiveTurbine<SettingsState>.() -> Unit,
    ): SessionTestFixture.Repos {
        val repos = repos()
        val forModeration = moderation ?: moderation()
        presenterTestOf({
            SettingsPresenter(
                navigator,
                repos.clients,
                repos.sources(),
                forModeration,
                repos.profiles,
                repos.clubPrefs,
                repos.aiPreferences,
                sensorHub,
                pairedSensors,
            )
        }) {
            block()
        }
        return repos
    }

    @Test
    fun aPhoneListsItsPairedSensorsAndDesktopHasNoSensorsRow() = runTest {
        val strap = SensorDevice(SensorKind.HeartRate, "AA:BB", "Polar H10")
        fixture.settings(sensorHub = SettingsSensorHub(isSupported = true), pairedSensors = SettingsPairedSensors(listOf(strap))) {
            awaitUntil { it.sensors == SensorsTexts.summary(listOf(strap)) }
            cancelAndIgnoreRemainingEvents()
        }
        fixture.settings {
            assertNull(awaitItem().sensors, "no Sensors page on desktop or web")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun choosingUnitsSavesThemToTheProfile() = runTest {
        val repos = fixture.settings {
            val initial = awaitItem()
            assertEquals(UnitSystem.Metric, initial.units)
            assertNull(initial.error)

            initial.eventSink(SettingsEvent.UnitsChanged(UnitSystem.Imperial))
            val saved = awaitUntil { it.units == UnitSystem.Imperial && !it.saving }
            assertNull(saved.error)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync(), "the queued choice is sent")
        assertEquals("imperial", fixture.putRecords.single()["units"]?.jsonPrimitive?.content)
    }

    @Test
    fun aChoiceTheServerCantTakeYetStaysAndIsSentLater() = runTest {
        fixture.failWrites = true
        val repos = fixture.settings {
            awaitItem().eventSink(SettingsEvent.UnitsChanged(UnitSystem.Imperial))
            val saved = awaitUntil { it.units == UnitSystem.Imperial && !it.saving }
            assertNull(saved.error, "queued, so nothing failed")
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, repos.activities.sync(), "queued until the server takes it")
        fixture.failWrites = false
        assertEquals(0, repos.activities.sync())
        assertEquals("imperial", fixture.putRecords.single()["units"]?.jsonPrimitive?.content)
    }

    @Test
    fun theSignedOutSwitchIsOnUntilTurnedOffWhichQueuesOneProfileUpdate() = runTest {
        val repos = fixture.settings {
            val initial = awaitUntil { it.signedOutShown != null }
            assertEquals(true, initial.signedOutShown)
            assertNull(SettingsTexts.signedOutStatus(initial))
            initial.eventSink(SettingsEvent.SignedOutShownChanged(false))
            // A second flip while the first saves is dropped.
            initial.eventSink(SettingsEvent.SignedOutShownChanged(false))
            val saved = awaitUntil { it.signedOutShown == false && !it.savingSignedOut }
            assertNull(saved.error)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync(), "the queued change is sent")
        assertEquals(true, fixture.putRecords.single()["hideWhenSignedOut"]?.jsonPrimitive?.boolean)
    }

    @Test
    fun aHiddenAthleteSeesTheSwitchOffAndBlueskysLabelSaysSo() = runTest {
        fixture.profileRecord =
            """{"${'$'}type":"app.activitytracker.actor.profile","${'$'}type":"app.activitytracker.actor.profile","hideWhenSignedOut":true}"""
        fixture.signedOutLabel = true
        fixture.settings {
            val state = awaitUntil { it.signedOutShown != null && it.bskyHidesSignedOut }
            assertEquals(false, state.signedOutShown)
            assertEquals(AppText.named("settings_signed_out_bsky"), SettingsTexts.signedOutStatus(state))
            cancelAndIgnoreRemainingEvents()
        }
    }

    private val profileType = """"${'$'}type":"app.activitytracker.actor.profile""""

    private suspend fun mentionPolicyShown(): String? {
        var shown: String? = null
        fixture.settings {
            shown = awaitUntil { it.mentions != null }.mentions?.selected
            cancelAndIgnoreRemainingEvents()
        }
        return shown
    }

    @Test
    fun choosingWhoCanMentionYouSavesThatOneFieldOnce() = runTest {
        fixture.profileRecord = """{$profileType,"displayName":"Alice","kept":"as it was"}"""
        val repos = fixture.settings {
            val initial = awaitUntil { it.mentions != null }
            assertEquals(MentionPolicy.MUTUALS, initial.mentions?.selected)
            val choose = SettingsEvent.Choose(SettingsIndex.Keys.MENTIONS, MentionPolicy.FOLLOWERS)
            initial.eventSink(choose)
            initial.eventSink(choose)
            val saved = awaitUntil { it.mentions?.selected == MentionPolicy.FOLLOWERS && it.mentions?.enabled == true }
            assertEquals(SettingsTexts.mentionPolicy(MentionPolicy.FOLLOWERS), saved.mentions?.summary)
            assertNull(saved.error)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync(), "the queued change is sent")
        val record = fixture.putRecords.single()
        assertEquals(MentionPolicy.FOLLOWERS, record["mentionPolicy"]?.jsonPrimitive?.content)
        assertEquals("as it was", record["kept"]?.jsonPrimitive?.content)
        assertEquals("Alice", record["displayName"]?.jsonPrimitive?.content)
    }

    @Test
    fun choosingTheDefaultBackIsWritten() = runTest {
        fixture.profileRecord = """{$profileType,"mentionPolicy":"public"}"""
        val repos = fixture.settings {
            val initial = awaitUntil { it.mentions?.selected == MentionPolicy.PUBLIC }
            initial.eventSink(SettingsEvent.Choose(SettingsIndex.Keys.MENTIONS, MentionPolicy.MUTUALS))
            awaitUntil { it.mentions?.selected == MentionPolicy.MUTUALS }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, repos.activities.sync())
        assertEquals(MentionPolicy.MUTUALS, fixture.putRecords.single()["mentionPolicy"]?.jsonPrimitive?.content)
    }

    @Test
    fun anOrganizationStartsAtPublicAndAnUnknownChoiceReadsAsMutuals() = runTest {
        fixture.organizationRecord =
            """{"${'$'}type":"app.activitytracker.actor.organization","kind":"trailOrganization","createdAt":"2026-01-01T00:00:00Z"}"""
        assertEquals(MentionPolicy.PUBLIC, mentionPolicyShown())
        fixture.profileRecord = """{$profileType,"mentionPolicy":"friends"}"""
        assertEquals(MentionPolicy.MUTUALS, mentionPolicyShown())
    }

    @Test
    fun aProfileThatCantBeReadShowsNoMentionSetting() = runTest {
        fixture.profileRecord = "not a record"
        fixture.settings {
            val state = awaitUntil { it.defaultActivityVisibility != null || it.organization != null || it.privacyZoneCount != null }
            assertNull(state.mentions)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun backPops() = runTest {
        val navigator = FakeNavigator(SettingsScreen)
        fixture.settings(navigator) {
            awaitItem().eventSink(SettingsEvent.Back)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun backWithAPageOpenLeavesSettings() = runTest {
        // A wide window: Gear shows beside the list, which Settings was opened onto from the training zones.
        val navigator = FakeNavigator(TrainingZonesScreen, SettingsScreen, GearListScreen)
        fixture.settings(navigator) {
            awaitItem().eventSink(SettingsEvent.Back)
            assertEquals(listOf<Screen>(TrainingZonesScreen), navigator.peekBackStack())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun rowsSummarizeTheirPagesOnceRead() = runTest {
        fixture.activityDefaults = """{"visibility":"followers"}"""
        fixture.privacyZones =
            AtJson.encodeToString(
                PrivacyZonesRecord.serializer(),
                PrivacyZonesRecord(
                    revision = "3l2aaaaaaaa22",
                    zones =
                        listOf(
                            PrivacyZone(latitudeE7 = 400_150_000, longitudeE7 = -1_052_700_000, radiusMeters = 400),
                            PrivacyZone(latitudeE7 = 400_250_000, longitudeE7 = -1_052_800_000, radiusMeters = 400),
                        ),
                    hideEndsMeters = 200,
                ),
            )
        fixture.segmentPrefs =
            """{"${'$'}type":"app.activitytracker.actor.segmentPrefs","matching":true,"updatedAt":"2026-10-15T12:00:00Z"}"""
        fixture.settings {
            val first = awaitItem()
            assertNull(first.segmentMatching, "unread: no summary")
            val read = awaitUntil { it.defaultActivityVisibility != null && it.privacyZoneCount != null && it.segmentMatching != null }
            assertEquals(Visibility.FOLLOWERS, read.defaultActivityVisibility)
            assertEquals(2, read.privacyZoneCount)
            assertEquals(true, read.hidesRouteEnds)
            assertEquals(true, read.segmentMatching)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun rowsOpenTheirPages() = runTest {
        val navigator = FakeNavigator(SettingsScreen)
        fixture.settings(navigator) {
            val state = awaitItem()
            state.eventSink(SettingsEvent.Open(TrainingZonesScreen))
            assertEquals(TrainingZonesScreen, navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRowReplacesThePageSettingsHasOpen() = runTest {
        // A wide window: Privacy zones, and a page under it, show beside the list.
        val navigator = FakeNavigator(SettingsScreen, PrivacyZonesScreen, SegmentsAndGroupsScreen)
        fixture.settings(navigator) {
            awaitItem().eventSink(SettingsEvent.Open(GearListScreen))
            assertEquals(GearListScreen, navigator.awaitNextScreen())
            assertEquals(listOf(GearListScreen, SettingsScreen), navigator.peekBackStack())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun settingsOffersModerationOnlyToModerators() = runTest {
        val navigator = FakeNavigator(SettingsScreen, PrivacyZonesScreen)
        fixture.settings(navigator, moderationAs("moderator")) {
            val offered = awaitUntil { it.canModerate }
            offered.eventSink(SettingsEvent.OpenModeration)
            assertEquals(ModerationScreen, navigator.awaitNextScreen())
            assertEquals(listOf(ModerationScreen, SettingsScreen), navigator.peekBackStack(), "never stacked on a page")
            cancelAndIgnoreRemainingEvents()
        }
        val other = FakeNavigator(SettingsScreen)
        fixture.settings(other, moderationAs("triage")) {
            val state = awaitItem()
            state.eventSink(SettingsEvent.OpenModeration)
            assertEquals(false, state.canModerate)
            other.expectNoGoToEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A moderation repository whose AppView answers `getRole` with [role]. */
    private suspend fun moderationAs(role: String): ModerationRepository {
        val http =
            HttpClient(
                MockEngine { request ->
                    val json = headersOf("Content-Type", "application/json")
                    when (request.url.encodedPath) {
                        "/xrpc/com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                        "/xrpc/${Nsid.MODERATION_GET_ROLE}" -> respond("""{"role":"$role"}""", headers = json)
                        else -> respond("", HttpStatusCode.NotFound)
                    }
                },
            ) {
                expectSuccess = false
            }
        return ModerationRepository(signedInTestSession(http, labelerDid = Did("did:plc:labeler")).clients)
    }

    @Test
    fun theAccountRowShowsTheHandleAndWhetherToSignInAgain() = runTest {
        fixture.settings {
            val current = awaitItem()
            assertEquals("alice.test", current.handle)
            assertEquals(false, current.needsSignIn)
            cancelAndIgnoreRemainingEvents()
        }
        fixture.scope = "atproto transition:generic"
        fixture.settings {
            assertEquals(true, awaitItem().needsSignIn)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theBlueskySearchSwitchFollowsThisDevicesChoiceAndChangesItAtOnce() = runTest {
        val repos = fixture.settings {
            val initial = awaitUntil { it.blueskySearch != null }
            assertEquals(false, initial.blueskySearch)
            initial.eventSink(SettingsEvent.BlueskySearchChanged(true))
            awaitUntil { it.blueskySearch == true }
            initial.eventSink(SettingsEvent.BlueskySearchChanged(false))
            awaitUntil { it.blueskySearch == false }
            initial.eventSink(SettingsEvent.BlueskySearchChanged(true))
            awaitUntil { it.blueskySearch == true }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(true, repos.blueskySearch.isEnabled(), "nothing to save: the device's choice is already changed")
    }

    /** ui/content-loading: the two choices kept in the profile say when they can't be read, and Retry shows them. */
    @Test
    fun unreadableProfileChoicesSayWhyAndRetryShowsThem() = runTest {
        fixture.offline = true
        fixture.settings {
            val failed = awaitUntil { it.readError != null }
            assertEquals(UiError.Kind.LoadSettings, failed.readError?.kind)
            assertNull(failed.signedOutShown)
            assertNull(failed.mentions)
            fixture.offline = false
            failed.eventSink(SettingsEvent.Retry)
            awaitUntil { it.signedOutShown != null && it.mentions != null && it.readError == null }
            cancelAndIgnoreRemainingEvents()
        }
    }
}
