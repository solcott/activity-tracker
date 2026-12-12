package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.TextSource
import io.github.solcott.activitytracker.app.text.resolve
import io.github.solcott.activitytracker.data.units.UnitSystem
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What the recording pill says (ui/app-shell), read in English from `strings.xml` as a UI resolves it. */
class RecordingPillTextsTest {
    private fun AppText.read(): String = resolve(EnglishStrings)

    private val run = RecordingPill(elapsedSeconds = 24 * 60 + 31, distanceMeters = 5_150.0, sport = "run", paused = false)

    @Test
    fun thePillShowsTheTimeTheDistanceAndTheSport() {
        assertEquals("24:31", RecordingPillTexts.time(run).read())
        assertEquals("3.20 mi", RecordingPillTexts.distance(run, UnitSystem.Imperial).read())
        assertEquals("5.15 km", RecordingPillTexts.distance(run, UnitSystem.Metric).read())
        assertEquals("Run", RecordingPillTexts.sport(run)?.read())
        assertEquals("1:05:12", RecordingPillTexts.time(run.copy(elapsedSeconds = 3_912)).read())
        assertNull(RecordingPillTexts.sport(run.copy(sport = null)))
    }

    @Test
    fun itsButtonPausesOrResumes() {
        assertEquals("Pause", RecordingPillTexts.action(run).read())
        assertEquals("Resume", RecordingPillTexts.action(run.copy(paused = true)).read())
    }

    @Test
    fun aScreenReaderReadsTheSportTheTimeAndTheDistance() {
        assertEquals("Recording Run, 24 minutes 31 seconds, 3.2 miles", RecordingPillTexts.spoken(run, UnitSystem.Imperial).read())
        assertEquals(
            "Recording activity, paused, 1 hour 1 second, 1 kilometer",
            RecordingPillTexts.spoken(RecordingPill(3_601, 1_000.0, null, paused = true), UnitSystem.Metric).read(),
        )
        assertEquals(
            "Recording Run, 0 minutes, 0 miles",
            RecordingPillTexts.spoken(RecordingPill(0, 0.0, "run", false), UnitSystem.Imperial).read(),
        )
    }
}

/** The shared strings as `strings.xml` holds them, plurals by English's one and other, standing in for a UI's resolver. */
private object EnglishStrings : TextSource {
    private val xml: String by lazy {
        var dir: File? = File("").absoluteFile
        while (dir != null && !File(dir, STRINGS).exists()) dir = dir.parentFile
        File(requireNotNull(dir) { "no $STRINGS above the working directory" }, STRINGS).readText()
    }
    private val strings by lazy {
        Regex("""<string name="([^"]+)">(.*?)</string>""").findAll(xml).associate { it.groupValues[1] to unescape(it.groupValues[2]) }
    }
    private val plurals by lazy {
        Regex("""<plurals name="([^"]+)">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL).findAll(xml).associate { match ->
            match.groupValues[1] to
                Regex("""<item quantity="(\w+)">(.*?)</item>""").findAll(match.groupValues[2]).associate {
                    it.groupValues[1] to unescape(it.groupValues[2])
                }
        }
    }

    private fun unescape(text: String) = text.replace("\\'", "'").replace("&amp;", "&")

    private fun format(format: String, args: List<String>) =
        args.foldIndexed(format) { i, text, arg -> text.replace("%${i + 1}\$s", arg).replace("%${i + 1}\$d", arg) }

    override fun string(name: String, args: List<String>): String? = strings[name]?.let { format(it, args) }

    override fun plural(name: String, quantity: Int, args: List<String>): String? =
        plurals[name]?.let { items -> items[if (quantity == 1) "one" else "other"] ?: items["other"] }?.let { format(it, args) }

    override fun zone(zoneId: String, epochSeconds: Long, long: Boolean): String = zoneId

    override fun time(epochSeconds: Long, utcOffsetMinutes: Int?): String = ""

    private const val STRINGS = "ui/resources/src/commonMain/composeResources/values/strings.xml"
}
