package io.github.solcott.activitytracker.appview.admin

import io.github.solcott.activitytracker.appview.segments.Boundary
import io.github.solcott.activitytracker.appview.segments.BoundaryCandidateStore
import io.github.solcott.activitytracker.appview.segments.BoundaryChoice
import io.github.solcott.activitytracker.appview.segments.PickedBoundary
import io.github.solcott.activitytracker.appview.segments.StewardBox
import io.github.solcott.activitytracker.appview.segments.StewardshipDecision
import io.github.solcott.activitytracker.appview.segments.StewardshipDecisions
import io.github.solcott.activitytracker.appview.segments.StewardshipEntry
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipState
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.location.e7ToDegrees
import io.ktor.http.encodeURLParameter
import java.util.Locale
import kotlin.time.Instant
import kotlinx.html.ButtonType
import kotlinx.html.FORM
import kotlinx.html.FlowContent
import kotlinx.html.FormMethod
import kotlinx.html.a
import kotlinx.html.button
import kotlinx.html.checkBoxInput
import kotlinx.html.div
import kotlinx.html.form
import kotlinx.html.h2
import kotlinx.html.hiddenInput
import kotlinx.html.label
import kotlinx.html.li
import kotlinx.html.p
import kotlinx.html.span
import kotlinx.html.td
import kotlinx.html.textArea
import kotlinx.html.textInput
import kotlinx.html.tr
import kotlinx.html.ul
import kotlinx.html.unsafe

/**
 * The Stewards page (admin/segment-tools "Operators review stewardship applications"): open applications and decided stewardships, each
 * club's page with its domain, what it asked for and was approved for, its text, and the actions. The application's text is the one record
 * content an admin page prints: the club writes it for operators to read (clubs/trail-stewards), and it holds an organization's contact,
 * never an athlete's. A land manager's boundary is picked from the public boundaries the segment importer staged
 * ([BoundaryCandidateStore]), found by name and drawn as an outline, or pasted as GeoJSON drawn elsewhere.
 */
@Suppress("TooManyFunctions") // One renderer per part of the page.
class StewardsPage(
    private val decisions: StewardshipDecisions,
    private val boundaries: BoundaryCandidateStore,
    /** An organization's name and counted outside verifications, the review's evidence beside its domain; none by default. */
    private val evidence: suspend (org: String) -> OrgEvidence? = { null },
) : AdminPage {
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
            val picker =
                entry
                    ?.takeIf { admin.isOperator && it.role == GrantRole.LAND_MANAGER }
                    ?.let { pickerFor(it, call.request.queryParameters[QUERY], call.request.queryParameters[PICK]) }
            val orgEvidence = entry?.let { evidence(it.org) }
            val now = now
            page("Stewardship") {
                if (entry == null) p { +"No application or stewardship for ${did.ifEmpty { "(none given)" }}." }
                else {
                    if (admin.isOperator) outcome(OUTCOME)
                    clubPage(admin, entry, now, picker, orgEvidence)
                }
            }
        }
        action("$path/approve", "stewards.approve") { approve() }
        action("$path/confirm-club", "stewards.confirmClub") {
            val org = target ?: return@action missing()
            outcomeOf(decisions.confirmClub(org, admin.did.value), "Confirmed the new club.")
        }
        action("$path/class", "stewards.setClass") {
            val org = target ?: return@action missing()
            val orgClass = params["class"]?.trim()?.takeIf { it.isNotEmpty() && it != "auto" }
            outcomeOf(decisions.setOrgClass(org, orgClass, admin.did.value), if (orgClass == null) "Class cleared." else "Class set.")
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

    /** The picker for [entry]: staged boundaries named like [query] (else the jurisdiction it asked for), and the one [pick] names. */
    private suspend fun pickerFor(entry: StewardshipEntry, query: String?, pick: String?): BoundaryPicker {
        val shown = query?.trim() ?: entry.jurisdiction.orEmpty()
        return BoundaryPicker(query = shown, found = boundaries.search(shown), picked = pick?.let { boundaries.pick(it) })
    }

    /** Approves the target as asked, narrowed, or with a boundary: a picked one or a drawn one, never both. */
    @Suppress("ReturnCount") // One refusal per malformed field.
    private suspend fun ActionCall.approve(): ActionResult {
        val club = target ?: return missing()
        val subjects = params["subjects"]?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() }?.takeIf { params["narrow"] == "yes" }
        val area = params["area"]?.trim()?.takeIf { it.isNotEmpty() }?.let { boxOf(it) ?: return badBox() }
        val drawn = params["boundary"]?.trim()?.takeIf { it.isNotEmpty() }
        val pickId = params[PICK]?.trim()?.takeIf { it.isNotEmpty() }
        if (drawn != null && pickId != null) return ActionResult.refused("invalid", "Give a picked boundary or a drawn one, not both.")
        val picked = pickId?.let { boundaries.pick(it) ?: return ActionResult.refused("invalid", "No staged boundary $it.") }
        val decision =
            decisions.approve(
                club,
                subjects,
                area,
                admin.did.value,
                noArea = params["noArea"] == "yes",
                seen = seenOf(params),
                boundary = drawn ?: picked?.geometry,
                boundaryName = params["boundaryName"],
                boundarySource = params["boundarySource"],
            )
        return outcomeOf(decision, "Approved.")
    }

    private fun FlowContent.list(entries: List<StewardshipEntry>, now: Instant) {
        if (entries.isEmpty()) {
            p { +"No applications yet." }
            return
        }
        dataTable(
            listOf("Club", "Organization", "Role", "Domain", "State", "Applied", "Decided", "Asked", "Approved"),
            numeric = setOf("Asked", "Approved"),
        ) {
            entries.forEach { e ->
                tr {
                    td { a(href = "/admin/$path/club?did=${e.club.encodeURLParameter()}") { +e.handle } }
                    td { +if (e.org == e.club) "itself" else e.orgHandle }
                    td { +e.role }
                    td { domain(e) }
                    td { state(e) }
                    td { at(instantOfMs(e.appliedAt), now) }
                    td { at(instantOfMs(e.decidedAt), now) }
                    td(classes = "num") { +"${e.askedSubjects.size}${if (e.askedArea != null) " + box" else ""}" }
                    td(classes = "num") { +"${e.approvedSubjects.size}${if (e.approvedArea != null) " + box" else ""}" }
                }
            }
        }
    }

    private fun FlowContent.domain(e: StewardshipEntry) {
        if (e.domain != null) badge("✓ ${e.domain}", TileStatus.Ok) else badge("not verifying", TileStatus.Warn)
    }

    /** Each counted outside verification as "Verified by Bluesky" and its date, the evidence beside the domain. */
    private fun FlowContent.verifications(evidence: OrgEvidence?, now: Instant) {
        val verified = evidence?.verifiedBy.orEmpty()
        if (verified.isEmpty()) {
            +"none"
            return
        }
        verified.forEachIndexed { index, (verifier, at) ->
            if (index > 0) +", "
            badge("Verified by $verifier", TileStatus.Ok)
            +" "
            at(instantOfMs(at), now)
        }
    }

    private fun FlowContent.state(e: StewardshipEntry) {
        val status =
            when (e.state) {
                ClubStewardshipState.APPROVED -> TileStatus.Ok
                ClubStewardshipState.LAPSING,
                ClubStewardshipState.WAITING,
                ClubStewardshipState.WAITING_FOR_CLUB -> TileStatus.Warn
                ClubStewardshipState.LAPSED,
                ClubStewardshipState.UNLINKED,
                ClubStewardshipState.SUSPENDED -> TileStatus.Bad
                else -> null
            }
        badge(e.state, status)
    }

    @Suppress("LongParameterList") // What the page read, passed whole.
    private fun FlowContent.clubPage(admin: Admin, e: StewardshipEntry, now: Instant, picker: BoundaryPicker?, evidence: OrgEvidence?) {
        stats {
            stat("Club") { +"${e.handle} (${e.club})" }
            stat("Domain") { domain(e) }
            stat("Outside verification") { verifications(evidence, now) }
            stat("Organization") { +organizationOf(e) }
            stat("Class") { +(e.orgClass?.let { "${it.value} (${it.source})" } ?: "none") }
            stat("Role") { +e.role }
            e.confirmedClub?.let { confirmed -> stat("Confirmed club") { +confirmed } }
            e.actingClub?.takeIf { it != e.confirmedClub }?.let { acting -> stat("Acting club now") { +acting } }
            stat("State") { state(e) }
            stat("Applied") { at(instantOfMs(e.appliedAt), now) }
            stat("Decided") {
                at(instantOfMs(e.decidedAt), now)
                e.decidedBy?.let { +" by $it" }
            }
            e.domainFailingSince?.let { since -> stat("Domain failing since") { at(instantOfMs(since), now) } }
        }
        whatItSays(e)
        h2 { +"Asked for" }
        subjects(e.askedSubjects, e.askedArea)
        h2 { +"Approved" }
        subjects(e.approvedSubjects, e.approvedArea)
        e.boundaryName?.let { name -> p { +"Boundary: $name${e.boundarySource?.let { " ($it)" }.orEmpty()}" } }
        if (!admin.isOperator) return
        p {
            a(href = ReservedNamesPage.reserveHref(evidence?.name ?: e.orgHandle, e.domain ?: e.org)) { +"Reserve this name" }
        }
        picker?.let { boundaryPicker(e, it) }
        decide(admin, e, picker?.picked)
        organizationActions(admin, e)
    }

    /** The application's own text, which the club writes for operators. */
    private fun FlowContent.whatItSays(e: StewardshipEntry) {
        h2 { +"What it says" }
        e.about?.let { p { +"About: $it" } }
        e.relationship?.let { p { +"Relationship to the land manager: $it" } }
        e.contact?.let { p { +"Contact: $it" } }
        e.jurisdiction?.let { p { +"Jurisdiction: $it" } }
    }

    private fun FlowContent.decide(admin: Admin, e: StewardshipEntry, picked: PickedBoundary?) {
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
            if (e.role == GrantRole.LAND_MANAGER) {
                p { +"A land manager's boundary replaces the box: trails wholly inside it count." }
                if (picked != null) {
                    p { +"Picked: ${picked.choice.name} (${picked.choice.source}). Pick another above, or paste one below instead." }
                    hiddenInput(name = PICK) { value = picked.choice.id }
                } else {
                    p { +"No boundary picked: pick one above, or paste one drawn elsewhere below." }
                }
                label {
                    +"Or a drawn boundary (GeoJSON Polygon or MultiPolygon, used only with nothing picked) "
                    textArea(rows = "4") { attributes["name"] = "boundary" }
                }
                label {
                    +"Boundary name "
                    textInput(name = "boundaryName") { value = picked?.choice?.name ?: e.jurisdiction.orEmpty() }
                }
                label {
                    +"Boundary source "
                    textInput(name = "boundarySource") { value = picked?.choice?.source.orEmpty() }
                }
            }
            seen(e)
        }
    }

    /** Finds staged boundaries by name and draws each, so an operator can pick the one the application's jurisdiction names. */
    private fun FlowContent.boundaryPicker(e: StewardshipEntry, picker: BoundaryPicker) {
        h2 { +"Boundary" }
        form(action = "/admin/$path/club", method = FormMethod.get, classes = "filters") {
            hiddenInput(name = "did") { value = e.club }
            label {
                +"Find a boundary by name "
                textInput(name = QUERY) { value = picker.query }
            }
            button(type = ButtonType.submit) { +"Find" }
        }
        picker.picked?.let { picked ->
            div(classes = "boundary-picked") {
                outline(picked.shape, PICKED_SIZE)
                p {
                    +"${picked.choice.name} (${picked.choice.kind}) "
                    a(href = osmBox(picked.choice.box)) { +"open on a map" }
                }
            }
        }
        when {
            picker.query.isEmpty() -> p(classes = "muted") { +"Give a name to find a boundary." }
            picker.found.isEmpty() -> p(classes = "muted") { +"No staged boundary is named like \"${picker.query}\"." }
            else ->
                dataTable(listOf("Name", "Kind", "Source", "")) {
                    picker.found.forEach { choice ->
                        tr {
                            td { +choice.name }
                            td { +choice.kind }
                            td { +choice.source }
                            td {
                                if (choice.id == picker.picked?.choice?.id) +"picked"
                                else a(href = pickHref(e.club, picker.query, choice.id)) { +"Pick" }
                            }
                        }
                    }
                }
        }
    }

    private fun pickHref(club: String, query: String, id: String): String =
        "/admin/$path/club?did=${club.encodeURLParameter()}&$QUERY=${query.encodeURLParameter()}&$PICK=${id.encodeURLParameter()}"

    /** The boundary's outer rings in an SVG, styled by `admin.css`; the path holds only numbers and path commands. */
    private fun FlowContent.outline(shape: Boundary, size: Int) {
        span {
            unsafe {
                +("""<svg class="boundary-outline" viewBox="0 0 $size $size" width="$size" height="$size" role="img" """ +
                    """aria-label="Boundary outline"><path d="${shape.outline(size)}"/></svg>""")
            }
        }
    }

    private fun FlowContent.organizationActions(admin: Admin, e: StewardshipEntry) {
        if (e.state == ClubStewardshipState.WAITING_FOR_CLUB) {
            actionForm("/admin/$path/confirm-club", "Confirm the new club", admin.csrfToken, OUTCOME, target = e.org) {
                p { +"${e.actingClub} now acts for ${e.orgHandle}. Its grant counts for nothing until confirmed." }
            }
        }
        if (e.organization) {
            actionForm("/admin/$path/class", "Set class", admin.csrfToken, OUTCOME, target = e.org) {
                label {
                    +"Class (government, education, or auto for the domain's own) "
                    textInput(name = "class") { value = e.orgClass?.takeIf { it.source == "operator" }?.value ?: "auto" }
                }
            }
        }
        actionForm("/admin/$path/reject", "Reject", admin.csrfToken, OUTCOME, target = e.club, confirm = "Reject this application?") {
            seen(e)
        }
        actionForm("/admin/$path/suspend", "Suspend", admin.csrfToken, OUTCOME, target = e.club, confirm = "Suspend this stewardship?") {
            seen(e)
        }
    }

    private fun organizationOf(e: StewardshipEntry): String =
        when {
            !e.organization -> "no"
            e.org == e.club -> "itself (${e.orgKind})"
            else -> "${e.orgHandle} (${e.org}, ${e.orgKind})"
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
                    li { segmentLink(uri) }
                }
            }
        }
    }

    private fun osmBox(box: StewardBox): String {
        fun deg(e7: Int) = "%.5f".format(Locale.ROOT, e7.e7ToDegrees())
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

    /** The picker's search, what it found and what was picked, read before the page draws. */
    private class BoundaryPicker(val query: String, val found: List<BoundaryChoice>, val picked: PickedBoundary?)

    companion object {
        private const val OUTCOME = "steward-outcome"
        private const val SEEN = "seen"
        private const val QUERY = "boundaryQuery"
        private const val PICK = "boundaryPick"
        private const val PICKED_SIZE = 240
        private const val BOX_PARTS = 4

        /** A box posted as four whole numbers, else null. */
        fun boxOf(text: String): StewardBox? {
            val parts = text.split(',').map { it.trim().toIntOrNull() }
            if (parts.size != BOX_PARTS || parts.any { it == null }) return null
            val (minLat, minLng, maxLat, maxLng) = parts.map { checkNotNull(it) }
            return StewardBox(minLat, minLng, maxLat, maxLng).takeIf { it.isSound }
        }

        /** The Stewards page's tile: applications waiting for a decision. */
        fun tilesOf(waiting: Int): List<Tile> =
            listOf(Tile("Stewardship applications", "$waiting", if (waiting > 0) TileStatus.Warn else TileStatus.Ok, "/admin/stewards"))
    }
}
