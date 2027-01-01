package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.activityfile.ActivityFileReader
import io.github.solcott.activitytracker.activityfile.DecodedActivity
import io.github.solcott.activitytracker.activityfile.DecodedSample
import io.github.solcott.activitytracker.activityfile.DecodedSource
import io.github.solcott.activitytracker.activityfile.DecodedSummary
import io.github.solcott.activitytracker.app.edit.ActivityDetailsFields
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.record.BatchSaveRunner
import io.github.solcott.activitytracker.app.record.ImportActivityEvent
import io.github.solcott.activitytracker.app.record.ImportActivityPresenter
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.record.ManualActivityEvent
import io.github.solcott.activitytracker.app.record.ManualActivityPresenter
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.data.activity.trim.TrimDrafts
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.io.bytestring.ByteString
import kotlinx.serialization.json.jsonPrimitive

/** Mentions in the description of an activity that isn't saved yet (feed/mentions, "Suggestions without a conversation"). */
class RecordMentionsTest {
    private val fixture = SessionTestFixture()

    /** The saved activity's description, and whom it mentions. */
    private fun saved(): Pair<String?, List<String>> {
        val json = fixture.putRecords.single { it["\$type"]?.jsonPrimitive?.content == Nsid.FEED_ACTIVITY }
        val record = AtJson.decodeFromJsonElement(ActivityRecord.serializer(), json)
        return record.description to MentionText.of(record.description.orEmpty(), record.descriptionFacets).links.map { it.target }
    }

    @Test
    fun anActivityEnteredByHandMentionsWhoWasPickedAndSaysWhoWontSeeIt() = runTest {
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
                repos.sites,
                repos.routes,
                fixture.routePicks,
                repos.venuePicks,
                fixture.locator,
                repos.segmentPrefs,
            )
        }) {
            val initial = awaitItem()
            initial.entry.minutes.edit { append("30") }
            val written = typeMention(initial.details.description, "With @dan", "did:plc:dana") { it.details.mentions }
            assertNull(written.visibility.unseenMentions, "everyone sees it")
            written.visibility.eventSink(VisibilityEvent.ActivityChanged(Visibility.MUTUALS))
            val narrowed = awaitUntil { it.visibility.unseenMentions != null }
            val dana = AppText.named("handle_format", AppText.written("dana.test"))
            assertEquals(AppText.named("mention_choice_unseen_one", dana), narrowed.visibility.unseenMentions)
            assertEquals(true, narrowed.details.mentions.unseen != null, "and under the description")
            narrowed.visibility.eventSink(VisibilityEvent.ActivityChanged(Visibility.FOLLOWERS))
            val followers = awaitUntil { it.visibility.unseenMentions == null && it.details.mentions.unseen == null }
            followers.visibility.eventSink(VisibilityEvent.ActivityChanged(Visibility.PUBLIC))
            awaitUntil { it.visibility.activity == Visibility.PUBLIC }.eventSink(ManualActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals("With @dana.test" to listOf("did:plc:dana"), saved())
        assertEquals(listOf(mapOf("q" to listOf("dan"))), fixture.mentions.asked, "nothing of the activity is sent, nor is she looked up")
    }

    @Test
    fun nothingInAFilesNotesBecomesAMention() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(ImportActivityScreen())
        val reader = ActivityFileReader { run.copy(notes = "With @bob.test on Wiggly Woods") }
        presenterTestOf({
            ImportActivityPresenter(
                ImportActivityScreen(),
                navigator,
                repos.activities,
                repos.manager,
                reader,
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
                BatchSaveRunner(repos.saveStore, repos.saves, repos.clients, repos.activities, repos.manager, reader),
                TrimDrafts(),
                repos.auth,
                repos.photoReminder,
                repos.mentions,
            )
        }) {
            awaitItem().eventSink(ImportActivityEvent.FilePicked("Ride.fit", bytes))
            val read = awaitUntil { it.details != null && !it.visibility.mustChoose }
            val details: ActivityDetailsFields = read.details!!
            assertEquals("With @bob.test on Wiggly Woods", details.description.text.toString())
            assertEquals(false, details.mentions.open, "nor does a list open over it")
            val written = typeMention(details.description, ", @car", "did:plc:carol") { it.details?.mentions }
            written.eventSink(ImportActivityEvent.Save(defaultTitle = "Ride"))
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals("With @bob.test on Wiggly Woods, @carol.test" to listOf("did:plc:carol"), saved())
        assertEquals(listOf(mapOf("q" to listOf("car"))), fixture.mentions.asked)
    }

    private val start = Instant.parse("2026-10-01T08:00:00Z")

    private val run =
        DecodedActivity(
            fileId = DecodedSource("activity", "garmin", "fenix7", start.toEpochMilliseconds()),
            sessions =
                listOf(
                    DecodedSummary(
                        "running",
                        null,
                        start.toEpochMilliseconds(),
                        1800.0,
                        1750.0,
                        5000.0,
                        30.0,
                        null,
                        4.0,
                        152,
                        171,
                        null,
                        null,
                        null,
                    ),
                ),
            laps = emptyList(),
            records =
                (0L..2L).map { i ->
                    DecodedSample(
                        (start + (i * 60).seconds).toEpochMilliseconds(),
                        47.6 + i * 0.001,
                        -122.3,
                        null,
                        150,
                        null,
                        null,
                        null,
                        null,
                        null,
                    )
                },
        )

    /** Just a FIT header: the reader picks the decoder by the ".FIT" signature at byte 8, and the fake decoder ignores the rest. */
    private val bytes = ByteString(14, 16, 0, 0, 0, 0, 0, 0, '.'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'T'.code.toByte())
}
