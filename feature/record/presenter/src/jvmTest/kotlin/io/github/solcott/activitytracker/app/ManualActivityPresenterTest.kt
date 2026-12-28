package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.record.ActivityTypeEvent
import io.github.solcott.activitytracker.app.record.ManualActivityEvent
import io.github.solcott.activitytracker.app.record.ManualActivityPresenter
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.record.ManualActivityState
import io.github.solcott.activitytracker.app.record.SetsEvent
import io.github.solcott.activitytracker.app.record.recentExercises
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.sport.SportCatalog
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.GearAutoAssignRecord
import io.github.solcott.activitytracker.lexicon.app.GearItemRecord
import io.github.solcott.activitytracker.lexicon.app.GearSportDefault
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.offsetAt
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

@Suppress("LargeClass") // One test per part of Add activity, each composing the presenter over the same fake PDS and AppView.
class ManualActivityPresenterTest {
    private val fixture = SessionTestFixture()

    @Test
    fun imperialEntryIsStoredInSiUnits() = runTest {
        val repos = fixture.repos(defaultUnits = UnitSystem.Imperial)
        val navigator = FakeNavigator(ManualActivityScreen)
        presenterTestOf({
            ManualActivityPresenter(
                navigator,
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            val initial = awaitItem()
            assertEquals(UnitSystem.Imperial, initial.units)

            initial.distance.setTextAndPlaceCursorAtEnd("3.1")
            initial.durationMinutes.setTextAndPlaceCursorAtEnd("30")
            initial.temperature.setTextAndPlaceCursorAtEnd("50")
            initial.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
            val opened = navigator.awaitNextScreen() as ActivityDetailScreen
            assertEquals(fixture.putRkeys.single(), opened.uri.substringAfterLast('/'), "the saved activity opens")
            assertEquals(true, opened.suggestOnOpen, "asking whether to combine it")
            cancelAndIgnoreRemainingEvents()
        }

        val record = fixture.putRecords.single()
        assertEquals(4989L, record.getValue("distance").jsonPrimitive.long) // 3.1 mi
        assertEquals(100L, record.getValue("avgTemperature").jsonPrimitive.long) // 50 °F = 10.0 °C
    }

    @Test
    fun descriptionIsSavedTrimmed() = runTest {
        val record = saveWithDescription("  Easy spin along the river.\n")
        assertEquals("Easy spin along the river.", record.getValue("description").jsonPrimitive.content)
    }

    @Test
    fun anEntryCarriesTheDevicesUtcOffsetAtItsStart() = runTest {
        val record = saveWithDescription("")
        val startedAt = Instant.parse(record.getValue("startedAt").jsonPrimitive.content)
        // So the AppView dates an evening entry by the athlete's day, not UTC's.
        assertEquals(
            TimeZones.device().offsetAt(startedAt).totalSeconds / 60L,
            record.getValue("utcOffset").jsonPrimitive.long,
        )
    }

    @Test
    fun titleIsSaved() = runTest {
        val record = saveWithDescription("", title = "Goal walk run")
        assertEquals("Goal walk run", record.getValue("title").jsonPrimitive.content)
    }

    @Test
    fun blankDescriptionSavesNone() = runTest {
        val record = saveWithDescription("  \n ")
        assertFalse("description" in record, "a blank description leaves the field out")
    }

    @Test
    fun aDescriptionPastItsLimitHoldsSaveBackUntilShortened() = runTest {
        val repos = fixture.repos(defaultUnits = UnitSystem.Metric)
        val navigator = FakeNavigator(ManualActivityScreen)
        presenterTestOf({
            ManualActivityPresenter(
                navigator,
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            val initial = awaitItem()
            initial.durationMinutes.setTextAndPlaceCursorAtEnd("30")
            initial.details.description.setTextAndPlaceCursorAtEnd("x".repeat(1_001))
            val tooLong = awaitUntil { it.durationEntered && !it.textsFit }
            assertFalse(tooLong.valid, "a new state follows typing past the limit, for a native Save")
            tooLong.eventSink(ManualActivityEvent.Save)

            initial.details.description.setTextAndPlaceCursorAtEnd("x".repeat(1_000))
            assertTrue(awaitUntil { it.textsFit }.valid, "and another once it's back under")
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(fixture.putRecords.isEmpty(), "Save while too long saved nothing")
    }

    /** ui/card-pages, One activity form: a photo added to an activity entered by hand is saved with it. */
    @Test
    fun photosAddedAreSavedWithTheActivity() = runTest {
        val repos = fixture.repos(defaultUnits = UnitSystem.Metric)
        val navigator = FakeNavigator(ManualActivityScreen)
        presenterTestOf({
            ManualActivityPresenter(
                navigator,
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            val initial = awaitItem()
            val photo =
                io.github.solcott.activitytracker.app.edit.PickedPhoto(
                    kotlinx.io.bytestring.ByteString(byteArrayOf(1, 2, 3)),
                    "image/webp",
                    4,
                    3,
                )
            initial.details.eventSink(
                io.github.solcott.activitytracker.app.edit.DetailsEvent.PhotosPicked(kotlinx.collections.immutable.persistentListOf(photo)),
            )
            initial.durationMinutes.setTextAndPlaceCursorAtEnd("30")
            // feed/photo-descriptions: the reminder points the photo out until it's described, and the description is saved with it.
            val picked = awaitUntil { it.details.media.size == 1 && it.canSave && it.details.descriptions.remind }
            picked.details.descriptions.eventSink(io.github.solcott.activitytracker.app.edit.PhotoDescriptionsEvent.Open(0))
            awaitUntil { it.details.descriptions.editing == 0 }.details.descriptions.field.setTextAndPlaceCursorAtEnd(" Summit cairn ")
            awaitUntil { it.details.descriptions.count == "Summit cairn".length }
                .details
                .descriptions
                .eventSink(io.github.solcott.activitytracker.app.edit.PhotoDescriptionsEvent.Done)
            val described = awaitUntil { it.details.descriptions.editing == null && it.details.descriptions.isDescribed(0) }
            assertFalse(described.details.descriptions.remind)
            described.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        val record = fixture.putRecords.single()
        val media = record.getValue("media").jsonArray
        assertEquals(1, media.size)
        assertEquals("Summit cairn", media.single().jsonObject["alt"]?.jsonPrimitive?.content)
    }

    /** feed/photo-descriptions: Don't remind me in one form turns the reminder off in every form on this device. */
    @Test
    fun dontRemindMeHidesTheReminderInTheNextForm() = runTest {
        val repos = fixture.repos(defaultUnits = UnitSystem.Metric)
        val photo =
            io.github.solcott.activitytracker.app.edit.PickedPhoto(kotlinx.io.bytestring.ByteString(byteArrayOf(1)), "image/webp", 4, 3)
        val picked =
            io.github.solcott.activitytracker.app.edit.DetailsEvent.PhotosPicked(kotlinx.collections.immutable.persistentListOf(photo))
        val form =
            @androidx.compose.runtime.Composable {
                ManualActivityPresenter(
                    FakeNavigator(ManualActivityScreen),
                    repos.activities,
                    repos.units,
                    repos.typeChoices,
                    repos.gearChoices,
                    repos.defaults,
                    Clock.System,
                    repos.auth,
                    repos.photoReminder,
                    repos.mentions,
                    repos.feed,
                )
            }
        presenterTestOf(form) {
            awaitItem().details.eventSink(picked)
            awaitUntil { it.details.descriptions.remind }
                .details
                .descriptions
                .eventSink(io.github.solcott.activitytracker.app.edit.PhotoDescriptionsEvent.DismissReminder)
            awaitUntil { !it.details.descriptions.remind }
            cancelAndIgnoreRemainingEvents()
        }
        presenterTestOf(form) {
            awaitItem().details.eventSink(picked)
            // The setting reads off before the photo arrives, so the reminder never shows.
            val shown = awaitUntil { it.details.media.size == 1 }
            assertFalse(shown.details.descriptions.remind)
            assertEquals(1, shown.details.descriptions.undescribed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Saves a 30-minute entry with [description] (and [title]) and returns the record put. */
    private suspend fun saveWithDescription(description: String, title: String = ""): JsonObject {
        val repos = fixture.repos(defaultUnits = UnitSystem.Metric)
        val navigator = FakeNavigator(ManualActivityScreen)
        presenterTestOf({
            ManualActivityPresenter(
                navigator,
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            val initial = awaitItem()
            initial.title.setTextAndPlaceCursorAtEnd(title)
            initial.details.description.setTextAndPlaceCursorAtEnd(description)
            initial.durationMinutes.setTextAndPlaceCursorAtEnd("30")
            initial.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        return fixture.putRecords.single()
    }

    @Test
    fun typingADurationPublishesAStateThatCanSave() = runTest {
        val repos = fixture.repos(defaultUnits = UnitSystem.Metric)
        val navigator = FakeNavigator(ManualActivityScreen)
        presenterTestOf({
            ManualActivityPresenter(
                navigator,
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            val initial = awaitItem()
            assertFalse(initial.durationEntered)
            initial.durationMinutes.setTextAndPlaceCursorAtEnd("45")
            assertTrue(awaitUntil { it.durationEntered }.canSave, "a new state follows typing, for a native Save")
            initial.durationMinutes.setTextAndPlaceCursorAtEnd("0")
            assertFalse(awaitUntil { !it.durationEntered }.canSave)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun switchingUnitsChangesHowEntriesAreRead() = runTest {
        val repos = fixture.repos(defaultUnits = UnitSystem.Imperial)
        val navigator = FakeNavigator(ManualActivityScreen)
        presenterTestOf({
            ManualActivityPresenter(
                navigator,
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            awaitItem().eventSink(ManualActivityEvent.UnitsChanged(UnitSystem.Metric))
            val metric = awaitItem()
            assertEquals(UnitSystem.Metric, metric.units)
            metric.distance.setTextAndPlaceCursorAtEnd("5")
            metric.durationMinutes.setTextAndPlaceCursorAtEnd("25")
            metric.temperature.setTextAndPlaceCursorAtEnd("-5.5")
            metric.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }

        val record = fixture.putRecords.single()
        assertEquals(5000L, record.getValue("distance").jsonPrimitive.long)
        assertEquals(-55L, record.getValue("avgTemperature").jsonPrimitive.long)
    }

    @Test
    fun acceptsACommaAsTheDecimalSeparator() = runTest {
        val repos = fixture.repos(defaultUnits = UnitSystem.Metric)
        val navigator = FakeNavigator(ManualActivityScreen)
        presenterTestOf({
            ManualActivityPresenter(
                navigator,
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            val form = awaitItem()
            form.distance.setTextAndPlaceCursorAtEnd("5,2")
            form.durationMinutes.setTextAndPlaceCursorAtEnd("30,5")
            assertTrue(awaitUntil { it.valid }.valid)
            form.temperature.setTextAndPlaceCursorAtEnd("-2,5")
            form.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }

        val record = fixture.putRecords.single()
        assertEquals(5200L, record.getValue("distance").jsonPrimitive.long)
        assertEquals(1830L, record.getValue("movingTime").jsonPrimitive.long) // 30.5 min
        assertEquals(-25L, record.getValue("avgTemperature").jsonPrimitive.long)
    }

    @Test
    fun savesTheChosenTypeAndOffersItFirstNextTime() = runTest {
        val repos = fixture.repos(defaultUnits = UnitSystem.Metric)
        val navigator = FakeNavigator(ManualActivityScreen)
        val gravel = ActivityType(Sport.RIDE, SubSport.GRAVEL)
        presenterTestOf({
            ManualActivityPresenter(
                navigator,
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            val initial = awaitUntil { it.type.quickTypes.isNotEmpty() }
            assertEquals(SportCatalog.common, initial.type.quickTypes, "nothing tracked yet")
            assertEquals(ActivityType(Sport.RUN), initial.type.selected)

            initial.type.eventSink(ActivityTypeEvent.Select(gravel))
            val chosen = awaitUntil { it.type.selected == gravel }
            chosen.durationMinutes.setTextAndPlaceCursorAtEnd("90")
            chosen.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }

        val record = fixture.putRecords.single()
        assertEquals(Sport.RIDE, record.getValue("sport").jsonPrimitive.content)
        assertEquals(SubSport.GRAVEL, record.getValue("subSport").jsonPrimitive.content)

        presenterTestOf({
            ManualActivityPresenter(
                FakeNavigator(ManualActivityScreen),
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            val next = awaitUntil { it.type.quickTypes.firstOrNull() == gravel }
            assertEquals(listOf(gravel) + SportCatalog.common, next.type.quickTypes)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theDefaultVisibilityCanBeOverriddenForOneActivity() = runTest {
        fixture.activityDefaults = """{"visibility":"followers","chartsVisibility":"followers"}"""
        val repos = fixture.repos()
        val navigator = FakeNavigator(ManualActivityScreen)
        presenterTestOf({
            ManualActivityPresenter(
                navigator,
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            val defaulted = awaitUntil { it.visibility.activity == Visibility.FOLLOWERS }
            defaulted.visibility.eventSink(VisibilityEvent.ActivityChanged(Visibility.PUBLIC))
            val public = awaitUntil { it.visibility.activity == Visibility.PUBLIC }
            public.durationMinutes.setTextAndPlaceCursorAtEnd("30")
            public.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, fixture.putRecords.size, "published to the repo")
        // Widening the activity leaves its categories at the Followers default: its exact start goes to the followers space.
        val (tier, details) = fixture.spacePuts.single()
        assertEquals(Visibility.FOLLOWERS, tier)
        assertEquals(Nsid.FEED_ACTIVITY_DETAILS, details.getValue("\$type").jsonPrimitive.content)
        assertTrue("startedAt" in details)
        assertEquals("""{"visibility":"followers","chartsVisibility":"followers"}""", fixture.activityDefaults, "the default stays")
    }

    @Test
    fun everyCategoryCanBeMadePublicWithTheActivity() = runTest {
        fixture.activityDefaults = """{"visibility":"followers"}"""
        val repos = fixture.repos()
        val navigator = FakeNavigator(ManualActivityScreen)
        presenterTestOf({
            ManualActivityPresenter(
                navigator,
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            awaitUntil { it.visibility.activity == Visibility.FOLLOWERS }
                .visibility
                .eventSink(VisibilityEvent.ActivityChanged(Visibility.PUBLIC))
            var state = awaitUntil { it.visibility.activity == Visibility.PUBLIC }
            assertEquals(Visibility.FOLLOWERS, state.visibility.tierOf(DetailCategory.START_TIME), "widening leaves categories")
            state.visibility.eventSink(VisibilityEvent.CategoryChanged(DetailCategory.START_TIME, Visibility.PUBLIC))
            state = awaitUntil { it.visibility.tierOf(DetailCategory.START_TIME) == Visibility.PUBLIC }
            state.durationMinutes.setTextAndPlaceCursorAtEnd("30")
            state.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, fixture.putRecords.size)
        assertTrue(fixture.spacePuts.isEmpty(), "nothing narrower than the activity has data")
    }

    @Test
    fun aFollowersDefaultPublishesToTheFollowersSpace() = runTest {
        fixture.activityDefaults = """{"visibility":"followers"}"""
        val repos = fixture.repos()
        val navigator = FakeNavigator(ManualActivityScreen)
        presenterTestOf({
            ManualActivityPresenter(
                navigator,
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            val defaulted = awaitUntil { it.visibility.activity == Visibility.FOLLOWERS }
            defaulted.durationMinutes.setTextAndPlaceCursorAtEnd("30")
            defaulted.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(fixture.putRecords.isEmpty(), "never in the repo")
        assertEquals(listOf(Visibility.FOLLOWERS), fixture.spacePuts.map { it.first })
    }

    @Test
    fun aPdsWithoutSpacesOffersOnlyPublicAndSaysWhy() = runTest {
        fixture.activityDefaults = """{"visibility":"followers"}"""
        fixture.spacesSupported = false
        val repos = fixture.repos()
        val navigator = FakeNavigator(ManualActivityScreen)
        presenterTestOf({
            ManualActivityPresenter(
                navigator,
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            val form = awaitItem()
            assertEquals(Visibility.PUBLIC, form.visibility.activity, "the Followers default isn't read from a space the PDS can't host")
            assertFalse(form.visibility.canChoose)
            assertTrue(form.visibility.spacesUnsupported, "so the form says the server can't, not to sign in again")
            form.durationMinutes.setTextAndPlaceCursorAtEnd("30")
            form.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, fixture.putRecords.size, "published Public to the repo")
        assertTrue(fixture.spacePuts.isEmpty(), "nothing written to spaces")
    }

    @Test
    fun aSessionFromBeforeTheSpaceScopeIsAskedToSignInAgain() = runTest {
        fixture.scope = "atproto transition:generic"
        val repos = fixture.repos()
        presenterTestOf({
            ManualActivityPresenter(
                FakeNavigator(ManualActivityScreen),
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            val form = awaitItem()
            assertFalse(form.visibility.canChoose)
            assertFalse(form.visibility.spacesUnsupported, "the PDS supports spaces: signing in again lifts it")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun signInAgainFromTheNoticeEndsTheSessionForANewSignIn() = runTest {
        val repos = fixture.repos()
        presenterTestOf({
            ManualActivityPresenter(
                FakeNavigator(ManualActivityScreen),
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            awaitItem().eventSink(ManualActivityEvent.SignInAgain)
            repos.auth.session.first { it == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun offersStartTimeAndPaceOnlyOnceADistanceIsEntered() = runTest {
        fixture.activityDefaults = """{"visibility":"public","details":{"dive":"self"}}"""
        val repos = fixture.repos()
        val navigator = FakeNavigator(ManualActivityScreen)
        presenterTestOf({
            ManualActivityPresenter(
                navigator,
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            var state = awaitUntil { it.visibility.tierOf(DetailCategory.START_TIME) != null }
            assertEquals(listOf(DetailCategory.START_TIME), state.visibility.categories.map { it.category }, "no distance, no pace")
            // A pace needs a time as well as a distance.
            state.durationMinutes.setTextAndPlaceCursorAtEnd("30")

            state.distance.setTextAndPlaceCursorAtEnd("5")
            state = awaitUntil { it.visibility.tierOf(DetailCategory.SPEED) != null }
            assertEquals(listOf(DetailCategory.START_TIME, DetailCategory.SPEED), state.visibility.categories.map { it.category })
            state.visibility.eventSink(VisibilityEvent.CategoryChanged(DetailCategory.SPEED, Visibility.SELF))
            state = awaitUntil { it.visibility.tierOf(DetailCategory.SPEED) == Visibility.SELF }

            state.distance.clearText()
            state = awaitUntil { it.visibility.tierOf(DetailCategory.SPEED) == null }
            state.visibility.eventSink(VisibilityEvent.CategoryChanged(DetailCategory.SPEED, Visibility.PUBLIC))
            state.distance.setTextAndPlaceCursorAtEnd("5")
            state = awaitUntil { it.visibility.tierOf(DetailCategory.SPEED) != null }
            assertEquals(Visibility.SELF, state.visibility.tierOf(DetailCategory.SPEED), "kept while hidden; changes to it ignored")

            state.distance.clearText()
            state = awaitUntil { it.visibility.tierOf(DetailCategory.SPEED) == null }
            state.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, fixture.putRecords.size)
        assertTrue(fixture.spacePuts.isEmpty(), "an Only-me dive default with no dive data publishes nothing there")
    }

    @Test
    fun aManualRideStartsWithItsDefaultBikeAndSavesIt() = runTest {
        val created = Instant.parse("2026-10-20T12:00:00Z")
        fixture.gear.getOrPut("repo") { mutableMapOf() }["3tarmac"] =
            AtJson.encodeToJsonElement(GearItemRecord.serializer(), GearItemRecord("Tarmac", type = GearType.BIKE, createdAt = created))
                as JsonObject
        val tarmac = AtUri("at://${fixture.did.value}/${Nsid.GEAR_ITEM}/3tarmac")
        fixture.gearAutoAssign =
            AtJson.encodeToString(
                GearAutoAssignRecord.serializer(),
                GearAutoAssignRecord(created, sports = listOf(GearSportDefault(Sport.RIDE, gear = listOf(tarmac)))),
            )
        val repos = fixture.repos()
        val navigator = FakeNavigator(ManualActivityScreen)
        presenterTestOf({
            ManualActivityPresenter(
                navigator,
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            awaitItem().type.eventSink(ActivityTypeEvent.Select(ActivityType(Sport.RIDE)))
            val ride = awaitUntil { it.gear.selected.isNotEmpty() }
            assertEquals(listOf(tarmac), ride.gear.selected)
            ride.visibility.eventSink(VisibilityEvent.CategoryChanged(DetailCategory.GEAR, Visibility.PUBLIC))
            val public = awaitUntil { s ->
                s.visibility.categories.any { it.category == DetailCategory.GEAR && it.visibility == Visibility.PUBLIC }
            }
            public.durationMinutes.setTextAndPlaceCursorAtEnd("60")
            public.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf(tarmac.value), fixture.putRecords.single().getValue("gear").jsonArray.map { it.jsonPrimitive.content })
    }

    /** clubs/club-feed, Not in a club: Who sees it offers no club feed switch, and the activity isn't kept off. */
    @Test
    fun outsideAClubNoClubSwitchIsOffered() = runTest {
        val saved = saveManual { state -> assertEquals(null, state.visibility.clubsShown) }
        assertFalse("clubsHidden" in saved)
    }

    /** clubs/club-feed, Default off: the switch starts off, and saving as it is keeps the activity off club feeds. */
    @Test
    fun theSwitchStartsFromTheDefault() = runTest {
        fixture.inAClub = true
        fixture.clubPrefs = """{"${'$'}type":"${Nsid.ACTOR_CLUB_PREFS}","updatedAt":"2026-12-03T12:00:00Z","hideByDefault":true}"""
        val saved = saveManual(until = { it.visibility.clubsShown == false })
        assertEquals(true, saved.getValue("clubsHidden").jsonPrimitive.content.toBoolean())
    }

    /** clubs/club-feed, Kept off: an athlete in a club turns the switch off, and the activity is kept off club feeds. */
    @Test
    fun turningTheSwitchOffKeepsTheActivityOffClubFeeds() = runTest {
        fixture.inAClub = true
        val saved =
            saveManual(until = { it.visibility.clubsShown == true }) { state ->
                state.visibility.eventSink(VisibilityEvent.ClubsShownChanged(false))
            }
        assertEquals(true, saved.getValue("clubsHidden").jsonPrimitive.content.toBoolean())
    }

    /** Saves a 30-minute activity entered by hand once a state matches [until], after [before] acts on it, and returns the record. */
    private suspend fun saveManual(
        until: (ManualActivityState) -> Boolean = { true },
        before: (ManualActivityState) -> Unit = {},
    ): JsonObject {
        val repos = fixture.repos(defaultUnits = UnitSystem.Metric)
        val navigator = FakeNavigator(ManualActivityScreen)
        presenterTestOf({
            ManualActivityPresenter(
                navigator,
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            val ready = awaitUntil(until)
            before(ready)
            ready.durationMinutes.setTextAndPlaceCursorAtEnd("30")
            // The switch is the presenter's own state, so Save reads it as [before] left it.
            awaitUntil { it.durationEntered }.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        return fixture.putRecords.single()
    }

    /** feed/set-editor, Typed session: sets typed in Add activity are saved with it, their summary on its record. */
    @Test
    fun setsTypedByHandAreSavedWithTheirSummary() = runTest {
        val repos = fixture.repos(defaultUnits = UnitSystem.Metric)
        val navigator = FakeNavigator(ManualActivityScreen)
        presenterTestOf({
            ManualActivityPresenter(
                navigator,
                repos.activities,
                repos.units,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                Clock.System,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
                repos.feed,
            )
        }) {
            val run = awaitItem()
            assertEquals(null, run.sets, "a run takes no sets")
            run.type.eventSink(ActivityTypeEvent.Select(ActivityType(Sport.STRENGTH)))
            val strength = awaitUntil { it.sets != null }
            assertFalse(strength.visibility.categories.any { it.category == DetailCategory.SETS })
            strength.sets!!.eventSink(SetsEvent.AddExercise)
            awaitUntil { it.sets?.picker != null }.sets!!.eventSink(SetsEvent.Pick("squat", "barbell_back_squat"))
            val set = awaitUntil { it.sets?.sheet != null }.sets!!.sheet!!.sets.single()
            set.reps.setTextAndPlaceCursorAtEnd("10")
            set.weight.setTextAndPlaceCursorAtEnd("80")
            val typed = awaitUntil { it.sets?.sheet?.canConfirm == true }.sets!!
            typed.eventSink(SetsEvent.AddSet)
            typed.eventSink(SetsEvent.Confirm)
            val added = awaitUntil { it.sets?.setCount == 2 && it.visibility.categories.any { c -> c.category == DetailCategory.SETS } }
            added.durationMinutes.setTextAndPlaceCursorAtEnd("52")
            awaitUntil { it.durationEntered }.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        val record = fixture.putRecords.single { it.getValue("\$type").jsonPrimitive.content == Nsid.FEED_ACTIVITY }
        assertEquals(2L, record.getValue("setCount").jsonPrimitive.long)
        assertEquals(1_600_000L, record.getValue("setVolume").jsonPrimitive.long)
        val streams = fixture.putRecords.single { it.getValue("\$type").jsonPrimitive.content == Nsid.FEED_ACTIVITY_STREAMS }
        assertEquals(listOf("sets"), streams.getValue("channels").jsonArray.map { it.jsonPrimitive.content })
    }

    /** feed/set-editor, Recent first: the exercises of the athlete's own activities on the device, latest first, each once. */
    @Test
    fun recentExercisesComeFromTheActivitiesOnTheDevice() = runTest {
        val repos = fixture.repos(defaultUnits = UnitSystem.Metric)
        assertEquals(emptyList(), repos.feed.recentExercises())
        suspend fun workout(day: Int, vararg exercises: String) {
            val sets = exercises.map { WorkoutSet(category = it, reps = 5) }
            repos.activities.publish(
                ActivityDraft(
                    ActivityType(Sport.STRENGTH),
                    title = null,
                    description = null,
                    startedAt = Clock.System.now() - day.days,
                    elapsed = 1.hours,
                    distanceMeters = null,
                    streams = ActivityStreamData(time = emptyList(), sets = sets),
                ),
            )
        }
        workout(3, "deadlift", "squat")
        workout(1, "squat", "row", "squat")
        workout(2, "row", "curl")
        assertEquals(listOf("squat", "row", "curl", "deadlift"), repos.feed.recentExercises().map { it.category })
    }
}
