package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.activityfile.ActivityFileReader
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.record.BatchSaveRunner
import io.github.solcott.activitytracker.app.record.DuplicateAction
import io.github.solcott.activitytracker.app.record.DuplicateCheck
import io.github.solcott.activitytracker.app.record.ExistingActivityPreview
import io.github.solcott.activitytracker.app.record.ImportActivityEvent
import io.github.solcott.activitytracker.app.record.ImportActivityPresenter
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.record.ImportStart
import io.github.solcott.activitytracker.app.record.PartOfDay
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.CombineCue
import io.github.solcott.activitytracker.data.activity.trim.TrimDrafts
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.GearAutoAssignRecord
import io.github.solcott.activitytracker.lexicon.app.GearItemRecord
import io.github.solcott.activitytracker.lexicon.app.GearSportDefault
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.io.bytestring.ByteString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Importing a logbook (UDDF here) of several dives: picking them, and the duplicates among them. */
@Suppress("LargeClass") // One test per logbook case, each composing the presenter with every dependency.
class ImportLogbookPresenterTest {
    private val fixture = SessionTestFixture()

    /** A UDDF logbook of three dives on one day's clock (no zone): the first at a named site, the others untitled. */
    private val logbook = logbook("10:02", "14:30", "18:45")

    private fun logbook(vararg times: String) =
        ByteString(
            """<uddf version="3.2.0">
              <divesite><site id="s1"><name>Blue Hole</name></site></divesite>
              <gasdefinitions><mix id="ean32"><o2>0.32</o2></mix></gasdefinitions>
              <profiledata><repetitiongroup id="rg">
                ${times.mapIndexed { i, time -> logbookDive(i + 1, time, site = i == 0) }.joinToString("\n")}
              </repetitiongroup></profiledata>
            </uddf>"""
                .encodeToByteArray(),
        )

    /** A dive Alice already logged, as the AppView serves it. */
    private fun loggedDive(start: String, title: String? = "Blue Hole") =
        ActivityView(
            uri = AtUri.of(fixture.did, Nsid.FEED_ACTIVITY, "3klogged"),
            cid = Cid("bafylogged"),
            author = ProfileViewBasic(did = fixture.did, handle = Handle("alice.test")),
            record =
                ActivityRecord(
                    Sport.DIVE,
                    startedAt = Instant.parse(start),
                    elapsedTime = 2400,
                    createdAt = Instant.parse("2026-09-21T00:00:00Z"),
                    title = title,
                    device = "Garmin Descent Mk3",
                ),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Instant.parse("2026-09-21T00:00:00Z"),
        )

    private fun logbookDive(number: Int, time: String, site: Boolean) =
        """<dive id="d$number">
          <informationbeforedive>${if (site) "<link ref=\"s1\"/>" else ""}<divenumber>$number</divenumber>
            <datetime>2026-09-20T$time:00</datetime></informationbeforedive>
          <samples>
            <waypoint><depth>0</depth><divetime>0</divetime><temperature>299.15</temperature><switchmix ref="ean32"/></waypoint>
            <waypoint><depth>18</depth><divetime>1200</divetime></waypoint>
            <waypoint><depth>0</depth><divetime>2400</divetime></waypoint>
          </samples>
          <informationafterdive><greatestdepth>18</greatestdepth><diveduration>2400</diveduration></informationafterdive>
        </dive>"""

    @Test
    fun aLogbookListsItsDivesAllSelected() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(ImportActivityScreen())
        presenterTestOf({
            ImportActivityPresenter(
                ImportActivityScreen(),
                navigator,
                repos.activities,
                repos.manager,
                ActivityFileReader { error("not FIT") },
                repos.typeChoices,
                repos.gearChoices,
                repos.newDeviceChoices,
                repos.profiles,
                repos.feed,
                repos.defaults,
                repos.units,
                repos.suggestions,
                repos.saveStore,
                repos.saves,
                BatchSaveRunner(
                    repos.saveStore,
                    repos.saves,
                    repos.clients,
                    repos.activities,
                    repos.manager,
                    ActivityFileReader { error("not FIT") },
                ),
                TrimDrafts(),
                repos.auth,
                repos.photoReminder,
                repos.mentions,
            )
        }) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("logbook.uddf", logbook))
            val read = awaitUntil { it.batch != null }
            assertNull(read.preview, "a logbook isn't one activity")
            val batch = assertNotNull(read.batch)
            assertEquals(listOf("logbook.uddf"), batch.rows.map { it.fileName }.distinct())
            assertEquals(listOf(1, 2, 3), batch.rows.map { it.dive?.diveNumber })
            assertEquals(listOf("Blue Hole", null, null), batch.rows.map { it.title })
            assertEquals(3, batch.selectedCount)
            assertTrue(batch.allShownSelected)
            assertEquals(LocalDateTime(2026, 9, 20, 10, 2), assertNotNull(batch.clocks.singleOrNull()).clock.localStart)
            assertEquals(PartOfDay.Afternoon, batch.rows[1].defaultTitle.partOfDay)
            assertEquals(ActivityType(Sport.DIVE, SubSport.SINGLE_GAS), batch.rows[1].defaultTitle.type)
            assertEquals(18.0, batch.rows[0].dive?.maxDepthMeters)
            assertEquals(2400.seconds, batch.rows[0].elapsed)
            // Later states (the defaults and recent types loading) may still arrive; they're not this test's concern.
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun offersWhatAnySelectedDiveHolds() = runTest {
        // Only the first dive has heart rate.
        val withHeartRate =
            ByteString(
                logbook
                    .toByteArray()
                    .decodeToString()
                    .replaceFirst("<waypoint><depth>18</depth>", "<waypoint><heartrate>120</heartrate><depth>18</depth>")
                    .encodeToByteArray(),
            )
        val repos = fixture.repos()
        presenterTestOf({
            ImportActivityPresenter(
                ImportActivityScreen(),
                FakeNavigator(ImportActivityScreen()),
                repos.activities,
                repos.manager,
                ActivityFileReader { error("not FIT") },
                repos.typeChoices,
                repos.gearChoices,
                repos.newDeviceChoices,
                repos.profiles,
                repos.feed,
                repos.defaults,
                repos.units,
                repos.suggestions,
                repos.saveStore,
                repos.saves,
                BatchSaveRunner(
                    repos.saveStore,
                    repos.saves,
                    repos.clients,
                    repos.activities,
                    repos.manager,
                    ActivityFileReader { error("not FIT") },
                ),
                TrimDrafts(),
                repos.auth,
                repos.photoReminder,
                repos.mentions,
            )
        }) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("logbook.uddf", withHeartRate))
            val read = awaitUntil { it.batch != null && it.visibility.tierOf(DetailCategory.HEART_RATE) != null }
            assertTrue(read.visibility.tierOf(DetailCategory.DIVE) != null, "every dive has depths")

            read.eventSink(ImportActivityEvent.ItemToggled(0))
            val without = awaitUntil { it.batch?.selectedCount == 2 }
            assertEquals(null, without.visibility.tierOf(DetailCategory.HEART_RATE), "no selected dive has heart rate")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun divesToggleOneByOneAndAllAtOnce() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(ImportActivityScreen())
        presenterTestOf({
            ImportActivityPresenter(
                ImportActivityScreen(),
                navigator,
                repos.activities,
                repos.manager,
                ActivityFileReader { error("not FIT") },
                repos.typeChoices,
                repos.gearChoices,
                repos.newDeviceChoices,
                repos.profiles,
                repos.feed,
                repos.defaults,
                repos.units,
                repos.suggestions,
                repos.saveStore,
                repos.saves,
                BatchSaveRunner(
                    repos.saveStore,
                    repos.saves,
                    repos.clients,
                    repos.activities,
                    repos.manager,
                    ActivityFileReader { error("not FIT") },
                ),
                TrimDrafts(),
                repos.auth,
                repos.photoReminder,
                repos.mentions,
            )
        }) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("logbook.uddf", logbook))
            val read = awaitUntil { it.batch != null && !it.visibility.mustChoose }

            read.eventSink(ImportActivityEvent.ItemToggled(1))
            val one = awaitUntil { it.batch?.selectedCount == 2 }
            assertEquals(listOf(true, false, true), one.batch?.rows?.map { it.selected })
            assertEquals(false, one.batch?.allShownSelected)

            one.eventSink(ImportActivityEvent.AllShownSelected(false))
            val none = awaitUntil { it.batch?.selectedCount == 0 }
            none.eventSink(ImportActivityEvent.SaveBatch(persistentMapOf()))

            none.eventSink(ImportActivityEvent.AllShownSelected(true))
            assertEquals(true, awaitUntil { it.batch?.selectedCount == 3 }.batch?.allShownSelected)
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(fixture.putRecords.isEmpty(), "nothing selected, nothing saved")
    }

    @Test
    fun savingALogbookImportsTheSelectedDivesInThePickedZone() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(ImportActivityScreen())
        presenterTestOf({
            ImportActivityPresenter(
                ImportActivityScreen(),
                navigator,
                repos.activities,
                repos.manager,
                ActivityFileReader { error("not FIT") },
                repos.typeChoices,
                repos.gearChoices,
                repos.newDeviceChoices,
                repos.profiles,
                repos.feed,
                repos.defaults,
                repos.units,
                repos.suggestions,
                repos.saveStore,
                repos.saves,
                BatchSaveRunner(
                    repos.saveStore,
                    repos.saves,
                    repos.clients,
                    repos.activities,
                    repos.manager,
                    ActivityFileReader { error("not FIT") },
                ),
                TrimDrafts(),
                repos.auth,
                repos.photoReminder,
                repos.mentions,
            )
        }) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("logbook.uddf", logbook))
            awaitUntil { it.batch != null && !it.visibility.mustChoose }.eventSink(ImportActivityEvent.ItemToggled(1))
            awaitUntil { it.batch?.selectedCount == 2 }.eventSink(ImportActivityEvent.FileZoneChanged(0, "America/Cancun"))
            val placed = awaitUntil { it.batch?.clocks?.singleOrNull()?.clock?.zone?.id == "America/Cancun" }
            placed.eventSink(ImportActivityEvent.SaveBatch(persistentMapOf(1 to "Afternoon Dive", 2 to "Evening Dive")))
            awaitUntil { it.batchSaved != null }
            repos.activities.sync()
            cancelAndIgnoreRemainingEvents()
        }

        val saved = fixture.putRecords.filter { it.getValue("\$type").jsonPrimitive.content == Nsid.FEED_ACTIVITY }
        assertEquals(listOf("Blue Hole", "Evening Dive"), saved.map { it.getValue("title").jsonPrimitive.content })
        assertEquals(
            listOf("2026-09-20T15:02:00Z", "2026-09-20T23:45:00Z"),
            saved.map { it.getValue("startedAt").jsonPrimitive.content },
            "each dive's clock placed in Cancun (UTC-5)",
        )
        assertEquals(listOf("dive", "dive"), saved.map { it.getValue("sport").jsonPrimitive.content })
    }

    @Test
    fun eachPickedDiveKeepsTheLogbookNamingItsEntry() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(ImportActivityScreen())
        presenterTestOf({
            ImportActivityPresenter(
                ImportActivityScreen(),
                navigator,
                repos.activities,
                repos.manager,
                ActivityFileReader { error("not FIT") },
                repos.typeChoices,
                repos.gearChoices,
                repos.newDeviceChoices,
                repos.profiles,
                repos.feed,
                repos.defaults,
                repos.units,
                repos.suggestions,
                repos.saveStore,
                repos.saves,
                BatchSaveRunner(
                    repos.saveStore,
                    repos.saves,
                    repos.clients,
                    repos.activities,
                    repos.manager,
                    ActivityFileReader { error("not FIT") },
                ),
                TrimDrafts(),
                repos.auth,
                repos.photoReminder,
                repos.mentions,
            )
        }) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("logbook.uddf", logbook))
            val read = awaitUntil { it.batch != null && !it.visibility.mustChoose }
            assertFalse(read.originalTooLarge)
            read.eventSink(ImportActivityEvent.ItemToggled(1))
            awaitUntil { it.batch?.selectedCount == 2 }.eventSink(ImportActivityEvent.SaveBatch(persistentMapOf(2 to "Evening Dive")))
            awaitUntil { it.batchSaved != null }
            repos.activities.sync()
            cancelAndIgnoreRemainingEvents()
        }

        val sources = fixture.spacePuts.filter { (_, put) -> put.getValue("\$type").jsonPrimitive.content == Nsid.FEED_ACTIVITY_SOURCE }
        assertEquals(listOf(Visibility.SELF, Visibility.SELF), sources.map { it.first })
        assertEquals(listOf("0", "2"), sources.map { it.second.getValue("entry").jsonPrimitive.content })
        assertEquals(setOf("uddf"), sources.map { it.second.getValue("format").jsonPrimitive.content }.toSet())
        assertEquals(1, sources.map { it.second.getValue("file").toString() }.toSet().size, "both name the one stored logbook")
    }

    /** The import screen, reading every file as UDDF. */
    private fun presenter(
        repos: SessionTestFixture.Repos,
        navigator: FakeNavigator,
        screen: ImportActivityScreen = ImportActivityScreen(),
    ) =
        @Composable {
            ImportActivityPresenter(
                screen,
                navigator,
                repos.activities,
                repos.manager,
                ActivityFileReader { error("not FIT") },
                repos.typeChoices,
                repos.gearChoices,
                repos.newDeviceChoices,
                repos.profiles,
                repos.feed,
                repos.defaults,
                repos.units,
                repos.suggestions,
                repos.saveStore,
                repos.saves,
                BatchSaveRunner(
                    repos.saveStore,
                    repos.saves,
                    repos.clients,
                    repos.activities,
                    repos.manager,
                    ActivityFileReader { error("not FIT") },
                ),
                TrimDrafts(),
                repos.auth,
                repos.photoReminder,
                repos.mentions,
            )
        }

    private fun savedActivities() =
        fixture.putRkeys
            .zip(fixture.putRecords)
            .filter { (_, record) -> record.getValue("\$type").jsonPrimitive.content == Nsid.FEED_ACTIVITY }
            .map { (rkey, record) ->
                AtUri.of(fixture.did, Nsid.FEED_ACTIVITY, rkey) to AtJson.decodeFromJsonElement(ActivityRecord.serializer(), record)
            }

    @Test
    fun aDiveAlreadyLoggedStartsSetToCombineAndCanBeIgnored() = runTest {
        val repos = fixture.repos()
        fixture.ownActivities = listOf(loggedDive("2026-09-20T10:00:00Z"))
        val navigator = FakeNavigator(ImportActivityScreen())
        presenterTestOf(presenter(repos, navigator)) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("logbook.uddf", logbook))
            awaitUntil { it.batch != null && !it.visibility.mustChoose }.eventSink(ImportActivityEvent.FileZoneChanged(0, "UTC"))
            val checked = awaitUntil {
                it.batch?.clocks?.singleOrNull()?.clock?.zone?.id == "UTC" && it.duplicateCheck == DuplicateCheck.Done
            }
            val batch = assertNotNull(checked.batch)
            val duplicate = assertNotNull(batch.rows[0].duplicate)
            assertEquals(
                ExistingActivityPreview(
                    "Blue Hole",
                    // Read in the file's zone, UTC: 10:00 on its clock.
                    ImportStart(Instant.parse("2026-09-20T10:00:00Z").epochSeconds, utcOffsetMinutes = 0),
                    "Garmin Descent Mk3",
                    ActivityType(Sport.DIVE),
                    40.minutes,
                ),
                duplicate.existing,
            )
            assertEquals(DuplicateAction.Combine, duplicate.action, "Combine is the default")
            assertEquals(
                listOf(DuplicateAction.Ignore, DuplicateAction.ImportAnyway, DuplicateAction.Combine),
                duplicate.actions.toList(),
                "no merge, no group",
            )
            assertFalse(duplicate.stillUploading)
            assertEquals(listOf(true, true, true), batch.rows.map { it.selected })
            assertEquals(1 to 0, batch.existingDuplicates to batch.inBatchDuplicates)
            assertTrue(batch.allShownSelected, "duplicates aside")
            assertTrue(batch.selectable.isNotEmpty())

            checked.eventSink(ImportActivityEvent.AllShownSelected(false))
            val none = awaitUntil { it.batch?.selectedCount == 1 }
            assertEquals(true, none.batch?.rows?.get(0)?.selected, "Deselect all leaves duplicates as they are")
            none.eventSink(ImportActivityEvent.AllShownSelected(true))
            val all = awaitUntil { it.batch?.selectedCount == 3 }

            all.eventSink(ImportActivityEvent.ItemToggled(0))
            val ignored = awaitUntil { it.batch?.selectedCount == 2 }
            assertEquals(DuplicateAction.Ignore, ignored.batch?.rows?.get(0)?.duplicate?.action)
            ignored.eventSink(ImportActivityEvent.ItemToggled(0))
            assertEquals(DuplicateAction.Combine, awaitUntil { it.batch?.selectedCount == 3 }.batch?.rows?.get(0)?.duplicate?.action)
            all.eventSink(ImportActivityEvent.DuplicateActionChanged(0, DuplicateAction.Ignore))
            awaitUntil { it.batch?.selectedCount == 2 }.eventSink(ImportActivityEvent.SaveBatch(persistentMapOf()))
            awaitUntil { it.batchSaved != null }
            repos.activities.sync()
            cancelAndIgnoreRemainingEvents()
        }
        val saved = savedActivities().map { it.second }
        assertEquals(
            listOf("2026-09-20T14:30:00Z", "2026-09-20T18:45:00Z"),
            saved.map { it.startedAt.toString() },
            "the ignored dive isn't saved",
        )
        assertTrue(saved.none { it.combined != null }, "and the log is unchanged")
    }

    @Test
    fun aDiveImportedAnywayIsListedToCombineAfterSaving() = runTest {
        val repos = fixture.repos(suggestionClock = fixedClock("2026-09-21T00:00:00Z"))
        fixture.ownActivities = listOf(loggedDive("2026-09-20T10:00:00Z"))
        val navigator = FakeNavigator(ImportActivityScreen())
        presenterTestOf(presenter(repos, navigator)) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("logbook.uddf", logbook))
            awaitUntil { it.batch != null && !it.visibility.mustChoose }.eventSink(ImportActivityEvent.FileZoneChanged(0, "UTC"))
            val checked = awaitUntil {
                it.batch?.clocks?.singleOrNull()?.clock?.zone?.id == "UTC" && it.duplicateCheck == DuplicateCheck.Done
            }
            checked.eventSink(ImportActivityEvent.DuplicateActionChanged(0, DuplicateAction.ImportAnyway))
            awaitUntil { it.batch?.rows?.get(0)?.duplicate?.action == DuplicateAction.ImportAnyway }
                .eventSink(ImportActivityEvent.SaveBatch(persistentMapOf()))

            val listed = awaitUntil { it.savedSuggestions != null }
            val suggestion = listed.savedSuggestions!!.single()
            assertEquals(CombineCue.SameActivity, suggestion.cue)
            assertEquals(AtUri.of(fixture.did, Nsid.FEED_ACTIVITY, "3klogged"), suggestion.other.uri)
            assertEquals(Instant.parse("2026-09-20T10:02:00Z").epochSeconds, suggestion.startEpochSeconds)

            listed.eventSink(ImportActivityEvent.Saved.Open(suggestion.uri))
            assertEquals(ActivityDetailScreen(suggestion.uri.value, suggestOnOpen = true), navigator.awaitNextScreen())
            listed.eventSink(ImportActivityEvent.Saved.Done)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aLogbookWithNothingToCombineLeavesAfterSaving() = runTest {
        val repos = fixture.repos(suggestionClock = fixedClock("2026-09-21T00:00:00Z"))
        val navigator = FakeNavigator(ImportActivityScreen())
        presenterTestOf(presenter(repos, navigator)) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("logbook.uddf", logbook))
            awaitUntil { it.batch != null && it.duplicateCheck == DuplicateCheck.Done && !it.visibility.mustChoose }
                .eventSink(ImportActivityEvent.SaveBatch(persistentMapOf()))
            awaitUntil { it.batchSaved != null }
            repos.activities.sync()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun fixedClock(now: String) =
        object : Clock {
            override fun now() = Instant.parse(now)
        }

    @Test
    fun aDuplicateCombinesWithTheLoggedDive() = runTest {
        val repos = fixture.repos()
        val logged = loggedDive("2026-09-20T10:00:00Z")
        fixture.ownActivities = listOf(logged)
        fixture.activityRecord = AtJson.encodeToString(ActivityRecord.serializer(), logged.record)
        val navigator = FakeNavigator(ImportActivityScreen())
        presenterTestOf(presenter(repos, navigator)) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("logbook.uddf", logbook("10:02")))
            awaitUntil { it.preview != null && !it.visibility.mustChoose }.eventSink(ImportActivityEvent.TimeZoneChanged("UTC"))
            val checked = awaitUntil { it.preview?.clock?.zone?.id == "UTC" && it.duplicateCheck == DuplicateCheck.Done }
            assertEquals(DuplicateAction.Combine, checked.preview?.duplicate?.action)
            checked.eventSink(ImportActivityEvent.Save("Morning Dive"))
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        val (imported, combined) = savedActivities()
        assertEquals(Instant.parse("2026-09-20T10:02:00Z"), imported.second.startedAt, "the import is an activity of its own")
        assertNull(imported.second.recordingOf)
        assertEquals(setOf(logged.uri, imported.first), combined.second.combined?.members?.toSet())
        assertEquals("Blue Hole", combined.second.title, "it starts from the logged dive's title")
        assertEquals(Instant.parse("2026-09-20T10:00:00Z"), combined.second.startedAt)

        val source = fixture.spacePuts.single { (_, put) -> put.getValue("\$type").jsonPrimitive.content == Nsid.FEED_ACTIVITY_SOURCE }
        assertEquals("logbook.uddf", source.second.getValue("fileName").jsonPrimitive.content)
        assertEquals("0", source.second.getValue("entry").jsonPrimitive.content, "a logbook of one dive still names its entry")
    }

    @Test
    fun importAnywaySavesTheDiveOnItsOwn() = runTest {
        val repos = fixture.repos()
        fixture.ownActivities = listOf(loggedDive("2026-09-20T10:00:00Z"))
        val navigator = FakeNavigator(ImportActivityScreen())
        presenterTestOf(presenter(repos, navigator)) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("logbook.uddf", logbook("10:02")))
            awaitUntil { it.preview != null && !it.visibility.mustChoose }.eventSink(ImportActivityEvent.TimeZoneChanged("UTC"))
            awaitUntil { it.preview?.clock?.zone?.id == "UTC" && it.duplicateCheck == DuplicateCheck.Done }
                .eventSink(ImportActivityEvent.DuplicateActionChanged(0, DuplicateAction.ImportAnyway))
            awaitUntil { it.preview?.duplicate?.action == DuplicateAction.ImportAnyway }.eventSink(ImportActivityEvent.Save("Morning Dive"))
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        val saved = savedActivities().single().second
        assertEquals(Instant.parse("2026-09-20T10:02:00Z"), saved.startedAt)
        assertNull(saved.combined)
        assertNull(saved.recordingOf)
    }

    @Test
    fun aDiveStillUploadingCantBeCombinedWithYet() = runTest {
        val repos = fixture.repos()
        fixture.failWrites = true
        repos.activities.publish(
            ActivityDraft(ActivityType(Sport.DIVE), "Blue Hole", null, Instant.parse("2026-09-20T10:00:00Z"), 2400.seconds),
        )
        fixture.ownActivities = emptyList()
        presenterTestOf(presenter(repos, FakeNavigator(ImportActivityScreen()))) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("logbook.uddf", logbook("10:02")))
            awaitUntil { it.preview != null }.eventSink(ImportActivityEvent.TimeZoneChanged("UTC"))
            val checked = awaitUntil { it.preview?.clock?.zone?.id == "UTC" && it.preview?.duplicate != null }
            val duplicate = assertNotNull(checked.preview?.duplicate)
            assertTrue(duplicate.stillUploading)
            assertEquals(DuplicateAction.Ignore, duplicate.action, "not Combine while the logged dive is unsent")

            checked.eventSink(ImportActivityEvent.DuplicateActionChanged(0, DuplicateAction.Combine))
            checked.eventSink(ImportActivityEvent.DuplicateActionChanged(0, DuplicateAction.ImportAnyway))
            assertEquals(
                DuplicateAction.ImportAnyway,
                awaitUntil { it.preview?.duplicate?.action != DuplicateAction.Ignore }.preview?.duplicate?.action,
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aDiveTwiceInTheFileIsSavedOnceAsACombinedDive() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(ImportActivityScreen())
        presenterTestOf(presenter(repos, navigator)) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("two-computers.uddf", logbook("10:02", "10:03")))
            val read = awaitUntil { it.batch != null && it.duplicateCheck == DuplicateCheck.Done && !it.visibility.mustChoose }
            assertEquals(DuplicateAction.Combine, read.batch?.rows?.get(1)?.duplicate?.action)
            assertEquals(2, read.batch?.selectedCount)
            read.eventSink(ImportActivityEvent.SaveBatch(persistentMapOf(1 to "Morning Dive")))
            awaitUntil { it.batchSaved != null }
            repos.activities.sync()
            cancelAndIgnoreRemainingEvents()
        }
        val (first, second, combined) = savedActivities()
        assertEquals(listOf(first.first, second.first), combined.second.combined?.members)
        assertEquals("Blue Hole", combined.second.title, "it starts from the first copy's title")
        assertNull(first.second.recordingOf)
        assertNull(second.second.recordingOf)
    }

    @Test
    fun aZoneChangeCanMakeADuplicate() = runTest {
        val repos = fixture.repos()
        // Logged at 10:00 UTC; the file's 10:02 clock read in Cancun (UTC-5) is 15:02 UTC: the same length, 5 hours off.
        fixture.ownActivities = listOf(loggedDive("2026-09-20T10:00:00Z"))
        val navigator = FakeNavigator(ImportActivityScreen())
        presenterTestOf({
            ImportActivityPresenter(
                ImportActivityScreen(),
                navigator,
                repos.activities,
                repos.manager,
                ActivityFileReader { error("not FIT") },
                repos.typeChoices,
                repos.gearChoices,
                repos.newDeviceChoices,
                repos.profiles,
                repos.feed,
                repos.defaults,
                repos.units,
                repos.suggestions,
                repos.saveStore,
                repos.saves,
                BatchSaveRunner(
                    repos.saveStore,
                    repos.saves,
                    repos.clients,
                    repos.activities,
                    repos.manager,
                    ActivityFileReader { error("not FIT") },
                ),
                TrimDrafts(),
                repos.auth,
                repos.photoReminder,
                repos.mentions,
            )
        }) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("logbook.uddf", logbook))
            awaitUntil { it.batch != null }.eventSink(ImportActivityEvent.FileZoneChanged(0, "America/Cancun"))
            val cancun = awaitUntil {
                it.batch?.clocks?.singleOrNull()?.clock?.zone?.id == "America/Cancun" && it.duplicateCheck == DuplicateCheck.Done
            }
            assertEquals(5, cancun.batch?.rows?.get(0)?.duplicate?.hoursApart, "the file's dive is 5 hours after the logged one")

            cancun.eventSink(ImportActivityEvent.FileZoneChanged(0, "UTC"))
            assertEquals(
                0,
                awaitUntil { it.batch?.clocks?.singleOrNull()?.clock?.zone?.id == "UTC" }.batch?.rows?.get(0)?.duplicate?.hoursApart,
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aDiveTwiceInTheFileIsFlaggedEvenWhenTheLogCantBeRead() = runTest {
        val repos = fixture.repos()
        fixture.ownActivities = null
        val navigator = FakeNavigator(ImportActivityScreen())
        presenterTestOf({
            ImportActivityPresenter(
                ImportActivityScreen(),
                navigator,
                repos.activities,
                repos.manager,
                ActivityFileReader { error("not FIT") },
                repos.typeChoices,
                repos.gearChoices,
                repos.newDeviceChoices,
                repos.profiles,
                repos.feed,
                repos.defaults,
                repos.units,
                repos.suggestions,
                repos.saveStore,
                repos.saves,
                BatchSaveRunner(
                    repos.saveStore,
                    repos.saves,
                    repos.clients,
                    repos.activities,
                    repos.manager,
                    ActivityFileReader { error("not FIT") },
                ),
                TrimDrafts(),
                repos.auth,
                repos.photoReminder,
                repos.mentions,
            )
        }) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("two-computers.uddf", logbook("10:02", "10:03", "14:30")))
            val read = awaitUntil { it.duplicateCheck == DuplicateCheck.Failed && it.batch != null }
            val batch = assertNotNull(read.batch)
            assertEquals(listOf(null, 0, null), batch.rows.map { it.duplicate?.inBatchIndex })
            assertEquals(listOf(true, true, true), batch.rows.map { it.selected }, "the copy combines with the first")
            assertEquals(0 to 1, batch.existingDuplicates to batch.inBatchDuplicates)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aLogbookOfOnlyDuplicatesHasNothingToSelectAll() = runTest {
        val repos = fixture.repos()
        fixture.ownActivities = listOf(loggedDive("2026-09-20T10:00:00Z"))
        val navigator = FakeNavigator(ImportActivityScreen())
        presenterTestOf({
            ImportActivityPresenter(
                ImportActivityScreen(),
                navigator,
                repos.activities,
                repos.manager,
                ActivityFileReader { error("not FIT") },
                repos.typeChoices,
                repos.gearChoices,
                repos.newDeviceChoices,
                repos.profiles,
                repos.feed,
                repos.defaults,
                repos.units,
                repos.suggestions,
                repos.saveStore,
                repos.saves,
                BatchSaveRunner(
                    repos.saveStore,
                    repos.saves,
                    repos.clients,
                    repos.activities,
                    repos.manager,
                    ActivityFileReader { error("not FIT") },
                ),
                TrimDrafts(),
                repos.auth,
                repos.photoReminder,
                repos.mentions,
            )
        }) {
            // Both computers' copies of the logged dive: one matches the log, the other the log too.
            awaitItem().eventSink(ImportActivityEvent.FilePicked("two-computers.uddf", logbook("10:02", "10:03")))
            awaitUntil { it.batch != null }.eventSink(ImportActivityEvent.FileZoneChanged(0, "UTC"))
            val checked = awaitUntil {
                it.batch?.clocks?.singleOrNull()?.clock?.zone?.id == "UTC" && it.duplicateCheck == DuplicateCheck.Done
            }
            val batch = assertNotNull(checked.batch)
            assertEquals(2, batch.selectedCount, "both combine with the logged dive")
            assertEquals(false, batch.selectable.isNotEmpty(), "so the screen offers no Select all")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun everyDiveOfABatchListsTheGearPicked() = runTest {
        val created = Instant.parse("2026-09-01T12:00:00Z")
        fixture.gear.getOrPut("repo") { mutableMapOf() }["3bcd"] =
            AtJson.encodeToJsonElement(GearItemRecord.serializer(), GearItemRecord("BCD", type = GearType.DIVE_GEAR, createdAt = created))
                as JsonObject
        val bcd = AtUri("at://${fixture.did.value}/${Nsid.GEAR_ITEM}/3bcd")
        fixture.gearAutoAssign =
            AtJson.encodeToString(
                GearAutoAssignRecord.serializer(),
                GearAutoAssignRecord(created, sports = listOf(GearSportDefault(Sport.DIVE, gear = listOf(bcd)))),
            )
        val repos = fixture.repos()
        val navigator = FakeNavigator(ImportActivityScreen())
        presenterTestOf(presenter(repos, navigator)) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("logbook.uddf", logbook))
            // No detail can be set before the defaults are read.
            val read = awaitUntil { it.batch != null && it.gear?.selected == listOf(bcd) && !it.visibility.mustChoose }
            read.visibility.eventSink(VisibilityEvent.CategoryChanged(DetailCategory.GEAR, Visibility.PUBLIC))
            val public = awaitUntil { s ->
                s.visibility.categories.any { it.category == DetailCategory.GEAR && it.visibility == Visibility.PUBLIC }
            }
            public.eventSink(ImportActivityEvent.SaveBatch(persistentMapOf(1 to "Afternoon Dive", 2 to "Evening Dive")))
            awaitUntil { it.batchSaved != null }
            repos.activities.sync()
            cancelAndIgnoreRemainingEvents()
        }
        val saved = savedActivities()
        assertTrue(saved.isNotEmpty())
        assertTrue(saved.all { (_, record) -> record.gear == listOf(bcd) }, saved.toString())
    }
}
