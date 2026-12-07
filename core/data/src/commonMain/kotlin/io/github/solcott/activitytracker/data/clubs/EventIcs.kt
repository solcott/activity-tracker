package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.cancelled
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime

/**
 * One club event as an iCalendar file (RFC 5545), built on the device for Add to calendar (clubs/club-events "Calendar export"): its name,
 * description, times in its own zone (`TZID`, the IANA name calendar apps resolve; UTC with no zone), meeting point and status, and no
 * attendees. Written here rather than with a library: no iCalendar library on Maven Central covers every target (wasmJs and iOS lack one),
 * and a single VEVENT needs only escaping and line folding.
 */
object EventIcs {
    /** The file's MIME type. */
    const val MIME_TYPE = "text/calendar"

    /** [event] as a calendar file, stamped [now]; lines end in CRLF and are folded at 75 octets. */
    fun of(event: ClubEventView, now: Instant): String {
        val zone = ClubEventRepository.zoneOf(event.timeZone)
        val lines = buildList {
            add("BEGIN:VCALENDAR")
            add("VERSION:2.0")
            add("PRODID:-//Activity Tracker//Club events//EN")
            add("CALSCALE:GREGORIAN")
            add("METHOD:PUBLISH")
            add("BEGIN:VEVENT")
            add("UID:${escape(event.uri.value)}")
            add("DTSTAMP:${utc(now)}")
            add(time("DTSTART", event.startsAt, zone))
            add(time("DTEND", event.endsAt, zone))
            add("SUMMARY:${escape(event.name)}")
            event.description?.takeIf { it.isNotBlank() }?.let { add("DESCRIPTION:${escape(it)}") }
            event.meetingPoint?.let { point ->
                point.name?.takeIf { it.isNotBlank() }?.let { add("LOCATION:${escape(it)}") }
                add("GEO:${degrees(point.lat)};${degrees(point.lng)}")
            }
            add("STATUS:${if (event.cancelled) "CANCELLED" else "CONFIRMED"}")
            add("END:VEVENT")
            add("END:VCALENDAR")
        }
        return lines.joinToString("") { fold(it) + CRLF }
    }

    /** A file name for [event]: its name with anything a file system dislikes replaced, never empty. */
    // Filtered by character, not a regex class: Kotlin/Native's regex dropped the space from `[^\p{L}\p{N} ._-]`.
    fun fileName(event: ClubEventView): String {
        val base = event.name.filter { it.isLetterOrDigit() || it in FILE_NAME_PUNCTUATION }.trim().take(MAX_FILE_NAME).ifEmpty { "event" }
        return "$base.ics"
    }

    /** A TEXT value with RFC 5545's escapes: backslash, semicolon, comma, and newlines as `\n`. */
    internal fun escape(text: String): String =
        text.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\r\n", "\\n").replace("\n", "\\n").replace("\r", "\\n")

    /** [line] folded so no line is longer than 75 octets, never splitting a UTF-8 character: each continuation starts with a space. */
    internal fun fold(line: String): String {
        val out = StringBuilder()
        var octets = 0
        var limit = MAX_OCTETS
        var i = 0
        while (i < line.length) {
            val codePointLength = if (line[i].isHighSurrogate() && i + 1 < line.length) 2 else 1
            val piece = line.substring(i, i + codePointLength)
            val size = piece.encodeToByteArray().size
            if (octets + size > limit) {
                out.append(CRLF).append(' ')
                octets = 0
                limit = MAX_OCTETS - 1
            }
            out.append(piece)
            octets += size
            i += codePointLength
        }
        return out.toString()
    }

    private fun time(name: String, at: Instant, zone: TimeZone): String =
        if (zone == TimeZone.UTC) "$name:${utc(at)}" else "$name;TZID=${zone.id}:${local(at.toLocalDateTime(zone))}"

    private fun utc(at: Instant): String = local(at.toLocalDateTime(TimeZone.UTC)) + "Z"

    private fun local(t: LocalDateTime): String = DATE_TIME.format(t)

    /** RFC 5545's DATE-TIME without its UTC `Z`: `YYYYMMDDTHHMMSS`. */
    private val DATE_TIME = LocalDateTime.Format {
        date(LocalDate.Formats.ISO_BASIC)
        char('T')
        hour()
        minute()
        second()
    }

    private fun degrees(e7: Int): String {
        val sign = if (e7 < 0) "-" else ""
        val abs = kotlin.math.abs(e7.toLong())
        return "$sign${abs / E7}.${(abs % E7).toString().padStart(DECIMALS, '0')}"
    }

    private const val CRLF = "\r\n"
    private const val MAX_OCTETS = 75
    private const val MAX_FILE_NAME = 60
    private const val E7 = 10_000_000L
    private const val DECIMALS = 7
    private const val FILE_NAME_PUNCTUATION = " ._-"
}
