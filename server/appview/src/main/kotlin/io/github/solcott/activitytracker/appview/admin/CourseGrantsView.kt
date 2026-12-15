package io.github.solcott.activitytracker.appview.admin

import io.github.solcott.activitytracker.appview.segments.CourseGrantEntry
import io.github.solcott.activitytracker.appview.segments.CourseGrantState
import io.github.solcott.activitytracker.appview.segments.StewardBox
import io.github.solcott.activitytracker.appview.segments.grantEndOf
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.location.GeoPoint
import io.ktor.http.encodeURLParameter
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.html.FlowContent
import kotlinx.html.a
import kotlinx.html.h2
import kotlinx.html.hiddenInput
import kotlinx.html.li
import kotlinx.html.ol
import kotlinx.html.p
import kotlinx.html.span
import kotlinx.html.td
import kotlinx.html.tr
import kotlinx.html.ul
import kotlinx.html.unsafe

// The Stewards page's Course grants section and each grant's page (admin/segment-tools "Operators review course grants"): the race
// organizer and its evidence, its club, the race, its window and state, the course drawn and listed in order, the request's text (written
// for operators, as a stewardship application's is) and who the course crosses, with Approve, Reject and Revoke.

/** The Stewards page's path for one grant's page. */
internal const val COURSE_GRANT_PATH = "stewards/course-grant"

/** A course grant's state as a badge. */
internal fun FlowContent.courseGrantState(state: String) {
    val status =
        when (state) {
            CourseGrantState.APPROVED -> TileStatus.Ok
            CourseGrantState.WAITING -> TileStatus.Warn
            CourseGrantState.REJECTED,
            CourseGrantState.REVOKED -> TileStatus.Bad
            else -> null
        }
    badge(state, status)
}

/** The Course grants section: every grant whose grant window hasn't ended, waiting ones first. */
internal fun FlowContent.courseGrantList(entries: List<CourseGrantEntry>, now: Instant) {
    h2 { +"Course grants" }
    if (entries.isEmpty()) {
        p { +"No course grants waiting or running." }
        return
    }
    dataTable(
        listOf("Race", "Race organizer", "Verified", "State", "Window", "Asked", "Decided", "Segments"),
        numeric = setOf("Segments"),
    ) {
        entries.forEach { e ->
            tr {
                td { a(href = "/admin/$COURSE_GRANT_PATH?event=${e.event.encodeURLParameter()}") { +e.raceName.ifEmpty { e.event } } }
                td { +e.orgHandle }
                td { if (e.verified) badge("verified", TileStatus.Ok) else badge("not verified", TileStatus.Bad) }
                td { courseGrantState(e.state) }
                td { +windowText(e) }
                td { at(instantOfMs(e.requestedAt), now) }
                td { at(instantOfMs(e.decidedAt), now) }
                td(classes = "num") { +"${e.course.size}" }
            }
        }
    }
}

/** A grant's window, its length, and when the grant ends. */
private fun windowText(e: CourseGrantEntry): String {
    val start = Instant.fromEpochMilliseconds(e.windowStart)
    val end = Instant.fromEpochMilliseconds(e.windowEnd)
    return "${exact(start)} – ${exact(end)} (${durationText((e.windowEnd - e.windowStart).milliseconds)}; " +
        "grant ends ${exact(Instant.fromEpochMilliseconds(grantEndOf(e.windowEnd)))})"
}

/** One grant's page: what it is, what it asks, who it crosses, and the decisions an operator may take. */
internal fun FlowContent.courseGrantPage(admin: Admin, e: CourseGrantEntry, evidence: OrgEvidence?, now: Instant, outcome: String) {
    courseGrantStats(e, evidence, now)
    h2 { +"What it says" }
    e.contact?.let { p { +"Contact: $it" } }
    e.about?.let { p { +"About: $it" } }
    h2 { +"Course" }
    courseMap(e.course.map { it.line })
    ol {
        e.course.forEach { segment ->
            li {
                segment.name?.let { +"$it " }
                segmentLink(segment.uri)
            }
        }
    }
    courseBox(e.course.flatMap { it.line })?.let { box -> p { a(href = osmBox(box)) { +"Open the course on a map" } } }
    h2 { +"Who the course crosses" }
    if (e.crossings.isEmpty()) p { +"No land manager or steward covers these segments." }
    else
        ul {
            e.crossings.forEach { c ->
                li {
                    val role = if (c.role == GrantRole.LAND_MANAGER) "land manager" else "steward"
                    +"${c.handle} ($role), contact: ${c.contact ?: "none"}: "
                    +"${c.segments.size} of ${e.course.size} segments: ${c.segments.joinToString(", ")}"
                }
            }
        }
    if (admin.isOperator) courseGrantActions(admin, e, outcome)
}

/** What the grant is: the race, its organizer and the evidence it is verified, its club, state, window and times. */
private fun FlowContent.courseGrantStats(e: CourseGrantEntry, evidence: OrgEvidence?, now: Instant) = stats {
    stat("Race") { +e.raceName.ifEmpty { e.event } }
    stat("Event") { +e.event }
    stat("Race organizer") { +"${e.orgHandle} (${e.org})" }
    stat("Domain") { if (e.domain != null) badge("✓ ${e.domain}", TileStatus.Ok) else badge("not verifying", TileStatus.Warn) }
    stat("Class") { +(e.orgClass?.let { "${it.value} (${it.source})" } ?: "none") }
    stat("Outside verification") { +(evidence?.verifiedBy.orEmpty().joinToString { it.verifier }.ifEmpty { "none" }) }
    stat("Verified") { if (e.verified) badge("verified", TileStatus.Ok) else badge("not verified", TileStatus.Bad) }
    stat("Club") { +"${e.clubHandle} (${e.club})" }
    if (e.actingClub != e.club) stat("Acting club now") { +(e.actingClub ?: "none") }
    stat("State") { courseGrantState(e.state) }
    stat("Window") { +windowText(e) }
    stat("Asked") { at(instantOfMs(e.requestedAt), now) }
    stat("Decided") {
        at(instantOfMs(e.decidedAt), now)
        e.decidedBy?.let { +" by $it" }
    }
}

private fun FlowContent.courseGrantActions(admin: Admin, e: CourseGrantEntry, outcome: String) {
    h2 { +"Decide" }
    fun seen(form: kotlinx.html.FORM) = e.seen?.let { s -> form.hiddenInput(name = "seen") { value = s.toString() } }
    when (e.state) {
        CourseGrantState.WAITING -> {
            actionForm("/admin/stewards/course-grant-approve", "Approve", admin.csrfToken, outcome, target = e.event) {
                p { +"Approves the course and window as asked, for the window and 6 hours after." }
                seen(this)
            }
            actionForm(
                "/admin/stewards/course-grant-reject",
                "Reject",
                admin.csrfToken,
                outcome,
                target = e.event,
                confirm = "Reject this course grant?",
            ) {
                seen(this)
            }
        }
        CourseGrantState.APPROVED ->
            actionForm(
                "/admin/stewards/course-grant-revoke",
                "Revoke",
                admin.csrfToken,
                outcome,
                target = e.event,
                confirm = "Revoke this course grant? Its closures stop applying and its race efforts are unmarked at once.",
            ) {
                seen(this)
            }
        else -> p { +"Nothing to decide: the grant is ${e.state}." }
    }
}

/** The course's lines in an SVG, styled by `admin.css`; the path holds only numbers and path commands. */
private fun FlowContent.courseMap(lines: List<List<GeoPoint>>) {
    val points = lines.flatten()
    if (points.isEmpty()) return
    val minLat = points.minOf { it.lat }
    val maxLat = points.maxOf { it.lat }
    val minLng = points.minOf { it.lng }
    val maxLng = points.maxOf { it.lng }
    val xScale = kotlin.math.cos(Math.toRadians((minLat + maxLat) / 2))
    val width = (maxLng - minLng) * xScale
    val height = maxLat - minLat
    val scale = MAP_SIZE / maxOf(width, height, MIN_SPAN)
    val xOffset = (MAP_SIZE - width * scale) / 2
    val yOffset = (MAP_SIZE - height * scale) / 2
    fun f(v: Double) = "%.1f".format(Locale.ROOT, v)
    val path =
        lines
            .filter { it.isNotEmpty() }
            .joinToString(" ") { line ->
                line.withIndex().joinToString(" ") { (i, g) ->
                    "${if (i == 0) "M" else "L"}${f(xOffset + (g.lng - minLng) * xScale * scale)},${f(yOffset + (maxLat - g.lat) * scale)}"
                }
            }
    span {
        unsafe {
            +("""<svg class="course-outline" viewBox="0 0 $MAP_SIZE $MAP_SIZE" width="$MAP_SIZE" height="$MAP_SIZE" role="img" """ +
                """aria-label="Course"><path d="$path"/></svg>""")
        }
    }
}

/** The course's bounding box in 1e-7 degrees, or null without points. */
private fun courseBox(points: List<GeoPoint>): StewardBox? {
    if (points.isEmpty()) return null
    fun e7(v: Double) = (v * E7).toInt()
    return StewardBox(e7(points.minOf { it.lat }), e7(points.minOf { it.lng }), e7(points.maxOf { it.lat }), e7(points.maxOf { it.lng }))
}

private const val MAP_SIZE = 240
private const val MIN_SPAN = 1e-9
private const val E7 = 1e7
