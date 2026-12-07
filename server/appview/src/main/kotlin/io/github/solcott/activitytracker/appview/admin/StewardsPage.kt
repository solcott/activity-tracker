package io.github.solcott.activitytracker.appview.admin

import io.github.solcott.activitytracker.appview.segments.StewardBox
import io.github.solcott.activitytracker.appview.segments.StewardshipDecision
import io.github.solcott.activitytracker.appview.segments.StewardshipDecisions
import io.github.solcott.activitytracker.appview.segments.StewardshipEntry
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipState
import io.ktor.http.encodeURLParameter
import java.util.Locale
import kotlin.time.Instant
import kotlinx.html.FORM
import kotlinx.html.FlowContent
import kotlinx.html.a
import kotlinx.html.checkBoxInput
import kotlinx.html.h2
import kotlinx.html.hiddenInput
import kotlinx.html.label
import kotlinx.html.li
import kotlinx.html.p
import kotlinx.html.td
import kotlinx.html.textArea
import kotlinx.html.textInput
import kotlinx.html.tr
import kotlinx.html.ul

/**
 * The Stewards page (admin/segment-tools "Operators review stewardship applications"): open applications and decided stewardships, each
 * club's page with its domain, what it asked for and was approved for, its text, and the actions. The application's text is the one record
 * content an admin page prints: the club writes it for operators to read (clubs/trail-stewards), and it holds an organization's contact,
 * never an athlete's.
 */
@Suppress("TooManyFunctions") // One renderer per part of the page.
class StewardsPage(private val decisions: StewardshipDecisions) : AdminPage {
    override val path = "stewards"
    override val title = "Stewards"

    override fun privacyProbes(subject: String): List<String> = listOf(path, "$path/club?did=${subject.encodeURLParameter()}")

    override suspend fun summary(now: Instant): List<Tile> = tilesOf(decisions.entries().count { it.state == ClubStewardshipState.WAITING })

    override fun AdminRoutes.install() {
        get(path) {
            val entries = decisions.entries()
            val now = now
            page(title) { list(entries, now) }
        }
        get("$path/club") {
            val did = call.request.queryParameters["did"]?.trim().orEmpty()
            val entry = did.takeIf { it.startsWith("did:") }?.let { decisions.entry(it) }
            val now = now
            page("Stewardship") {
                if (entry == null) p { +"No application or stewardship for ${did.ifEmpty { "(none given)" }}." }
                else {
                    if (admin.isOperator) outcome(OUTCOME)
                    clubPage(admin, entry, now)
                }
            }
        }
        action("$path/approve", "stewards.approve") {
            val club = target ?: return@action missing()
            val subjects = params["subjects"]?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() }?.takeIf { params["narrow"] == "yes" }
            val area = params["area"]?.trim()?.takeIf { it.isNotEmpty() }?.let { boxOf(it) ?: return@action badBox() }
            val noArea = params["noArea"] == "yes"
            outcomeOf(decisions.approve(club, subjects, area, admin.did.value, noArea = noArea, seen = seenOf(params)), "Approved.")
        }
        action("$path/reject", "stewards.reject") {
            val club = target ?: return@action missing()
            outcomeOf(decisions.reject(club, admin.did.value, seenOf(params)), "Rejected.")
        }
        action("$path/suspend", "stewards.suspend") {
            val club = target ?: return@action missing()
            outcomeOf(decisions.suspend(club, admin.did.value, seenOf(params)), "Suspended.")
        }
    }

    private fun FlowContent.list(entries: List<StewardshipEntry>, now: Instant) {
        if (entries.isEmpty()) {
            p { +"No applications yet." }
            return
        }
        dataTable(listOf("Club", "Domain", "State", "Applied", "Decided", "Asked", "Approved"), numeric = setOf("Asked", "Approved")) {
            entries.forEach { e ->
                tr {
                    td { a(href = "/admin/$path/club?did=${e.club.encodeURLParameter()}") { +e.handle } }
                    td { domain(e) }
                    td { state(e) }
                    td { at(e.appliedAt?.let(Instant::fromEpochMilliseconds), now) }
                    td { at(e.decidedAt?.let(Instant::fromEpochMilliseconds), now) }
                    td(classes = "num") { +"${e.askedSubjects.size}${if (e.askedArea != null) " + box" else ""}" }
                    td(classes = "num") { +"${e.approvedSubjects.size}${if (e.approvedArea != null) " + box" else ""}" }
                }
            }
        }
    }

    private fun FlowContent.domain(e: StewardshipEntry) {
        if (e.domain != null) badge("✓ ${e.domain}", TileStatus.Ok) else badge("not verifying", TileStatus.Warn)
    }

    private fun FlowContent.state(e: StewardshipEntry) {
        val status =
            when (e.state) {
                ClubStewardshipState.APPROVED -> TileStatus.Ok
                ClubStewardshipState.LAPSING,
                ClubStewardshipState.WAITING -> TileStatus.Warn
                ClubStewardshipState.LAPSED,
                ClubStewardshipState.SUSPENDED -> TileStatus.Bad
                else -> null
            }
        badge(e.state, status)
    }

    private fun FlowContent.clubPage(admin: Admin, e: StewardshipEntry, now: Instant) {
        stats {
            stat("Club") { +"${e.handle} (${e.club})" }
            stat("Domain") { domain(e) }
            stat("Organization") { +if (e.organization) "yes" else "no" }
            stat("State") { state(e) }
            stat("Applied") { at(e.appliedAt?.let(Instant::fromEpochMilliseconds), now) }
            stat("Decided") {
                at(e.decidedAt?.let(Instant::fromEpochMilliseconds), now)
                e.decidedBy?.let { +" by $it" }
            }
            e.domainFailingSince?.let { since -> stat("Domain failing since") { at(Instant.fromEpochMilliseconds(since), now) } }
        }
        h2 { +"What it says" }
        e.about?.let { p { +"About: $it" } }
        e.relationship?.let { p { +"Relationship to the land manager: $it" } }
        e.contact?.let { p { +"Contact: $it" } }
        h2 { +"Asked for" }
        subjects(e.askedSubjects, e.askedArea)
        h2 { +"Approved" }
        subjects(e.approvedSubjects, e.approvedArea)
        if (!admin.isOperator) return
        h2 { +"Decide" }
        actionForm("/admin/$path/approve", "Approve", admin.csrfToken, OUTCOME, target = e.club) {
            p { +"Approves what was asked for, unless narrowed below." }
            label {
                +"Narrow to these trails (one URI a line; tick below to apply) "
                textArea(rows = "6") {
                    attributes["name"] = "subjects"
                    +e.askedSubjects.joinToString("\n")
                }
            }
            label {
                +"Narrow "
                checkBoxInput(name = "narrow") { value = "yes" }
            }
            label {
                +"Box (minLat,minLng,maxLat,maxLng in 1e-7°; empty for the one asked) "
                textInput(name = "area")
            }
            label {
                +"No box (the trails above only) "
                checkBoxInput(name = "noArea") { value = "yes" }
            }
            seen(e)
        }
        actionForm("/admin/$path/reject", "Reject", admin.csrfToken, OUTCOME, target = e.club, confirm = "Reject this application?") {
            seen(e)
        }
        actionForm("/admin/$path/suspend", "Suspend", admin.csrfToken, OUTCOME, target = e.club, confirm = "Suspend this stewardship?") {
            seen(e)
        }
    }

    private fun FlowContent.subjects(uris: List<String>, area: StewardBox?) {
        if (uris.isEmpty() && area == null) {
            p { +"Nothing." }
            return
        }
        area?.let {
            p {
                +"Box ${it.minLat},${it.minLng} – ${it.maxLat},${it.maxLng} "
                a(href = osmBox(it)) { +"open on a map" }
            }
        }
        if (uris.isNotEmpty()) {
            ul {
                uris.forEach { uri ->
                    li { a(href = "/admin/segments/segment?uri=${uri.encodeURLParameter()}") { +uri } }
                }
            }
        }
    }

    private fun osmBox(box: StewardBox): String {
        fun deg(e7: Int) = "%.5f".format(Locale.ROOT, e7 / E7)
        return "https://www.openstreetmap.org/?minlon=${deg(box.minLng)}&minlat=${deg(box.minLat)}" +
            "&maxlon=${deg(box.maxLng)}&maxlat=${deg(box.maxLat)}"
    }

    /** The application the page shows, so a decision on one the club has since replaced is refused. */
    private fun FORM.seen(e: StewardshipEntry) {
        e.appliedAt?.let { applied -> hiddenInput(name = SEEN) { value = applied.toString() } }
    }

    private fun seenOf(params: Map<String, String>): Long? = params[SEEN]?.toLongOrNull()

    private fun missing() = ActionResult.refused("not-found", "No club given.")

    private fun badBox() = ActionResult.refused("invalid", "A box is four whole numbers: minLat,minLng,maxLat,maxLng.")

    private fun outcomeOf(decision: StewardshipDecision, done: String): ActionResult =
        when (decision) {
            StewardshipDecision.Done -> ActionResult(done)
            is StewardshipDecision.Refused -> ActionResult.refused(decision.reason, decision.message)
        }

    companion object {
        private const val OUTCOME = "steward-outcome"
        private const val SEEN = "seen"
        private const val E7 = 1e7
        private const val BOX_PARTS = 4

        /** A box posted as four whole numbers, else null. */
        fun boxOf(text: String): StewardBox? {
            val parts = text.split(',').map { it.trim().toIntOrNull() }
            if (parts.size != BOX_PARTS || parts.any { it == null }) return null
            val (minLat, minLng, maxLat, maxLng) = parts.map { checkNotNull(it) }
            return StewardBox(minLat, minLng, maxLat, maxLng).takeIf { minLat < maxLat && minLng < maxLng }
        }

        /** The Stewards page's tile: applications waiting for a decision. */
        fun tilesOf(waiting: Int): List<Tile> =
            listOf(Tile("Stewardship applications", "$waiting", if (waiting > 0) TileStatus.Warn else TileStatus.Ok, "/admin/stewards"))
    }
}
