package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import app.cash.turbine.ReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.edit.PhotoDescriptionsEvent
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.gear.EditGearEvent
import io.github.solcott.activitytracker.app.gear.EditGearPresenter
import io.github.solcott.activitytracker.app.gear.EditGearScreen
import io.github.solcott.activitytracker.app.gear.EditGearState
import io.github.solcott.activitytracker.app.gear.GearCollectionChoice
import io.github.solcott.activitytracker.app.gear.GearMountedOn
import io.github.solcott.activitytracker.app.gear.GearPart
import io.github.solcott.activitytracker.app.gear.GearScreen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.GearAutoAssignRecord
import io.github.solcott.activitytracker.lexicon.app.GearCollectionRecord
import io.github.solcott.activitytracker.lexicon.app.GearItemRecord
import io.github.solcott.activitytracker.lexicon.app.GearMount
import io.github.solcott.activitytracker.lexicon.app.GearSportDefault
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
import kotlinx.io.bytestring.ByteString
import kotlinx.serialization.json.JsonObject

class EditGearPresenterTest {
    private val fixture = SessionTestFixture()
    private val created = Instant.parse("2026-10-20T12:00:00Z")
    private val bike = GearItemRecord("Stumpjumper", type = GearType.BIKE, createdAt = created, kind = "mountain", brand = "Specialized")

    private fun store(place: String, rkey: String, record: GearItemRecord) {
        fixture.gear.getOrPut(place) { mutableMapOf() }[rkey] =
            AtJson.encodeToJsonElement(GearItemRecord.serializer(), record) as JsonObject
    }

    private fun stored(place: String, rkey: String): GearItemRecord? =
        fixture.gear[place]?.get(rkey)?.let { AtJson.decodeFromJsonElement(GearItemRecord.serializer(), it) }

    private suspend fun test(
        screen: EditGearScreen,
        navigator: FakeNavigator = FakeNavigator(screen),
        units: UnitSystem = UnitSystem.Metric,
        block: suspend ReceiveTurbine<EditGearState>.() -> Unit,
    ) {
        val repos = fixture.repos(defaultUnits = units)
        presenterTestOf(
            {
                EditGearPresenter(
                    screen,
                    navigator,
                    repos.gear,
                    repos.gearDefaults,
                    repos.gearCollections,
                    repos.profiles,
                    repos.units,
                    repos.recentTypes,
                    Clock.System,
                    repos.photoReminder,
                )
            },
            block = block,
        )
        assertEquals(0, repos.activities.sync(), "every queued save is sent")
    }

    @Test
    fun aNewItemStartsAtOnlyMeAndSavesThere() = runTest {
        val navigator = FakeNavigator(EditGearScreen())
        test(EditGearScreen(), navigator) {
            val form = awaitUntil { it.content.hasLoaded }
            assertEquals(Visibility.SELF, form.visibility)
            assertTrue(form.isNew)
            form.name.setTextAndPlaceCursorAtEnd("Old trainers")
            form.eventSink(EditGearEvent.TypeChanged(GearType.SHOES))
            awaitUntil { it.type == GearType.SHOES }.eventSink(EditGearEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        val saved = fixture.gear.getValue(Visibility.SELF).values.single()
        val record = AtJson.decodeFromJsonElement(GearItemRecord.serializer(), saved)
        assertEquals("Old trainers", record.name)
        assertEquals(GearType.SHOES, record.type)
        assertNull(record.brand)
        assertNull(fixture.gear[pdsRepo])
    }

    /** feed/photo-descriptions: a new item's photo is described in its sheet and saved with the description. */
    @Test
    fun aPhotosDescriptionIsSavedWithTheItem() = runTest {
        val navigator = FakeNavigator(EditGearScreen())
        test(EditGearScreen(), navigator) {
            val form = awaitUntil { it.content.hasLoaded }
            form.name.setTextAndPlaceCursorAtEnd("Trail bike")
            form.eventSink(EditGearEvent.PhotoPicked(PickedPhoto(ByteString(byteArrayOf(1, 2)), "image/webp", 4, 3)))
            val picked = awaitUntil { it.photo != null }
            assertEquals(1, picked.descriptions.undescribed)
            picked.descriptions.eventSink(PhotoDescriptionsEvent.Open(0))
            awaitUntil { it.descriptions.editing == 0 }.descriptions.field.setTextAndPlaceCursorAtEnd(" Green hardtail ")
            awaitUntil { it.descriptions.count == "Green hardtail".length }.descriptions.eventSink(PhotoDescriptionsEvent.Done)
            val described = awaitUntil { it.descriptions.isDescribed(0) }
            assertEquals("Green hardtail", described.photo?.alt)
            described.eventSink(EditGearEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        val saved = fixture.gear.getValue(Visibility.SELF).values.single()
        assertEquals("Green hardtail", AtJson.decodeFromJsonElement(GearItemRecord.serializer(), saved).photo?.alt)
    }

    @Test
    fun aSaveWhileTheServerCantBeReachedClosesShowsAtOnceAndIsSentLater() = runTest {
        store(Visibility.SELF, "3gravel", bike)
        val repos = fixture.repos()
        val screen = EditGearScreen("3gravel")
        val navigator = FakeNavigator(screen)
        val present: @Composable (FakeNavigator) -> EditGearState = { nav ->
            EditGearPresenter(
                screen,
                nav,
                repos.gear,
                repos.gearDefaults,
                repos.gearCollections,
                repos.profiles,
                repos.units,
                repos.recentTypes,
                Clock.System,
                repos.photoReminder,
            )
        }
        presenterTestOf({ present(navigator) }) {
            val form = awaitUntil { it.content.hasLoaded && it.name.text.isNotEmpty() }
            fixture.failWrites = true
            form.name.setTextAndPlaceCursorAtEnd("Gravel bike")
            form.eventSink(EditGearEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, repos.activities.sync(), "queued until the server takes it")
        // Gear lists it at once, and the form, opened again, shows it and says it's waiting to upload.
        assertEquals("Gravel bike", repos.gear.item("3gravel")?.record?.name)
        presenterTestOf({ present(FakeNavigator(screen)) }) {
            val reopened = awaitUntil { it.content.hasLoaded && it.saveWaiting }
            assertEquals("Gravel bike", reopened.name.text.toString())
            cancelAndIgnoreRemainingEvents()
        }

        fixture.failWrites = false
        assertEquals(0, repos.activities.sync())
        assertEquals("Gravel bike", stored(Visibility.SELF, "3gravel")?.name)
    }

    @Test
    fun aDoubleTapSavesOnce() = runTest {
        val navigator = FakeNavigator(EditGearScreen())
        test(EditGearScreen(), navigator) {
            val form = awaitUntil { it.content.hasLoaded }
            form.name.setTextAndPlaceCursorAtEnd("Skis")
            val gate = CompletableDeferred<Unit>()
            fixture.gate = gate
            // A save only queues (the outbox sends it), so `saving` may come and go between two states: tap again before the first runs.
            form.eventSink(EditGearEvent.Save)
            form.eventSink(EditGearEvent.Save)
            gate.complete(Unit)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, fixture.gear.getValue(Visibility.SELF).size)
        assertEquals(1, fixture.spacePuts.size)
    }

    @Test
    fun aBlankNameIsRefused() = runTest {
        test(EditGearScreen()) {
            val form = awaitUntil { it.content.hasLoaded }
            form.name.setTextAndPlaceCursorAtEnd("   ")
            form.eventSink(EditGearEvent.Save)
            val refused = awaitUntil { it.nameMissing }
            assertNull(refused.error)
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(fixture.gear.isEmpty())
    }

    @Test
    fun choosingRetireInTheDeleteConfirmationRetires() = runTest {
        store(pdsRepo, "3bike", bike)
        val navigator = FakeNavigator(EditGearScreen("3bike"))
        test(EditGearScreen("3bike"), navigator) {
            val form = awaitUntil { it.content.hasLoaded && it.name.text.isNotEmpty() }
            assertEquals("Stumpjumper", form.name.text.toString())
            assertEquals("mountain", form.kind)
            assertEquals(Visibility.PUBLIC, form.visibility)
            form.eventSink(EditGearEvent.Delete)
            awaitUntil { it.confirmingDelete }.eventSink(EditGearEvent.Retire)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        val retired = assertNotNull(stored(pdsRepo, "3bike"))
        assertNotNull(retired.retiredAt)
        assertEquals("Specialized", retired.brand)
    }

    @Test
    fun aConfirmedDeleteRemovesTheItem() = runTest {
        store(Visibility.FOLLOWERS, "3helmet", GearItemRecord("Helmet", type = GearType.HELMET, createdAt = created))
        val navigator = FakeNavigator(EditGearScreen("3helmet"))
        test(EditGearScreen("3helmet"), navigator) {
            val form = awaitUntil { it.content.hasLoaded && it.name.text.isNotEmpty() }
            form.eventSink(EditGearEvent.Delete)
            awaitUntil { it.confirmingDelete }.eventSink(EditGearEvent.ConfirmDelete)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertNull(stored(Visibility.FOLLOWERS, "3helmet"))
    }

    @Test
    fun anOlderSessionIsAskedToSignInAgainAndKeepsTheForm() = runTest {
        fixture.scope = "${AppScopes.DEFAULT_SCOPE}&collection=${Nsid.FEED_ACTIVITY}"
        val navigator = FakeNavigator(EditGearScreen())
        test(EditGearScreen(), navigator) {
            val form = awaitUntil { it.content.hasLoaded }
            form.name.setTextAndPlaceCursorAtEnd("Speedgoat 5")
            form.eventSink(EditGearEvent.Save)
            val failed = awaitUntil { it.error != null && !it.saving }
            assertEquals(UiError.Kind.GearSignInAgain, failed.error?.kind)
            assertEquals("Speedgoat 5", failed.name.text.toString())

            failed.eventSink(EditGearEvent.VisibilityChanged(Visibility.PUBLIC))
            awaitUntil { it.visibility == Visibility.PUBLIC }.eventSink(EditGearEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals("Speedgoat 5", fixture.gear.getValue(pdsRepo).values.single()["name"].toString().trim('"'))
    }

    @Test
    fun unretiringClearsTheDate() = runTest {
        store(Visibility.SELF, "3shoes", GearItemRecord("Speedgoat 5", type = GearType.SHOES, createdAt = created, retiredAt = created))
        val navigator = FakeNavigator(EditGearScreen("3shoes"))
        test(EditGearScreen("3shoes"), navigator) {
            val form = awaitUntil { it.content.hasLoaded && it.retiredOn != null }
            form.eventSink(EditGearEvent.Unretire)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertNull(assertNotNull(stored(Visibility.SELF, "3shoes")).retiredAt)
    }

    @Test
    fun theRetiredDateIsTheDayInTheDevicesZone() = runTest {
        val system = java.util.TimeZone.getDefault()
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/New_York"))
        try {
            // 23:30 on the 21st in New York.
            val retired = Instant.parse("2026-10-22T03:30:00Z")
            store(Visibility.SELF, "3shoes", GearItemRecord("Speedgoat 5", type = GearType.SHOES, createdAt = created, retiredAt = retired))
            test(EditGearScreen("3shoes")) {
                val form = awaitUntil { it.content.hasLoaded && it.retiredOn != null }
                assertEquals(LocalDate(2026, 10, 21), form.retiredOn)
                cancelAndIgnoreRemainingEvents()
            }
        } finally {
            java.util.TimeZone.setDefault(system)
        }
    }

    private companion object {
        const val pdsRepo = "repo"
    }

    @Test
    fun aRenameIsCountedAndUndoingItLeavesNothingToSave() = runTest {
        store(pdsRepo, "3bike", bike)
        test(EditGearScreen("3bike")) {
            val form = awaitUntil { it.content.hasLoaded && it.name.text.isNotEmpty() }
            assertTrue(form.changes.isEmpty())
            assertFalse(form.canSave)
            form.name.setTextAndPlaceCursorAtEnd("Appaloosa")
            val renamed = awaitUntil { it.changes.isNotEmpty() }
            assertEquals(listOf(GearPart.NameAndNotes), renamed.changes.map { it.part })
            assertEquals(AppText.count("edit_changes", 1), renamed.changesTitle)
            assertEquals(AppText.named("gear_change_name"), renamed.changesLine)
            assertTrue(renamed.canSave)
            renamed.name.setTextAndPlaceCursorAtEnd("Stumpjumper ")
            val undone = awaitUntil { it.changes.isEmpty() }
            assertFalse(undone.canSave)
            assertEquals(AppText.named("edit_nothing_to_save"), undone.changesLine)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun retireWaitsWhileAChangeIsUnsaved() = runTest {
        store(pdsRepo, "3bike", bike)
        val navigator = FakeNavigator(EditGearScreen("3bike"))
        test(EditGearScreen("3bike"), navigator) {
            val form = awaitUntil { it.content.hasLoaded && it.name.text.isNotEmpty() }
            form.eventSink(EditGearEvent.ToggleSport(Sport.RIDE))
            val changed = awaitUntil { it.changes.isNotEmpty() }
            assertEquals(listOf(GearPart.Sports), changed.changes.map { it.part })
            assertFalse(changed.canRetire)
            changed.eventSink(EditGearEvent.Retire)
            // Leaving asks first while the change is unsaved.
            changed.eventSink(EditGearEvent.Back)
            val asking = awaitUntil { it.confirmDiscard }
            assertFalse(asking.saving)
            asking.eventSink(EditGearEvent.KeepEditing)
            awaitUntil { !it.confirmDiscard }.eventSink(EditGearEvent.Back)
            awaitUntil { it.confirmDiscard }.eventSink(EditGearEvent.Discard)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertNull(assertNotNull(stored(pdsRepo, "3bike")).retiredAt, "refused while the sport was unsaved")
    }

    @Test
    fun aNewItemsBarAsksForANameAndARefusedSaveOpensIt() = runTest {
        test(EditGearScreen()) {
            val form = awaitUntil { it.content.hasLoaded }
            assertTrue(form.opensName)
            assertFalse(form.named)
            assertEquals(AppText.named("gear_new_item"), form.changesTitle)
            assertEquals(AppText.named("gear_name_to_save"), form.changesLine)
            form.eventSink(EditGearEvent.TypeChanged(GearType.SHOES))
            val typed = awaitUntil { it.type == GearType.SHOES }
            assertEquals(listOf(GearPart.ItemType), typed.changes.map { it.part })
            typed.eventSink(EditGearEvent.Save)
            val refused = awaitUntil { it.nameMissing }
            assertTrue(refused.opensName)
            refused.name.setTextAndPlaceCursorAtEnd("Speedgoat 5")
            val named = awaitUntil { it.named }
            assertFalse(named.nameMissing)
            assertEquals(
                AppText.joined(listOf(AppText.named("gear_type"), AppText.named("gear_change_name"))),
                named.changesLine,
            )
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(fixture.gear.isEmpty())
    }

    @Test
    fun anItemBecomesADefaultForTheTypesTicked() = runTest {
        store(pdsRepo, "3tarmac", GearItemRecord("Tarmac", type = GearType.BIKE, createdAt = created))
        val navigator = FakeNavigator(EditGearScreen("3tarmac"))
        val ride = ActivityType(Sport.RIDE)
        test(EditGearScreen("3tarmac"), navigator) {
            val form = awaitUntil { it.content.hasLoaded }
            assertEquals(emptyList(), form.defaultFor)
            form.eventSink(EditGearEvent.ToggleDefault(ride))
            awaitUntil { it.defaultFor == listOf(ride) }.eventSink(EditGearEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        val saved = AtJson.decodeFromString(GearAutoAssignRecord.serializer(), fixture.gearAutoAssign!!)
        val tarmac = AtUri("at://${fixture.did.value}/${Nsid.GEAR_ITEM}/3tarmac")
        assertEquals(listOf(GearSportDefault(Sport.RIDE, gear = listOf(tarmac))), saved.sports)

        // Opened again, the form shows it.
        test(EditGearScreen("3tarmac")) {
            assertEquals(listOf(ride), awaitUntil { it.content.hasLoaded && it.defaultFor.isNotEmpty() }.defaultFor)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anOlderSessionCantSaveDefaults() = runTest {
        fixture.scope = "${AppScopes.DEFAULT_SCOPE}&collection=${Nsid.FEED_ACTIVITY}&collection=${Nsid.GEAR_ITEM}"
        store(pdsRepo, "3tarmac", GearItemRecord("Tarmac", type = GearType.BIKE, createdAt = created))
        test(EditGearScreen("3tarmac")) {
            val form = awaitUntil { it.content.hasLoaded }
            form.eventSink(EditGearEvent.ToggleDefault(ActivityType(Sport.RIDE)))
            awaitUntil { it.defaultFor.isNotEmpty() }.eventSink(EditGearEvent.Save)
            val failed = awaitUntil { it.error != null && !it.saving }
            assertEquals(UiError.Kind.GearSignInAgain, failed.error?.kind)
            assertEquals(listOf(ActivityType(Sport.RIDE)), failed.defaultFor, "the form keeps the choice")
            cancelAndIgnoreRemainingEvents()
        }
        assertNull(fixture.gearAutoAssign)
    }

    private suspend fun savesStarting(units: UnitSystem, distance: String, hours: String): GearItemRecord {
        val navigator = FakeNavigator(EditGearScreen())
        test(EditGearScreen(), navigator, units) {
            val form = awaitUntil { it.content.hasLoaded }
            assertEquals(units, form.units)
            form.name.setTextAndPlaceCursorAtEnd("Used bike")
            form.startingDistance.setTextAndPlaceCursorAtEnd(distance)
            form.startingTime.setTextAndPlaceCursorAtEnd(hours)
            form.eventSink(EditGearEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        return AtJson.decodeFromJsonElement(GearItemRecord.serializer(), fixture.gear.getValue(Visibility.SELF).values.single())
    }

    @Test
    fun startingDistanceInKilometersAndTimeInHoursAreSavedInMetersAndSeconds() = runTest {
        val record = savesStarting(UnitSystem.Metric, "2000", "120.5")
        assertEquals(2_000_000L, record.startingDistance)
        assertEquals(433_800L, record.startingTime)
    }

    @Test
    fun startingDistanceInMilesIsSavedInMeters() = runTest {
        val record = savesStarting(UnitSystem.Imperial, "1,5", "")
        assertEquals(2_414L, record.startingDistance)
        assertNull(record.startingTime)
    }

    @Test
    fun startingUsageIsShownInTheAthletesUnits() = runTest {
        store("repo", "3bike", bike.copy(startingDistance = 1_609_344, startingTime = 7_200))
        test(EditGearScreen("3bike"), units = UnitSystem.Imperial) {
            val form = awaitUntil { it.content.hasLoaded && it.startingDistance.text.isNotEmpty() }
            assertEquals("1000", form.startingDistance.text.toString())
            assertEquals("2", form.startingTime.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun defaultsThatCantBeReadAreNotNoneAndCantBeChanged() = runTest {
        store(pdsRepo, "3tarmac", GearItemRecord("Tarmac", type = GearType.BIKE, createdAt = created))
        val tarmac = uri("3tarmac")
        // An answer that doesn't parse: the read fails.
        fixture.gearAutoAssign = "{"
        val navigator = FakeNavigator(EditGearScreen("3tarmac"))
        val ride = ActivityType(Sport.RIDE)
        val run = ActivityType(Sport.RUN)
        test(EditGearScreen("3tarmac"), navigator) {
            val failed = awaitUntil { it.content.hasLoaded && it.defaultsContent.errorOrNull != null }
            assertFalse(failed.canChangeDefaults)
            failed.eventSink(EditGearEvent.ToggleDefault(run))
            testScheduler.runCurrent()
            fixture.gearAutoAssign =
                AtJson.encodeToString(
                    GearAutoAssignRecord.serializer(),
                    GearAutoAssignRecord(created, sports = listOf(GearSportDefault(Sport.RIDE, gear = listOf(tarmac)))),
                )
            failed.eventSink(EditGearEvent.RetryDefaults)
            val read = awaitUntil { it.canChangeDefaults && it.defaultFor.isNotEmpty() }
            assertEquals(listOf(ride), read.defaultFor, "the tick made while unread was refused")
            assertTrue(read.changes.isEmpty())
            read.eventSink(EditGearEvent.ToggleDefault(run))
            awaitUntil { it.defaultFor.size == 2 }.eventSink(EditGearEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        val saved = AtJson.decodeFromString(GearAutoAssignRecord.serializer(), fixture.gearAutoAssign!!)
        assertEquals(setOf(Sport.RIDE, Sport.RUN), saved.sports.orEmpty().map { it.sport }.toSet(), "the default it had is kept")
    }

    private fun uri(rkey: String) = AtUri("at://${fixture.did.value}/${Nsid.GEAR_ITEM}/$rkey")

    private fun raceKit(vararg members: String) {
        fixture.gearCollections["3kit"] =
            AtJson.encodeToJsonElement(
                GearCollectionRecord.serializer(),
                GearCollectionRecord("Race kit", createdAt = created, items = members.map(::uri)),
            ) as JsonObject
    }

    private fun raceKitItems() =
        AtJson.decodeFromJsonElement(GearCollectionRecord.serializer(), fixture.gearCollections.getValue("3kit")).items

    @Test
    fun addingTheHelmetToRaceKitListsItAtTheEnd() = runTest {
        store(pdsRepo, "3tarmac", GearItemRecord("Tarmac", type = GearType.BIKE, createdAt = created))
        store(pdsRepo, "3helmet", GearItemRecord("Aero helmet", type = GearType.HELMET, createdAt = created))
        raceKit("3tarmac")
        val navigator = FakeNavigator(EditGearScreen("3helmet"))
        test(EditGearScreen("3helmet"), navigator) {
            val form = awaitUntil { it.content.hasLoaded && it.collections.isNotEmpty() }
            assertEquals(listOf(GearCollectionChoice("3kit", "Race kit", member = false)), form.collections)
            form.eventSink(EditGearEvent.ToggleCollection("3kit"))
            awaitUntil { it.collections.single().member }.eventSink(EditGearEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf(uri("3tarmac"), uri("3helmet")), raceKitItems())
    }

    @Test
    fun removingTheHelmetFromRaceKit() = runTest {
        store(pdsRepo, "3tarmac", GearItemRecord("Tarmac", type = GearType.BIKE, createdAt = created))
        store(pdsRepo, "3helmet", GearItemRecord("Aero helmet", type = GearType.HELMET, createdAt = created))
        raceKit("3tarmac", "3helmet")
        val navigator = FakeNavigator(EditGearScreen("3helmet"))
        test(EditGearScreen("3helmet"), navigator) {
            val form = awaitUntil { it.content.hasLoaded && it.collections.isNotEmpty() }
            assertTrue(form.collections.single().member)
            form.eventSink(EditGearEvent.ToggleCollection("3kit"))
            awaitUntil { !it.collections.single().member }.eventSink(EditGearEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf(uri("3tarmac")), raceKitItems())
    }

    private val march = Instant.parse("2026-03-01T00:00:00Z")

    @Test
    fun aMountedChainShowsItsBikeAndOpensIt() = runTest {
        val tarmac = AtUri.of(fixture.did, Nsid.GEAR_ITEM, "3tarmac")
        store(pdsRepo, "3tarmac", bike.copy(name = "Tarmac"))
        store(
            pdsRepo,
            "3chain",
            GearItemRecord("Chain #3", type = GearType.COMPONENT, createdAt = created, mounts = listOf(GearMount(tarmac, from = march))),
        )
        val navigator = FakeNavigator(EditGearScreen("3chain"))
        test(EditGearScreen("3chain"), navigator) {
            val form = awaitUntil { it.mountedOn != null }
            assertEquals(GearMountedOn(tarmac.value, "Tarmac", march.toLocalDateTime(TimeZones.device()).date), form.mountedOn)
            form.eventSink(EditGearEvent.OpenMountedOn)
            assertEquals(GearScreen(tarmac.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anUnmountedItemShowsNoParent() = runTest {
        store(pdsRepo, "3chain", GearItemRecord("Chain #3", type = GearType.COMPONENT, createdAt = created))
        test(EditGearScreen("3chain")) {
            assertNull(awaitUntil { it.content.hasLoaded && it.name.text.isNotEmpty() }.mountedOn)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNewItemAddedToReplaceAChainIsSavedThenMountedInItsPlace() = runTest {
        val tarmac = AtUri.of(fixture.did, Nsid.GEAR_ITEM, "3tarmac")
        store(pdsRepo, "3tarmac", bike.copy(name = "Tarmac"))
        store(
            pdsRepo,
            "3chain3",
            GearItemRecord("Chain #3", type = GearType.COMPONENT, createdAt = created, mounts = listOf(GearMount(tarmac, from = march))),
        )
        val screen = EditGearScreen(mountOn = tarmac.value, replacing = AtUri.of(fixture.did, Nsid.GEAR_ITEM, "3chain3").value)
        val navigator = FakeNavigator(screen)
        test(screen, navigator) {
            val form = awaitUntil { it.content.hasLoaded }
            assertEquals(GearType.COMPONENT, form.type)
            form.name.setTextAndPlaceCursorAtEnd("Chain #4")
            form.eventSink(EditGearEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        val chain4 =
            fixture.gear.getValue(Visibility.SELF).values.single().let { AtJson.decodeFromJsonElement(GearItemRecord.serializer(), it) }
        val from = chain4.mounts.orEmpty().single()
        assertEquals(tarmac, from.parent)
        assertNull(from.to)
        val chain3 = AtJson.decodeFromJsonElement(GearItemRecord.serializer(), fixture.gear.getValue(pdsRepo).getValue("3chain3"))
        assertEquals(from.from, chain3.mounts.orEmpty().single().to)
    }
}
