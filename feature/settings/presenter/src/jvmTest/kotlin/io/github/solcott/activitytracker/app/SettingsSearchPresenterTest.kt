package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.settings.ActivityDefaultsPresenter
import io.github.solcott.activitytracker.app.settings.ActivityDefaultsScreen
import io.github.solcott.activitytracker.app.settings.PrivacyZonesScreen
import io.github.solcott.activitytracker.app.settings.SettingsEvent
import io.github.solcott.activitytracker.app.settings.SettingsIndex
import io.github.solcott.activitytracker.app.settings.SettingsIndex.Keys
import io.github.solcott.activitytracker.app.settings.SettingsMatch
import io.github.solcott.activitytracker.app.settings.SettingsPresenter
import io.github.solcott.activitytracker.app.settings.SettingsScreen
import io.github.solcott.activitytracker.app.settings.SettingsState
import io.github.solcott.activitytracker.app.settings.TrainingZonesScreen
import io.github.solcott.activitytracker.app.text.TextSource
import io.github.solcott.activitytracker.app.text.resolve
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.sensors.PairedSensors
import io.github.solcott.activitytracker.sensors.SensorHub
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** Settings' search (ui/settings-search): what it finds, how matches group, and changing a match in place as its page does. */
class SettingsSearchPresenterTest {
    private val fixture = SessionTestFixture()

    private suspend fun SessionTestFixture.settings(
        navigator: FakeNavigator = FakeNavigator(SettingsScreen),
        sensorHub: SensorHub = SettingsSensorHub(isSupported = false),
        pairedSensors: PairedSensors = SettingsPairedSensors(),
        block: suspend app.cash.turbine.ReceiveTurbine<SettingsState>.(SessionTestFixture.Repos) -> Unit,
    ) {
        val repos = repos()
        val moderation = moderation()
        presenterTestOf({
            SettingsPresenter(
                navigator,
                repos.clients,
                repos.sources(),
                moderation,
                repos.profiles,
                repos.clubPrefs,
                repos.aiPreferences,
                sensorHub,
                pairedSensors,
            )
        }) {
            val first = awaitItem()
            this@SettingsSearchPresenterTest.first = first
            field = first.search
            first.eventSink(SettingsEvent.SearchWords(englishWords))
            block(repos)
        }
    }

    /** The first state, for a test that asserts before anything has changed it. */
    private var first: SettingsState? = null

    /** Search settings, kept from the first state: the presenter owns one field for its life. */
    private var field: io.github.solcott.activitytracker.textfield.TextFieldState? = null

    private suspend fun app.cash.turbine.ReceiveTurbine<SettingsState>.search(query: String): SettingsState {
        requireNotNull(field).setTextAndPlaceCursorAtEnd(query)
        return awaitUntil { it.results != null && it.search.text.toString() == query }
    }

    private fun SettingsState.match(key: String): SettingsMatch? = results.orEmpty().flatMap { it.matches }.firstOrNull { it.key == key }

    @Test
    fun bluetoothFindsSensorsOnlyOnAPhone() = runTest {
        fixture.settings(sensorHub = SettingsSensorHub(isSupported = true)) { _ ->
            search("bluetooth")
            assertNotNull(awaitUntil { it.match(Keys.SENSORS) != null }.match(Keys.SENSORS))
            cancelAndIgnoreRemainingEvents()
        }
        fixture.settings { _ ->
            assertNull(search("bluetooth").match(Keys.SENSORS))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun heartFindsHeartRateAndTheHeartRateZones() = runTest {
        fixture.settings { _ ->
            search("heart")
            val found = awaitUntil { it.match(Keys.category(DetailCategory.HEART_RATE)) != null }
            val groups = found.results!!.map { it.title.toString() }
            assertTrue(groups.first().contains("settings_activity_defaults"), "Activity defaults comes first: $groups")
            assertTrue(groups.any { it.contains("settings_zones") }, "Training zones has its own group: $groups")
            assertNotNull(found.match(Keys.HEART_RATE_ZONES))
            assertNotNull(found.match(Keys.THRESHOLD_HISTORY), "found by the max heart rate it holds")
            assertNull(found.match(Keys.category(DetailCategory.POWER)))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun mentionFindsWhoCanMentionYouAndChangesItInPlace() = runTest {
        fixture.settings { _ ->
            search("mention")
            val found = awaitUntil { it.match(Keys.MENTIONS) != null }
            found.eventSink(SettingsEvent.Choose(Keys.MENTIONS, MentionPolicy.FOLLOWERS))
            val changed = awaitUntil { (it.match(Keys.MENTIONS) as? SettingsMatch.Choice)?.selected == MentionPolicy.FOLLOWERS }
            assertEquals(MentionPolicy.FOLLOWERS, changed.mentions?.selected, "the list's row shows the same choice")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun zonesFindsBothZonePagesEachOpeningItsPage() = runTest {
        val navigator = FakeNavigator(SettingsScreen)
        fixture.settings(navigator) { _ ->
            val found = search("zones")
            val privacy = assertNotNull(found.match(Keys.PRIVACY_ZONES))
            assertNotNull(found.match(Keys.TRAINING_ZONES))
            found.eventSink(SettingsEvent.OpenMatch(privacy.key))
            assertEquals(PrivacyZonesScreen, navigator.awaitNextScreen())
            found.eventSink(SettingsEvent.OpenMatch(Keys.HEART_RATE_ZONES))
            assertEquals(TrainingZonesScreen, navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun nothingTypedShowsTheListAndNothingMatchesIsEmpty() = runTest {
        fixture.settings { _ ->
            testScheduler.runCurrent()
            // Setting the search words may emit nothing new, so the first state stands when no later one came.
            assertNull(mostRecentItemOr(requireNotNull(first)).results, "the list shows")
            val none = search("xyz")
            assertTrue(none.results!!.isEmpty())
            none.eventSink(SettingsEvent.ClearSearch)
            // Clearing empties the text a frame before the results follow, so wait for the list itself.
            val cleared = awaitUntil { it.search.text.isEmpty() && it.results == null }
            assertTrue(cleared.search.text.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun heartRateChangedFromTheResultsIsSavedAsOnItsPage() = runTest {
        fixture.settings { repos ->
            search("heart")
            val heart = awaitUntil { it.match(Keys.category(DetailCategory.HEART_RATE)) != null }
            heart.eventSink(SettingsEvent.Choose(Keys.category(DetailCategory.HEART_RATE), Visibility.SELF))
            val saved = awaitUntil {
                (it.match(Keys.category(DetailCategory.HEART_RATE)) as? SettingsMatch.Choice)?.selected == Visibility.SELF &&
                    (it.match(Keys.category(DetailCategory.HEART_RATE)) as SettingsMatch.Choice).enabled
            }
            assertNull(saved.error)
            cancelAndIgnoreRemainingEvents()
            // Activity defaults shows it too.
            presenterTestOf({
                ActivityDefaultsPresenter(
                    FakeNavigator(ActivityDefaultsScreen),
                    repos.defaults,
                    repos.sharePrefs,
                    repos.activities,
                    repos.photoReminder,
                )
            }) {
                val page = awaitUntil { it.defaults != null }
                assertEquals(Visibility.SELF, page.defaults!!.categories.first { it.category == DetailCategory.HEART_RATE }.visibility)
                cancelAndIgnoreRemainingEvents()
            }
        }
    }

    @Test
    fun aCategoryInTheResultsIsCappedByNewActivities() = runTest {
        fixture.activityDefaults = """{"visibility":"followers"}"""
        fixture.settings { _ ->
            search("start")
            val start = awaitUntil { it.match(Keys.category(DetailCategory.START_TIME)) != null }
            val choice = start.match(Keys.category(DetailCategory.START_TIME)) as SettingsMatch.Choice
            val public = choice.options.first { it.key == Visibility.PUBLIC }
            assertNotNull(public.unavailable, "Public is shown unavailable, with why")
            assertTrue(choice.options.filter { it.key != Visibility.PUBLIC }.all { it.unavailable == null })
            // Choosing it anyway changes nothing.
            start.eventSink(SettingsEvent.Choose(choice.key, Visibility.PUBLIC))
            testScheduler.runCurrent()
            assertEquals(null, fixture.spacePuts.firstOrNull { (_, record) -> "details" in record })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aChangeFromTheResultsOfflineShowsAtOnceAndIsSentLater() = runTest {
        fixture.settings { repos ->
            search("heart")
            val heart = awaitUntil { it.match(Keys.category(DetailCategory.HEART_RATE)) != null }
            fixture.offline = true
            heart.eventSink(SettingsEvent.Choose(Keys.category(DetailCategory.HEART_RATE), Visibility.SELF))
            val shown = awaitUntil {
                (it.match(Keys.category(DetailCategory.HEART_RATE)) as? SettingsMatch.Choice)?.let { c ->
                    c.enabled && c.selected == Visibility.SELF
                } == true
            }
            assertNull(shown.error)
            fixture.offline = false
            assertEquals(0, repos.activities.sync())
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(fixture.spacePuts.any { (_, record) -> record["\$type"]?.toString()?.contains(Nsid.ACTOR_ACTIVITY_DEFAULTS) == true })
    }

    @Test
    fun aSecondChoiceWhileTheFirstIsQueuedIsDropped() = runTest {
        fixture.settings { repos ->
            search("heart")
            val heart = awaitUntil { it.match(Keys.category(DetailCategory.HEART_RATE)) != null }
            // Both from the same state, as a double tap sends them: the second arrives while the first is being queued.
            heart.eventSink(SettingsEvent.Choose(Keys.category(DetailCategory.HEART_RATE), Visibility.SELF))
            heart.eventSink(SettingsEvent.Choose(Keys.category(DetailCategory.HEART_RATE), Visibility.FOLLOWERS))
            awaitUntil {
                (it.match(Keys.category(DetailCategory.HEART_RATE)) as? SettingsMatch.Choice)?.let { c ->
                    c.enabled && c.selected == Visibility.SELF
                } == true
            }
            assertEquals(0, repos.activities.sync())
            cancelAndIgnoreRemainingEvents()
        }
        val defaults =
            fixture.spacePuts.filter { (_, record) -> record["\$type"]?.toString()?.contains(Nsid.ACTOR_ACTIVITY_DEFAULTS) == true }
        assertEquals(1, defaults.size, "only the first choice is saved")
    }

    @Test
    fun aSessionThatCantChooseShowsItsNoteAndCantChange() = runTest {
        fixture.scope = "atproto transition:generic"
        fixture.settings { _ ->
            search("heart")
            val heart = awaitUntil { it.match(Keys.category(DetailCategory.HEART_RATE)) != null }
            val choice = heart.match(Keys.category(DetailCategory.HEART_RATE)) as SettingsMatch.Choice
            assertFalse(choice.enabled)
            assertNotNull(choice.note, "the sign-in-again note")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSwitchChangedFromTheResultsIsSaved() = runTest {
        fixture.segmentPrefs =
            """{"${'$'}type":"app.activitytracker.actor.segmentPrefs","matching":false,"updatedAt":"2026-10-15T12:00:00Z"}"""
        fixture.settings { repos ->
            search("segments")
            val off = awaitUntil { it.match(Keys.MATCHING) != null }
            assertEquals(false, (off.match(Keys.MATCHING) as SettingsMatch.Toggle).checked)
            off.eventSink(SettingsEvent.Toggle(Keys.MATCHING, true))
            awaitUntil { (it.match(Keys.MATCHING) as? SettingsMatch.Toggle)?.checked == true }
            assertEquals(0, repos.activities.sync())
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(fixture.segmentPrefs.orEmpty().contains("\"matching\":true"))
    }

    @Test
    fun anEmptyQueryReadsNothingExtra() = runTest {
        fixture.settings { repos ->
            testScheduler.runCurrent()
            assertNull(repos.groupPrefs.current.value, "grouping isn't read for the list")
            search("group")
            awaitUntil { it.match(Keys.GROUPS) != null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    private companion object {
        /** The index's words as an English UI shows them. */
        val englishWords: List<String> by lazy { SettingsIndex.searchTexts().map { it.resolve(EnglishStrings) } }
    }

    @Test
    fun blueskyFindsTheSignInSearchSwitchWhichTurnsItOnForThisDevice() = runTest {
        fixture.settings { repos ->
            val found = search("bluesky")
            val toggle = awaitUntil { it.match(Keys.BLUESKY_SEARCH) != null }.match(Keys.BLUESKY_SEARCH) as SettingsMatch.Toggle
            assertFalse(toggle.checked)
            found.eventSink(SettingsEvent.Toggle(Keys.BLUESKY_SEARCH, true))
            awaitUntil { (it.match(Keys.BLUESKY_SEARCH) as? SettingsMatch.Toggle)?.checked == true }
            assertTrue(repos.blueskySearch.isEnabled())
            cancelAndIgnoreRemainingEvents()
        }
    }
}

/** The shared strings as `strings.xml` holds them, standing in for a UI's resolver. */
private object EnglishStrings : TextSource {
    private val strings: Map<String, String> by lazy {
        var dir: File? = File("").absoluteFile
        while (dir != null && !File(dir, STRINGS).exists()) dir = dir.parentFile
        val xml = File(requireNotNull(dir) { "no $STRINGS above the working directory" }, STRINGS).readText()
        Regex("""<string name="([^"]+)">(.*?)</string>""").findAll(xml).associate { it.groupValues[1] to it.groupValues[2] }
    }

    override fun string(name: String, args: List<String>): String? =
        strings[name]?.let { format -> args.foldIndexed(format) { i, text, arg -> text.replace("%${i + 1}\$s", arg) } }

    override fun plural(name: String, quantity: Int, args: List<String>): String? = null

    override fun zone(zoneId: String, epochSeconds: Long, long: Boolean): String = zoneId

    override fun time(epochSeconds: Long, utcOffsetMinutes: Int?): String = ""

    private const val STRINGS = "ui/resources/src/commonMain/composeResources/values/strings.xml"
}
