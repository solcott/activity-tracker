package io.github.solcott.activitytracker.appview.preview

import io.github.solcott.activitytracker.location.GeoPoint
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import java.util.Locale
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Preview images (feed/link-previews) against golden PNGs in `src/test/resources/preview/golden`, compared with a small tolerance since
 * font rasterising differs a little between platforms. `UPDATE_PREVIEW_GOLDENS=true` rewrites them after an intended change: look at each
 * before committing it.
 */
class PreviewCardsTest {
    private val cards = PreviewCards()

    /** A loop of [points] around a centre, [radiusM] across, starting at [from] of a turn and running [turns] of one. */
    private fun loop(radiusM: Double, from: Double = 0.0, turns: Double = 1.0, points: Int = 240): List<GeoPoint> {
        val lat0 = 46.55
        val lng0 = 7.98
        val perDegLat = 111_320.0
        val perDegLng = perDegLat * cos(Math.toRadians(lat0))
        return (0..points).map { i ->
            val a = 2 * Math.PI * (from + turns * i / points)
            val wobble = 1 + 0.18 * sin(5 * a) + 0.07 * cos(11 * a)
            GeoPoint(lat0 + radiusM * wobble * sin(a) / perDegLat, lng0 + radiusM * 1.4 * wobble * cos(a) / perDegLng)
        }
    }

    private val ride =
        PreviewCard.Route(
            title = "Dawn loop over the Grosse Scheidegg and back by the lake",
            byline = "Alice · Ride",
            stats = listOf(CardStat("42.2 km", "Distance"), CardStat("1:23:45", "Time"), CardStat("612 m", "Elevation gain")),
            lines = listOf(loop(6_000.0)),
            icon = "directions_bike",
        )

    /** The run's served line: its hidden first and last tenths already cut, as the polyline is served, and a gap where it lost position. */
    private val run =
        PreviewCard.Route(
            title = "Tempo",
            byline = "Bob · Run",
            stats = listOf(CardStat("10 km", "Distance"), CardStat("47:12", "Time")),
            lines = listOf(loop(1_500.0, from = 0.1, turns = 0.35), loop(1_500.0, from = 0.5, turns = 0.4)),
            icon = "directions_run",
        )

    private val strength =
        PreviewCard.Route(
            title = "Strength",
            byline = "Cleo · Strength",
            stats = listOf(CardStat("52:00", "Time")),
            lines = emptyList(),
            icon = "fitness_center",
        )

    /** A trail's card: its pieces as served, its length and its segment count (segments/signed-out-segment-pages). */
    private val trail =
        PreviewCard.Route(
            title = "Ann's",
            byline = "Hike trail",
            stats = listOf(CardStat("6.2 km", "Distance"), CardStat("4", "Segments")),
            lines = listOf(loop(1_200.0, from = 0.0, turns = 0.45), loop(1_200.0, from = 0.5, turns = 0.3)),
            icon = "hiking",
        )

    private fun avatar(): BufferedImage =
        BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB).apply {
            val g = createGraphics()
            g.color = Color(0x2E, 0x7D, 0x32)
            g.fillRect(0, 0, 400, 300)
            g.color = Color(0xFF, 0xD5, 0x4F)
            g.fillOval(140, 90, 120, 120)
            g.dispose()
        }

    @Test fun aRide() = golden("ride", ride)

    @Test fun aRunWithHiddenEndsAndAGap() = golden("run", run)

    @Test fun aTrailsRouteCard() = golden("trail", trail)

    @Test fun aStrengthSessionDrawsItsIcon() = golden("strength", strength)

    @Test fun aProfileWithAnAvatar() = golden("profile", PreviewCard.Profile("Alice Example", "@alice.test", avatar()))

    @Test fun aProfileWithoutOneDrawsTheInitial() = golden("profile-initial", PreviewCard.Profile("élodie", "@elodie.test", null))

    @Test fun theSite() = golden("site", PreviewCard.Site)

    @Test
    fun theHiddenPartIsNotDrawn() {
        // The card draws the served line and nothing else: the same stretches with the hidden ends put back draw a different card.
        val served = cards.draw(run)
        val unhidden = cards.draw(run.copy(lines = listOf(loop(1_500.0, from = 0.0, turns = 0.45), loop(1_500.0, from = 0.5, turns = 0.5))))
        assertTrue(differing(served, unhidden) > 0.001)
    }

    @Test
    fun aPngIsTheCardsSize() {
        val image = ImageIO.read(cards.png(PreviewCard.Site).inputStream())
        assertEquals(PreviewImage.CARD_WIDTH to PreviewImage.CARD_HEIGHT, image.width to image.height)
    }

    private fun golden(name: String, card: PreviewCard) {
        val drawn = cards.draw(card)
        val file = File("src/test/resources/preview/golden/$name.png")
        if (System.getenv("UPDATE_PREVIEW_GOLDENS") == "true") {
            file.parentFile.mkdirs()
            ImageIO.write(drawn, "png", file)
            return
        }
        val expected = checkNotNull(javaClass.getResourceAsStream("/preview/golden/$name.png")) { "no golden for $name" }.use(ImageIO::read)
        val share = differing(expected, drawn)
        assertTrue(share < TOLERANCE, "$name differs from its golden in ${"%.2f".format(Locale.ROOT, share * 100)}% of pixels")
    }

    /** The share of pixels whose colour differs by more than a little in any channel. */
    private fun differing(a: BufferedImage, b: BufferedImage): Double {
        assertEquals(a.width to a.height, b.width to b.height)
        var count = 0
        for (y in 0 until a.height) for (x in 0 until a.width) {
            val p = a.getRGB(x, y)
            val q = b.getRGB(x, y)
            if ((0..16 step 8).any { abs((p shr it and 0xFF) - (q shr it and 0xFF)) > CHANNEL }) count++
        }
        return count.toDouble() / (a.width * a.height)
    }

    private companion object {
        const val CHANNEL = 40
        const val TOLERANCE = 0.01
    }
}
