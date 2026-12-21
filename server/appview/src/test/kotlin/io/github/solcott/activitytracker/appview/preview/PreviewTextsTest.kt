package io.github.solcott.activitytracker.appview.preview

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PreviewTextsTest {
    @Test
    fun `an activity names the athlete, its type and its figures`() {
        val text =
            PreviewTexts.activity(
                name = "Alice Rivera",
                type = "Run",
                title = "Morning run on Lone Peak",
                distanceMeters = 12_400,
                seconds = 3735,
                date = LocalDate.of(2026, 12, 20),
            )
        assertEquals("Morning run on Lone Peak", text.title)
        assertEquals("Alice Rivera's run · 12.4 km · 1:02:15 · 20 Dec 2026", text.description)
        assertEquals("Morning run on Lone Peak: Alice Rivera's run · 12.4 km · 1:02:15 · 20 Dec 2026", text.imageAlt)
    }

    @Test
    fun `an untitled activity is titled by its type`() {
        val text = PreviewTexts.activity("Bob", "Mountain Bike Ride", null, 30_000, 5400, null)
        assertEquals("Mountain Bike Ride", text.title)
        assertEquals("Bob's mountain bike ride · 30 km · 1:30:00", text.description)
    }

    @Test
    fun `a strength session has no distance`() {
        val text = PreviewTexts.activity("Bob", "Strength Training", "Legs", null, 2700, LocalDate.of(2026, 1, 5))
        assertEquals("Bob's strength training · 45:00 · 5 Jan 2026", text.description)
    }

    @Test
    fun `a photo is described by its own words`() {
        assertEquals(
            "Summit ridge",
            PreviewTexts.activity("A", "Hike", "Up", null, 60, null, photo = true, photoAlt = "Summit ridge").imageAlt,
        )
        assertEquals("Photo from Up", PreviewTexts.activity("A", "Hike", "Up", null, 60, null, photo = true).imageAlt)
    }

    @Test
    fun `figures are metric`() {
        assertEquals("10 km", PreviewTexts.distance(10_000))
        assertEquals("0.8 km", PreviewTexts.distance(800))
        assertEquals("1,204.5 km", PreviewTexts.distance(1_204_500))
        assertEquals("1,204 m", PreviewTexts.elevation(1204))
        assertEquals("4:05", PreviewTexts.duration(245))
    }

    @Test
    fun `a post`() {
        val text = PreviewTexts.post("Alice Rivera", "New name for the climb?")
        assertEquals("Alice Rivera on Activity Tracker", text.title)
        assertEquals("New name for the climb?", text.description)
    }

    @Test
    fun `a profile with and without a bio or name`() {
        val withBio = PreviewTexts.profile("Alice Rivera", "alice.test", "Trail runner.")
        assertEquals("Alice Rivera (@alice.test)", withBio.title)
        assertEquals("Trail runner.", withBio.description)
        val bare = PreviewTexts.profile(null, "bob.test", " ")
        assertEquals("@bob.test", bare.title)
        assertEquals("bob.test's activities on Activity Tracker", bare.description)
        assertEquals("Alice Rivera's activities on Activity Tracker", PreviewTexts.profile("Alice Rivera", "alice.test", null).description)
    }

    @Test
    fun `a segment`() {
        val text = PreviewTexts.segment("Lone Peak climb", "Ride", 4_300, 612)
        assertEquals("Lone Peak climb", text.title)
        assertEquals("Ride segment · 4.3 km · 612 m gain", text.description)
    }

    @Test
    fun `a trail`() {
        val text = PreviewTexts.trail("Ann's", "Trail", "Hike", 6_200, 4)
        assertEquals("Ann's", text.title)
        assertEquals("Hike trail · 6.2 km · 4 segments", text.description)
        assertEquals("Route of Ann's: Hike trail · 6.2 km · 4 segments", text.imageAlt)
        assertEquals("Road · 1 segment", PreviewTexts.trail("Old Mill", "Road", null, 0, 1).description, "no sport, no length")
        assertEquals("Paddle river · 3 km", PreviewTexts.trail("Lower Gorge", "River", "Paddle", 3_000, 0).description)
        assertEquals("Trail", PreviewTexts.pathKind("bridleway"), "an unknown kind reads as a trail")
    }

    @Test
    fun `long text is cut at a word with an ellipsis`() {
        val long = (1..80).joinToString(" ") { "word$it" }
        val cut = PreviewTexts.cut(long)
        assertTrue(cut.length <= PreviewTexts.MAX_DESCRIPTION, cut)
        assertTrue(cut.endsWith("…"))
        assertTrue(long.startsWith(cut.removeSuffix("…")))
        assertFalse(cut.removeSuffix("…").endsWith(" "))
        assertEquals("one line two", PreviewTexts.cut("one\nline   two"))
    }

    @Test
    fun `markup is left as text for the page to escape`() {
        val text = PreviewTexts.post("<b>Eve</b>", "say \"hi\" & <script>")
        assertEquals("say \"hi\" & <script>", text.description)
        val html = PreviewPage.escape(text.title + text.description)
        assertFalse(html.contains('<') || html.contains('"'), html)
    }

    @Test
    fun `sport names follow the app's strings`() {
        val names =
            SportNames(
                SportNames.parse(
                    """
                    <resources>
                      <string name="sport_ride">Ride</string>
                      <string name="sub_sport_ride_mountain">Mountain Bike Ride</string>
                      <string name="segment_sport_run">Run</string>
                      <string name="other">x</string>
                    </resources>
                    """
                        .trimIndent()
                        .byteInputStream(),
                ),
            )
        assertEquals("Mountain Bike Ride", names.activityType("ride", "mountain"))
        assertEquals("Ride", names.activityType("ride", "gravel"))
        assertEquals("Kitesurf", names.activityType("kitesurf", null))
        assertEquals("Run", names.segmentSport("run"))
        assertEquals("Ride", SportNames.bundled.activityType("ride", null))
    }
}
