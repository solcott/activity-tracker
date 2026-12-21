package io.github.solcott.activitytracker.appview.preview

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What a link preview says: its title, its description and what its image shows, as plain text (escaped where it is written). */
internal data class PreviewText(val title: String, val description: String, val imageAlt: String)

/**
 * The words of a link preview per page kind (feed/link-previews). English only and always metric, since a crawler has no viewer and an
 * athlete's unit choice isn't public. Each figure is left out when the subject has none. Inputs are what the signed-out views serve, so
 * nothing here can say more than those pages do.
 */
@Suppress("TooManyFunctions") // One per page kind and per figure a card shows.
internal object PreviewTexts {
    const val SITE_NAME = "Activity Tracker"
    const val SITE_DESCRIPTION =
        "Track every sport. Keep your data. Your activities live in your own ATProto account, and you choose who sees each part."

    /** How long a description may be before it is cut at a word with an ellipsis. */
    const val MAX_DESCRIPTION = 200

    private const val SEPARATOR = " · "
    private const val METERS_PER_KM = 1000.0
    private const val SECONDS_PER_HOUR = 3600
    private const val SECONDS_PER_MINUTE = 60
    private const val PERCENT = 100.0

    val site = PreviewText(SITE_NAME, SITE_DESCRIPTION, SITE_NAME)

    /**
     * An activity: its title (else its type), and "{name}'s {type} · {distance} · {time} · {date}". [photoAlt] is the shown photo's own
     * description when the image is a photo (null for a photo with none); without a photo the image is the route card, described by its
     * figures.
     */
    @Suppress("LongParameterList") // Everything the signed-out activity view gives a preview.
    fun activity(
        name: String,
        type: String,
        title: String?,
        distanceMeters: Long?,
        seconds: Long?,
        date: LocalDate?,
        photo: Boolean = false,
        photoAlt: String? = null,
    ): PreviewText {
        val shownTitle = title?.trim()?.takeIf { it.isNotEmpty() } ?: type
        val description =
            listOfNotNull(
                    "${possessive(name)} ${type.lowercase(Locale.ENGLISH)}",
                    distanceMeters?.let(::distance),
                    seconds?.let(::duration),
                    date?.let(::date),
                )
                .joinToString(SEPARATOR)
        val alt =
            when {
                photo -> photoAlt?.trim()?.takeIf { it.isNotEmpty() } ?: "Photo from $shownTitle"
                else -> "$shownTitle: $description"
            }
        return PreviewText(shownTitle, cut(description), cut(alt))
    }

    /** A post: "{name} on Activity Tracker", and its text. */
    fun post(name: String, text: String): PreviewText {
        val title = "$name on $SITE_NAME"
        return PreviewText(title, cut(text), title)
    }

    /** A profile: "{name} (@{handle})", or "@{handle}" when they have no name; their bio, or "{name}'s activities on Activity Tracker". */
    fun profile(displayName: String?, handle: String, bio: String?): PreviewText {
        val name = displayName?.trim()?.takeIf { it.isNotEmpty() }
        val title = name?.let { "$it (@$handle)" } ?: "@$handle"
        val description = bio?.trim()?.takeIf { it.isNotEmpty() } ?: "${possessive(name ?: handle)} activities on $SITE_NAME"
        return PreviewText(title, cut(description), "Profile picture of ${name ?: "@$handle"}")
    }

    /** A segment: its name, and "{sport} segment · {distance} · {gain}". */
    fun segment(name: String, sport: String, distanceMeters: Long?, elevationGainMeters: Long?): PreviewText {
        val description =
            listOfNotNull("$sport segment", distanceMeters?.let(::distance), elevationGainMeters?.let { "${elevation(it)} gain" })
                .joinToString(SEPARATOR)
        return PreviewText(name, cut(description), cut("Route of $name: $description"))
    }

    /**
     * A trail, road or river: its name, and "{sport} {kind} · {distance} · {n} segments", the sport its first one in the app's order, each
     * figure left out when it has none.
     */
    fun trail(name: String, kind: String, sport: String?, distanceMeters: Long?, segments: Int?): PreviewText {
        val what = sport?.let { "$it ${kind.lowercase(Locale.ENGLISH)}" } ?: kind
        val description =
            listOfNotNull(
                    what,
                    distanceMeters?.takeIf { it > 0 }?.let(::distance),
                    segments?.takeIf { it > 0 }?.let(::segmentCount),
                )
                .joinToString(SEPARATOR)
        return PreviewText(name, cut(description), cut("Route of $name: $description"))
    }

    /** A path kind's word: "Road", "River", else "Trail" (an open enum). */
    fun pathKind(kind: String): String =
        when (kind) {
            "road" -> "Road"
            "river" -> "River"
            else -> "Trail"
        }

    /** "1 segment", "4 segments". */
    fun segmentCount(count: Int): String = if (count == 1) "1 segment" else "$count segments"

    /** Kilometres to one decimal, trimmed: "12.4 km", "10 km". */
    fun distance(meters: Long): String = "${decimal("#,##0.#").format(meters / METERS_PER_KM)} km"

    /** Gain over distance to one decimal, trimmed: "4.2%", "3%". */
    fun grade(gainMeters: Long, distanceMeters: Long): String = "${decimal("0.#").format(gainMeters * PERCENT / distanceMeters)}%"

    /** Whole metres: "1,204 m". */
    fun elevation(meters: Long): String = "${decimal("#,##0").format(meters)} m"

    /** `m:ss`, or `h:mm:ss` from an hour up, as the apps write a time. */
    fun duration(seconds: Long): String {
        val whole = seconds.coerceAtLeast(0)
        val hours = whole / SECONDS_PER_HOUR
        val minutes = whole % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
        val rest = whole % SECONDS_PER_MINUTE
        return if (hours > 0) "%d:%02d:%02d".format(Locale.ROOT, hours, minutes, rest) else "%d:%02d".format(Locale.ROOT, minutes, rest)
    }

    /** "20 Dec 2026". */
    fun date(date: LocalDate): String = DATE.format(date)

    /**
     * [text] on one line, cut at the last word boundary before [MAX_DESCRIPTION] characters and ended with an ellipsis when it is longer.
     */
    fun cut(text: String): String {
        val line = text.trim().replace(WHITESPACE, " ")
        if (line.length <= MAX_DESCRIPTION) return line
        val room = line.substring(0, MAX_DESCRIPTION - 1)
        val atWord = room.lastIndexOf(' ').takeIf { it > 0 }?.let { room.substring(0, it) } ?: room
        return atWord.trimEnd(' ', ',', ';', ':', '.', '·') + "…"
    }

    private fun possessive(name: String) = "$name's"

    private fun decimal(pattern: String) = DecimalFormat(pattern, DecimalFormatSymbols.getInstance(Locale.US))

    private val DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)
    private val WHITESPACE = Regex("\\s+")
}
