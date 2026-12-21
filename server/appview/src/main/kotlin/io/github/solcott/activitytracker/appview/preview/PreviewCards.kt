package io.github.solcott.activitytracker.appview.preview

import com.github.weisj.jsvg.parser.LoaderContext
import com.github.weisj.jsvg.parser.SVGLoader
import io.github.solcott.activitytracker.data.layout.ShellPalette
import io.github.solcott.activitytracker.data.layout.SkyRanges
import io.github.solcott.activitytracker.location.GeoPoint
import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.geom.AffineTransform
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.simplify.DouglasPeuckerSimplifier
import org.w3c.dom.Element

/** A figure on a card: its value over its label. */
internal data class CardStat(val value: String, val label: String)

/** What a preview image shows (feed/link-previews). */
internal sealed interface PreviewCard {
    /**
     * An activity or a segment: [title], [byline] (the name and sport), up to three [stats], and the served [lines] (already trimmed by the
     * athlete's privacy zones and hidden ends, broken at their gaps), or the sport's [icon] when there's no line to draw.
     */
    data class Route(val title: String, val byline: String, val stats: List<CardStat>, val lines: List<List<GeoPoint>>, val icon: String) :
        PreviewCard

    /** A profile: the avatar in a ringed circle, or the name's initial, beside the name and handle. */
    data class Profile(val name: String, val handle: String, val avatar: BufferedImage?) : PreviewCard

    /** The site's own image, for every page that isn't previewed. */
    data object Site : PreviewCard
}

/**
 * Draws preview images with Java2D, headless, at [PreviewImage.CARD_WIDTH] by [PreviewImage.CARD_HEIGHT]: the web shell's sky and ranges
 * (`SkyRanges`, `ShellPalette`, the same numbers the web shell draws from), the wordmark, the text in Inter and the route or icon.
 */
@Suppress("TooManyFunctions") // One per part of a card: sky, wordmark, text, figures, route, icon, avatar.
internal class PreviewCards(private val resources: (String) -> InputStream? = { PreviewCards::class.java.getResourceAsStream("/$it") }) {
    private val regular = font("inter_regular.ttf")
    private val medium = font("inter_medium.ttf")
    private val semibold = font("inter_semibold.ttf")
    private val icons = ConcurrentHashMap<String, Shape>()

    /** [card] as a PNG. */
    fun png(card: PreviewCard): ByteArray {
        val image = draw(card)
        return ByteArrayOutputStream().use { out ->
            ImageIO.write(image, "png", out)
            out.toByteArray()
        }
    }

    /** [card] drawn. */
    fun draw(card: PreviewCard): BufferedImage {
        val image = BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            ground(g)
            wordmark(g)
            when (card) {
                is PreviewCard.Route -> route(g, card)
                is PreviewCard.Profile -> profile(g, card)
                PreviewCard.Site -> site(g)
            }
        } finally {
            g.dispose()
        }
        return image
    }

    private fun ground(g: Graphics2D) {
        g.color = Color(ShellPalette.Light.selected.toInt(), true)
        g.fillRect(0, 0, WIDTH, HEIGHT)
        g.color = Color(SkyRanges.FAR_LIGHT.toInt(), true)
        g.fill(range(SkyRanges.FAR))
        g.color = Color(ShellPalette.Light.nearRange.toInt(), true)
        g.fill(range(SkyRanges.NEAR))
    }

    /** One range across the card's foot, at the web shell's scale and centred, its peaks eased as the shell eases them. */
    private fun range(xy: List<Float>): Shape {
        val left = (WIDTH - SkyRanges.SPAN) / 2
        val p = xy.chunked(2) { (x, y) -> (left + x).toDouble() to (RANGE_TOP + y * RANGE_HEIGHT).toDouble() }
        val ease = SkyRanges.EASE.toDouble()
        return Path2D.Double().apply {
            moveTo(min(0.0, p.first().first), HEIGHT.toDouble())
            lineTo(min(0.0, p.first().first), p.first().second)
            lineTo(p.first().first, p.first().second)
            for (i in 1 until p.lastIndex) {
                val (a, b, c) = Triple(p[i - 1], p[i], p[i + 1])
                lineTo(b.first + (a.first - b.first) * ease, b.second + (a.second - b.second) * ease)
                quadTo(b.first, b.second, b.first + (c.first - b.first) * ease, b.second + (c.second - b.second) * ease)
            }
            lineTo(p.last().first, p.last().second)
            lineTo(max(WIDTH.toDouble(), p.last().first), p.last().second)
            lineTo(max(WIDTH.toDouble(), p.last().first), HEIGHT.toDouble())
            closePath()
        }
    }

    private fun wordmark(g: Graphics2D) {
        g.font = semibold.deriveFont(WORDMARK_SIZE)
        g.color = ON_SKY_MUTED
        g.drawString(PreviewTexts.SITE_NAME, PADDING, PADDING + g.fontMetrics.ascent)
    }

    private fun route(g: Graphics2D, card: PreviewCard.Route) {
        val textWidth = HALF - PADDING
        var y = TITLE_TOP
        g.font = semibold.deriveFont(TITLE_SIZE)
        g.color = Color.WHITE
        for (line in lines(g, card.title, textWidth, TITLE_LINES)) {
            y += g.fontMetrics.ascent
            g.drawString(line, PADDING, y)
            y += g.fontMetrics.descent + g.fontMetrics.leading
        }
        g.font = regular.deriveFont(BYLINE_SIZE)
        g.color = ON_SKY_MUTED
        val byline = lines(g, card.byline, textWidth, 1).firstOrNull()
        byline?.let { g.drawString(it, PADDING, y + BYLINE_GAP + g.fontMetrics.ascent) }
        // A title on two lines pushes the byline down: the figures then follow it, never touching it.
        val bylineBottom = if (byline == null) y else y + BYLINE_GAP + g.fontMetrics.height
        stats(g, card.stats.take(MAX_STATS), textWidth, max(STATS_TOP, bylineBottom + STATS_BELOW_BYLINE))
        val box = Rectangle2D.Double(HALF + PADDING / 2.0, PADDING.toDouble(), HALF - PADDING * 1.5, ART_BOTTOM - PADDING)
        val drawn = card.lines.filter { it.size >= 2 }
        if (drawn.isNotEmpty() && track(g, drawn, box)) return
        icon(card.icon)?.let { shape -> fit(g, shape, box, ICON_SIZE) }
    }

    private fun stats(g: Graphics2D, stats: List<CardStat>, width: Int, top: Int) {
        if (stats.isEmpty()) return
        val column = width / MAX_STATS
        stats.forEachIndexed { i, stat ->
            val x = PADDING + i * column
            g.font = semibold.deriveFont(STAT_SIZE)
            g.color = Color.WHITE
            val valueTop = top + g.fontMetrics.ascent
            g.drawString(fitted(g, stat.value, column - STAT_GAP), x, valueTop)
            g.font = medium.deriveFont(STAT_LABEL_SIZE)
            g.color = ON_SKY_MUTED
            g.drawString(fitted(g, stat.label, column - STAT_GAP), x, valueTop + STAT_LABEL_GAP + g.fontMetrics.ascent)
        }
    }

    /**
     * The track simplified and fitted into [box] with its aspect kept, a white line with round joins on a faint darker casing: no basemap
     * and no start or end marks. False when it has no extent to draw.
     */
    private fun track(g: Graphics2D, lines: List<List<GeoPoint>>, box: Rectangle2D): Boolean {
        val all = lines.flatten()
        val midLat = (all.minOf { it.lat } + all.maxOf { it.lat }) / 2
        val k = cos(midLat * PI / 180)
        val projected = lines.map { line -> line.map { Coordinate(it.lng * k, -it.lat) } }
        val xs = projected.flatten().map { it.x }
        val ys = projected.flatten().map { it.y }
        val spanX = xs.max() - xs.min()
        val spanY = ys.max() - ys.min()
        val span = max(spanX, spanY)
        if (span <= 0.0) return false
        val scale = min(box.width / max(spanX, span * TINY), box.height / max(spanY, span * TINY))
        val offsetX = box.x + (box.width - spanX * scale) / 2 - xs.min() * scale
        val offsetY = box.y + (box.height - spanY * scale) / 2 - ys.min() * scale
        val path = Path2D.Double()
        val factory = GeometryFactory()
        for (line in projected) {
            val simple = DouglasPeuckerSimplifier.simplify(factory.createLineString(line.toTypedArray()), span / SIMPLIFY_STEPS)
            simple.coordinates.forEachIndexed { i, c ->
                val x = offsetX + c.x * scale
                val y = offsetY + c.y * scale
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
        }
        g.color = CASING
        g.stroke = BasicStroke(CASING_WIDTH, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(path)
        g.color = Color.WHITE
        g.stroke = BasicStroke(LINE_WIDTH, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(path)
        return true
    }

    private fun profile(g: Graphics2D, card: PreviewCard.Profile) {
        val circle = Ellipse2D.Double(PADDING.toDouble(), AVATAR_TOP.toDouble(), AVATAR_SIZE.toDouble(), AVATAR_SIZE.toDouble())
        g.color = Color.WHITE
        g.fill(Ellipse2D.Double(circle.x - RING, circle.y - RING, circle.width + 2 * RING, circle.height + 2 * RING))
        if (card.avatar != null) {
            val clip = g.clip
            g.clip(circle)
            val side = min(card.avatar.width, card.avatar.height)
            g.drawImage(
                card.avatar,
                circle.x.toInt(),
                circle.y.toInt(),
                (circle.x + circle.width).toInt(),
                (circle.y + circle.height).toInt(),
                (card.avatar.width - side) / 2,
                (card.avatar.height - side) / 2,
                (card.avatar.width + side) / 2,
                (card.avatar.height + side) / 2,
                null,
            )
            g.clip = clip
        } else {
            g.color = Color(ShellPalette.Light.dusk.toInt(), true)
            g.fill(circle)
            g.font = semibold.deriveFont(INITIAL_SIZE)
            g.color = Color.WHITE
            val initial = card.name.trim().codePoints().findFirst().orElse('?'.code).let { String(Character.toChars(it)) }.uppercase()
            val metrics = g.fontMetrics
            g.drawString(
                initial,
                (circle.centerX - metrics.stringWidth(initial) / 2.0).toFloat(),
                (circle.centerY + (metrics.ascent - metrics.descent) / 2.0).toFloat(),
            )
        }
        val textX = PADDING + AVATAR_SIZE + PROFILE_GAP
        val width = WIDTH - textX - PADDING
        g.font = semibold.deriveFont(TITLE_SIZE)
        g.color = Color.WHITE
        val nameLines = lines(g, card.name, width, TITLE_LINES)
        var y = AVATAR_TOP + AVATAR_SIZE / 2 - (nameLines.size * g.fontMetrics.height) / 2
        for (line in nameLines) {
            y += g.fontMetrics.ascent
            g.drawString(line, textX, y)
            y += g.fontMetrics.descent + g.fontMetrics.leading
        }
        g.font = regular.deriveFont(BYLINE_SIZE)
        g.color = ON_SKY_MUTED
        g.drawString(fitted(g, card.handle, width), textX, y + BYLINE_GAP + g.fontMetrics.ascent)
    }

    private fun site(g: Graphics2D) {
        g.font = semibold.deriveFont(SITE_HEADLINE_SIZE)
        g.color = Color.WHITE
        var y = SITE_TOP
        for (line in SITE_HEADLINE) {
            y += g.fontMetrics.ascent
            g.drawString(line, PADDING, y)
            y += g.fontMetrics.descent
        }
        g.font = regular.deriveFont(BYLINE_SIZE)
        g.color = ON_SKY_MUTED
        for (line in lines(g, SITE_LEDE, SITE_LEDE_WIDTH, SITE_LEDE_LINES)) {
            y += g.fontMetrics.height
            g.drawString(line, PADDING, y + BYLINE_GAP)
        }
    }

    /** [text] in at most [max] lines of [width], broken at spaces, the last cut with an ellipsis when it doesn't fit. */
    private fun lines(g: Graphics2D, text: String, width: Int, max: Int): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val out = mutableListOf<String>()
        var current = ""
        var i = 0
        while (i < words.size && out.size < max) {
            val next = if (current.isEmpty()) words[i] else "$current ${words[i]}"
            if (g.fontMetrics.stringWidth(next) <= width || current.isEmpty()) {
                current = next
                i++
            } else {
                out += current
                current = ""
            }
        }
        if (current.isNotEmpty() && out.size < max) out += current
        if (i < words.size || out.any { g.fontMetrics.stringWidth(it) > width }) {
            val last = out.removeLastOrNull().orEmpty()
            out += fitted(g, if (i < words.size) "$last…" else last, width)
        }
        return out.map { fitted(g, it, width) }
    }

    /** [text] cut with an ellipsis to fit [width]. */
    private fun fitted(g: Graphics2D, text: String, width: Int): String {
        val metrics = g.fontMetrics
        if (metrics.stringWidth(text) <= width) return text
        var end = text.length
        while (end > 0 && metrics.stringWidth(text.take(end).trimEnd() + ELLIPSIS) > width) end--
        return text.take(end).trimEnd() + ELLIPSIS
    }

    /** [shape] scaled to [size] and centred in [box], in white. */
    private fun fit(g: Graphics2D, shape: Shape, box: Rectangle2D, size: Double) {
        val bounds = shape.bounds2D
        val scale = size / max(bounds.width, bounds.height)
        val transform = AffineTransform()
        transform.translate(box.centerX - bounds.centerX * scale, box.centerY - bounds.centerY * scale)
        transform.scale(scale, scale)
        g.color = Color.WHITE
        g.composite = AlphaComposite.SrcOver
        g.fill(transform.createTransformedShape(shape))
    }

    /** The Material Symbol [name] as a shape in its 960 viewport, from the vector drawable `:ui-resources` ships, or null. */
    private fun icon(name: String): Shape? = icons[name] ?: runCatching { iconShape(name) }.getOrNull()?.also { icons[name] = it }

    @Suppress("ReturnCount") // Not an icon name, not shipped, or no path in it.
    private fun iconShape(name: String): Shape? {
        if (!name.matches(Regex("[a-z0-9_]+"))) return null
        val xml = resources("preview/drawable/$name.xml") ?: return null
        val factory =
            DocumentBuilderFactory.newInstance().apply {
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                isNamespaceAware = true
            }
        val root = xml.use { factory.newDocumentBuilder().parse(it) }.documentElement
        val androidNs = "http://schemas.android.com/apk/res/android"
        val width = root.getAttributeNS(androidNs, "viewportWidth").ifEmpty { "24" }
        val height = root.getAttributeNS(androidNs, "viewportHeight").ifEmpty { "24" }
        val paths = root.getElementsByTagName("path")
        val svg = buildString {
            append("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 $width $height">""")
            for (i in 0 until paths.length) {
                val path = paths.item(i) as Element
                val d = path.getAttributeNS(androidNs, "pathData")
                val rule = if (path.getAttributeNS(androidNs, "fillType") == "evenOdd") "evenodd" else "nonzero"
                append("""<path fill-rule="$rule" d="${d.replace("\"", "")}"/>""")
            }
            append("</svg>")
        }
        val document = SVGLoader().load(svg.byteInputStream(), null, LoaderContext.builder().build()) ?: return null
        return document.computeShape()
    }

    private fun font(name: String): Font =
        checkNotNull(resources("preview/font/$name")) { "preview font $name missing" }.use { Font.createFont(Font.TRUETYPE_FONT, it) }

    companion object {
        const val WIDTH = PreviewImage.CARD_WIDTH
        const val HEIGHT = PreviewImage.CARD_HEIGHT
        private const val HALF = WIDTH / 2
        private const val PADDING = 64
        private const val MAX_STATS = 3

        /** The ranges' band: from here to the foot, the shell's fractions of its height. */
        private const val RANGE_TOP = 410f
        private const val RANGE_HEIGHT = HEIGHT - RANGE_TOP

        /** The route's and icon's area ends above the far range's highest peak. */
        private const val ART_BOTTOM = 420.0

        private const val WORDMARK_SIZE = 28f
        private const val TITLE_TOP = 150
        private const val TITLE_SIZE = 56f
        private const val TITLE_LINES = 2
        private const val BYLINE_SIZE = 28f
        private const val BYLINE_GAP = 12
        private const val STATS_TOP = 330
        private const val STATS_BELOW_BYLINE = 28
        private const val STAT_SIZE = 40f
        private const val STAT_LABEL_SIZE = 20f
        private const val STAT_LABEL_GAP = 4
        private const val STAT_GAP = 16

        private const val LINE_WIDTH = 6f
        private const val CASING_WIDTH = 12f
        private val CASING = Color(0x33, 0x1E, 0x14, 0x5C)
        private const val SIMPLIFY_STEPS = 600.0

        /** A straight track's zero side, as a share of its length, so it scales by its long side alone. */
        private const val TINY = 1e-6
        private const val ICON_SIZE = 220.0

        private const val AVATAR_TOP = 170
        private const val AVATAR_SIZE = 200
        private const val RING = 6.0
        private const val PROFILE_GAP = 48
        private const val INITIAL_SIZE = 96f

        private const val SITE_TOP = 150
        private const val SITE_HEADLINE_SIZE = 72f
        private val SITE_HEADLINE = listOf("Track every sport.", "Keep your data.")
        private const val SITE_LEDE = "Your activities live in your own ATProto account, and you choose who sees each part."
        private const val SITE_LEDE_WIDTH = 820
        private const val SITE_LEDE_LINES = 2

        private const val ELLIPSIS = "…"

        /** White at 80%, the shell's muted text on the sky. */
        private val ON_SKY_MUTED = Color(255, 255, 255, 204)
    }
}
