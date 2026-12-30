package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.test.CircuitReceiveTurbine
import com.slack.circuit.test.presenterTestOf
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.TextSource
import io.github.solcott.activitytracker.app.text.resolve
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.FigureEdit
import io.github.solcott.activitytracker.data.activity.FiguresChange
import io.github.solcott.activitytracker.data.activity.withFigures
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.activityType
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import java.io.File
import kotlin.math.roundToLong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone

/** The Pool strip (record/manual-entry), one test per scenario, over the entry form that holds it. */
@Suppress("TooManyFunctions") // One per scenario.
class PoolEditorTest {
    private data class Form(val fields: EntryFields, val editor: EntryEditor, val change: FiguresChange?) : CircuitUiState {
        val pool: PoolField
            get() = assertNotNull(fields.pool)
    }

    private val now = Instant.parse("2026-12-29T13:12:34Z")
    private val clock =
        object : Clock {
            override fun now() = now
        }
    private val poolSwim = ActivityType(Sport.SWIM, SubSport.POOL)
    private val kearns = VenueOption("at://did:plc:osm/app.activitytracker.feed.site/kearns", "Kearns Aquatic Center", poolLength = 5_000)
    private val dimple = VenueOption("at://did:plc:osm/app.activitytracker.feed.site/dimple", "Dimple Dell", poolLength = 2_500)

    private lateinit var scheduler: TestCoroutineScheduler
    private var last: Form? = null
    private val type = mutableStateOf(poolSwim)
    private val venue = mutableStateOf<VenueOption?>(null)

    private fun saved(pool: Int? = 2_286, lengths: Int? = 64, distance: Long? = 1_463, type: ActivityType = poolSwim) =
        ActivityRecord(
            sport = type.sport,
            subSport = type.subSport,
            startedAt = Instant.parse("2026-12-28T13:05:23Z"),
            elapsedTime = 1_950,
            movingTime = 1_950,
            distance = distance,
            poolLength = pool,
            lengthCount = lengths,
            utcOffset = -420,
            createdAt = Instant.parse("2026-12-28T14:00:00Z"),
        )

    private fun form(
        record: ActivityRecord? = null,
        units: UnitSystem = UnitSystem.Metric,
        venue: VenueOption? = null,
        swims: List<PoolSwim> = emptyList(),
        block: suspend CircuitReceiveTurbine<Form>.() -> Unit,
    ) = runTest {
        scheduler = testScheduler
        last = null
        this@PoolEditorTest.type.value = record?.activityType ?: poolSwim
        this@PoolEditorTest.venue.value = venue
        presenterTestOf({
            val editor = rememberEntryEditor(clock, TimeZone.of("America/Denver"), units)
            SideEffect { if (record != null && last == null) editor.seed(record, refill = false) }
            SuggestPool(editor, this@PoolEditorTest.venue.value, swims.toImmutableList())
            Form(editor.fields(this@PoolEditorTest.type.value), editor, editor.change)
        }) {
            block()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun CircuitReceiveTurbine<Form>.settled(): Form {
        Snapshot.sendApplyNotifications()
        scheduler.runCurrent()
        val next = runCatching { expectMostRecentItem() }.getOrNull() ?: last
        last = next
        return checkNotNull(next)
    }

    private fun CircuitReceiveTurbine<Form>.write(text: String, field: Form.() -> TextFieldState): Form {
        settled().field().setTextAndPlaceCursorAtEnd(text)
        return settled()
    }

    private fun CircuitReceiveTurbine<Form>.lengths(text: String) = write(text) { pool.lengths.text }

    private fun CircuitReceiveTurbine<Form>.other(text: String) = write(text) { pool.other.text }

    private fun CircuitReceiveTurbine<Form>.distance(text: String) = write(text) { fields.distance.text }

    private fun CircuitReceiveTurbine<Form>.after(event: PoolEvent): Form {
        settled().pool.eventSink(event)
        return settled()
    }

    private fun CircuitReceiveTurbine<Form>.pick(kind: PoolKind) = after(PoolEvent.PoolPicked(kind))

    private fun CircuitReceiveTurbine<Form>.at(option: VenueOption?): Form {
        settled()
        venue.value = option
        return settled()
    }

    private fun CircuitReceiveTurbine<Form>.sport(next: ActivityType): Form {
        settled()
        type.value = next
        return settled()
    }

    private fun Form.draft(): ActivityDraft =
        editor.applyTo(ActivityDraft(type = type.value, title = null, description = null, startedAt = now, elapsed = Duration.ZERO))

    private fun Form.savedPool() = draft().let { Triple(it.poolLengthCentimeters, it.lengthCount, it.distanceMeters?.roundToLong()) }

    @Test
    fun aCountedSwimInYards() = form {
        write("32") { fields.minutes }
        write("30") { fields.seconds }
        pick(PoolKind.Yards25)
        val swim = lengths("64")
        assertEquals("64 × 25 yd", PoolTexts.summary(swim.pool).english())
        assertEquals("64 × 25 yd = 1,600 yd (1.46 km)", PoolTexts.sum(swim.pool)?.english())
        assertEquals("1.46", EntryTexts.distanceValue(swim.fields).english())
        assertTrue(swim.fields.locksDistance)
        assertEquals(AppText.named("unit_pace_per_100m", AppText.written("2:13")), swim.fields.rate)
        assertEquals(Triple(2_286, 64, 1_463L), swim.savedPool())
        assertTrue(swim.fields.complete)
        swim.fields.eventSink(EntryEvent.UnitsChanged(UnitSystem.Imperial))
        val miles = settled()
        assertEquals("64 × 25 yd = 1,600 yd (0.91 mi)", PoolTexts.sum(miles.pool)?.english())
        assertEquals("0.91", EntryTexts.distanceValue(miles.fields).english())
        assertEquals(Triple(2_286, 64, 1_463L), miles.savedPool())
    }

    @Test
    fun aPoolAloneSavesNoDistance() = form {
        val swim = pick(PoolKind.Meters50)
        assertEquals("50 m pool", PoolTexts.summary(swim.pool).english())
        assertEquals(Triple(5_000, null, null), swim.savedPool())
        assertFalse(swim.fields.locksDistance)
        val cleared = after(PoolEvent.ClearPool)
        assertEquals("None", PoolTexts.summary(cleared.pool).english())
        assertEquals(Triple(null, null, null), cleared.savedPool())
    }

    @Test
    fun aDistanceAloneSavesNoPool() = form {
        val swim = distance("1.5")
        assertEquals(Triple(null, null, 1_500L), swim.savedPool())
        assertEquals("None", PoolTexts.summary(swim.pool).english())
    }

    @Test
    fun clearingTheLengthsBringsTheDistanceBack() = form {
        distance("1.5")
        pick(PoolKind.Meters25)
        val counted = lengths("40")
        assertEquals(1_000, counted.fields.distanceMeters)
        assertEquals("40 × 25 m = 1,000 m", PoolTexts.sum(counted.pool)?.english())
        val cleared = lengths("")
        assertEquals("1.5", cleared.fields.distance.text.text.toString())
        assertFalse(cleared.fields.locksDistance)
        assertEquals(1_500, cleared.fields.distanceMeters)
    }

    @Test
    fun aDistanceThatCannotBeSavedDoesNotHoldBackLengths() = form {
        write("30") { fields.minutes }
        assertFalse(distance("far").fields.complete)
        pick(PoolKind.Meters25)
        val swim = lengths("40")
        assertTrue(swim.fields.complete)
        assertEquals(1_000, swim.draft().distanceMeters?.roundToLong())
    }

    @Test
    fun otherSportsHaveNoStripAndSaveNothingOfIt() = form {
        distance("2")
        pick(PoolKind.Meters25)
        lengths("40")
        for (other in listOf(ActivityType(Sport.SWIM, SubSport.OPEN_WATER), ActivityType(Sport.RUN), ActivityType(Sport.WATER_FITNESS))) {
            val hidden = sport(other)
            assertNull(hidden.fields.pool)
            assertEquals(Triple(null, null, 2_000L), hidden.savedPool())
            assertFalse(hidden.fields.locksDistance)
        }
        assertEquals(Triple(2_500, 40, 1_000L), sport(ActivityType(Sport.SWIM)).savedPool())
    }

    @Test
    fun aHotelPoolIsTyped() = form {
        pick(PoolKind.Other)
        assertEquals("30 × 12.5 m = 375 m", other("12.5").let { PoolTexts.sum(lengths("30").pool) }?.english())
        assertEquals(Triple(1_250, 30, 375L), settled().savedPool())
        val yards = after(PoolEvent.OtherInYards(true))
        assertEquals("12.5", yards.pool.other.text.text.toString(), "the digits stay")
        assertEquals(1_143, yards.savedPool().first)
        assertEquals("30 × 12.5 yd", PoolTexts.summary(yards.pool).english())
    }

    @Test
    fun poolsAndLengthsHaveLimits() = form {
        write("30") { fields.minutes }
        pick(PoolKind.Other)
        for (refused in listOf("4.99", "100.01", "0", "-5", "33.333", "long")) {
            assertEquals(
                "Enter a length from 5 to 100 m, with up to two decimals",
                other(refused).pool.other.problem?.english(),
                refused,
            )
        }
        assertFalse(settled().fields.complete)
        for (taken in listOf("5", "100", "33.33", "12,5")) assertNull(other(taken).pool.other.problem, taken)
        after(PoolEvent.OtherInYards(true))
        for (refused in listOf("5.46", "109.37")) {
            assertEquals(
                "Enter a length from 5.47 to 109.36 yd, with up to two decimals",
                other(refused).pool.other.problem?.english(),
                refused,
            )
        }
        for (taken in listOf("5.47", "109.36")) assertNull(other(taken).pool.other.problem, taken)
        for (refused in listOf("0", "10001", "4.5", "-3", "many")) {
            assertEquals("Enter a whole number from 1 to 10,000", lengths(refused).pool.lengths.problem?.english(), refused)
        }
        assertFalse(settled().fields.complete)
        for (taken in listOf("1", "10000")) assertNull(lengths(taken).pool.lengths.problem, taken)
        assertTrue(settled().fields.complete)
    }

    @Test
    fun lengthsAskForAPool() = form {
        write("30") { fields.minutes }
        val swim = lengths("40")
        assertTrue(swim.pool.needsPool)
        assertFalse(swim.fields.complete)
        assertEquals("Check the pool", swim.fields.blocked?.english())
        assertFalse(swim.fields.locksDistance)
        assertTrue(pick(PoolKind.Other).pool.needsPool, "another pool with no length is none")
        assertTrue(pick(PoolKind.Meters25).fields.complete)
    }

    @Test
    fun everyCountReadsBackAsTyped() = form {
        pick(PoolKind.Yards25)
        for (count in 1..400) {
            val (pool, lengths, distance) = lengths("$count").savedPool()
            assertEquals(2_286, pool)
            assertEquals(count, lengths)
            assertEquals((count * 22.86).roundToLong(), distance)
            val back =
                PoolEditor(
                    textFieldStateOf(),
                    textFieldStateOf(),
                    PoolChoices(mutableStateOf(null), mutableStateOf(false), mutableStateOf(null)),
                )
            back.seed(saved(pool, lengths, distance), fill = true)
            assertEquals("$count × 25 yd", PoolTexts.summary(back.field(UnitSystem.Imperial)).english())
            assertFalse(back.changed)
        }
    }

    @Test
    fun aSavedSwimIsLeftAloneInAnyUnits() {
        // A distance another app rounded its own way, a pool of thirds, and one out of our limits.
        val swims = listOf(saved(), saved(distance = 1_500), saved(3_333, 30, 1_000), saved(200, 20_000, 40), saved(3_048, 10, 305))
        for (swim in swims) form(swim) {
            assertNull(settled().change)
            settled().fields.eventSink(EntryEvent.UnitsChanged(UnitSystem.Imperial))
            val shown = settled()
            assertNull(shown.change)
            assertFalse(shown.editor.poolChanged || shown.editor.figuresChanged)
            assertEquals(swim.distance, shown.fields.distanceMeters)
            assertTrue(shown.fields.complete)
        }
    }

    @Test
    fun correctedLengthsNameThePoolAlone() =
        form(saved()) {
            val swim = lengths("66")
            assertTrue(swim.editor.poolChanged)
            assertFalse(swim.editor.figuresChanged)
            assertEquals(FiguresChange(distance = FigureEdit(1_509), lengthCount = FigureEdit(66)), swim.change)
            assertNull(lengths("64").change)
        }

    @Test
    fun aCorrectedPoolKeepsTheLengths() =
        form(saved()) {
            val swim = pick(PoolKind.Meters25)
            assertEquals(FiguresChange(distance = FigureEdit(1_600), poolLength = FigureEdit(2_500)), swim.change)
            val after = saved().withFigures(swim.change)
            assertEquals(listOf(2_500L, 64L, 1_600L), listOf(after.poolLength?.toLong(), after.lengthCount?.toLong(), after.distance))
        }

    @Test
    fun aSavedSwimsLengthsAreClearedAndItsDistanceStays() =
        form(saved()) {
            val cleared = lengths("")
            assertEquals(FiguresChange(lengthCount = FigureEdit(null)), cleared.change)
            assertEquals("1.46", cleared.fields.distance.text.text.toString())
            val none = after(PoolEvent.ClearPool)
            assertEquals(FiguresChange(poolLength = FigureEdit(null), lengthCount = FigureEdit(null)), none.change)
            val typed = distance("2")
            assertTrue(typed.editor.figuresChanged && typed.editor.poolChanged)
            assertEquals(FigureEdit(2_000), typed.change?.distance)
        }

    @Test
    fun aSwimMadeAnotherSportKeepsItsStrip() =
        form(saved(type = ActivityType(Sport.WATER_FITNESS))) {
            assertEquals("64 × 25 yd", PoolTexts.summary(settled().pool).english())
            assertEquals(FigureEdit(null), lengths("").change?.lengthCount)
            assertNotNull(settled().fields.pool)
        }

    @Test
    fun entriesOfOtherSportsAndRecordingsHaveNone() {
        form(saved(null, null, type = ActivityType(Sport.RUN))) { assertNull(settled().fields.pool) }
        form(saved(null, null, type = ActivityType(Sport.SWIM, SubSport.OPEN_WATER))) { assertNull(settled().fields.pool) }
        form {
            settled().editor.seedRecording(saved(), setOf("calories"), refill = true)
            val recorded = settled()
            assertNull(recorded.fields.pool)
            assertFalse(recorded.fields.locksDistance || recorded.editor.poolChanged)
        }
    }

    @Test
    fun aCountStoredWithNoPoolIsLeftAlone() =
        form(saved(pool = null), swims = listOf(PoolSwim(2_500, null))) {
            val swim = settled()
            assertNull(swim.change)
            assertTrue(swim.fields.complete)
            assertFalse(swim.fields.locksDistance)
            assertEquals("64 lengths", PoolTexts.summary(swim.pool).english())
        }

    @Test
    fun thePoolStartsFromTheLastSwimThere() =
        form(venue = kearns, swims = listOf(PoolSwim(2_500, dimple.uri), PoolSwim(2_286, kearns.uri), PoolSwim(5_000, kearns.uri))) {
            val swim = settled()
            assertEquals(PoolKind.Yards25, swim.pool.kind)
            assertEquals("From your last swim at Kearns Aquatic Center", PoolTexts.source(swim.pool)?.english())
            assertEquals("None", PoolTexts.summary(swim.pool).english())
            assertEquals(Triple(null, null, null), swim.savedPool(), "nothing is stored while it's unused")
            assertNull(swim.fields.blocked.takeIf { it != EntryTexts.needsDuration })
            assertEquals(Triple(2_286, 64, 1_463L), lengths("64").savedPool())
        }

    @Test
    fun aNewVenueStartsFromItsOwnPool() =
        form(venue = dimple, swims = listOf(PoolSwim(5_000, kearns.uri))) {
            val swim = settled()
            assertEquals(PoolKind.Meters25, swim.pool.kind)
            assertEquals("The pool listed for Dimple Dell", PoolTexts.source(swim.pool)?.english())
        }

    @Test
    fun withNoVenueThePoolIsTheLastOne() {
        form(swims = listOf(PoolSwim(3_333, null))) {
            val swim = settled()
            assertEquals("From your last pool swim", PoolTexts.source(swim.pool)?.english())
            assertEquals(PoolKind.Other, swim.pool.kind)
            assertEquals("33.33", swim.pool.other.text.text.toString())
            assertNull(swim.savedPool().first)
            val typed = other("20")
            assertEquals("20 m pool", PoolTexts.summary(typed.pool).english(), "typing over it picks it")
            assertNull(PoolTexts.source(at(dimple).pool), "and a venue no longer changes it")
        }
        form { assertNull(settled().pool.kind, "no swims, nothing to start from") }
    }

    @Test
    fun theSuggestionFollowsTheVenueUntilItIsUsed() =
        form(swims = listOf(PoolSwim(2_500, null))) {
            assertEquals(PoolKind.Meters50, at(kearns).pool.kind)
            assertEquals(PoolKind.Meters25, at(null).pool.kind)
            lengths("40")
            val later = at(kearns)
            assertEquals(PoolKind.Meters25, later.pool.kind)
            assertEquals(1_000, later.fields.distanceMeters)
            assertEquals("From your last pool swim", PoolTexts.source(later.pool)?.english())
            assertEquals(PoolKind.Meters50, lengths("").pool.kind, "with the lengths gone it follows again")
            pick(PoolKind.Yards25)
            assertEquals(PoolKind.Yards25, at(dimple).pool.kind)
        }
}

private fun AppText.english(): String = resolve(PoolStrings)

/** The shared strings as `strings.xml` holds them, standing in for a UI's resolver. */
private object PoolStrings : TextSource {
    private val xml by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, STRINGS) }.first { it.exists() }.readText()
    }

    override fun string(name: String, args: List<String>): String? =
        Regex("""<string name="$name">(.*?)</string>""").find(xml)?.let { format(it.groupValues[1], args) }

    override fun plural(name: String, quantity: Int, args: List<String>): String? {
        val items =
            Regex("""<plurals name="$name">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL).find(xml)?.groupValues?.get(1) ?: return null
        val form = if (quantity == 1) "one" else "other"
        return Regex("""<item quantity="$form">(.*?)</item>""").find(items)?.let { format(it.groupValues[1], args) }
    }

    private fun format(text: String, args: List<String>) =
        args.foldIndexed(text) { i, so, arg -> so.replace("%${i + 1}\$s", arg).replace("%${i + 1}\$d", arg) }

    override fun zone(zoneId: String, epochSeconds: Long, long: Boolean): String = zoneId

    override fun time(epochSeconds: Long, utcOffsetMinutes: Int?): String = ""

    private const val STRINGS = "ui/resources/src/commonMain/composeResources/values/strings.xml"
}
