package io.github.solcott.activitytracker.appview.admin

import io.github.solcott.activitytracker.appview.api.NameReserved
import io.github.solcott.activitytracker.appview.db.NameReservationOwners
import io.github.solcott.activitytracker.appview.identity.IdentityOperations
import io.github.solcott.activitytracker.appview.identity.Reservation
import io.github.solcott.activitytracker.appview.identity.ReservationOwner
import io.ktor.http.encodeURLParameter
import kotlin.time.Instant
import kotlinx.html.FlowContent
import kotlinx.html.a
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
import org.jetbrains.exposed.v1.jdbc.Database

/**
 * The reserved names page (admin/account-tools "Reserved names page"): each reservation with its variants, owners and notes, the accounts
 * and clubs whose names it withholds now, and the accounts a trusted verifier verified under its name that don't own it, which an operator
 * can add as owners. An operator adds, edits and removes reservations, variants and owners. A new reservation's form takes `name` and
 * `owner` from the query, so the Stewards page can open it filled in.
 */
@Suppress("TooManyFunctions") // One renderer per part of the page.
class ReservedNamesPage(private val db: Database, private val operations: IdentityOperations) : AdminPage {
    override val path = "names"
    override val title = "Reserved names"

    override fun AdminRoutes.install() {
        get(path) {
            val reservations = operations.reservations()
            val csrf = admin.operatorCsrf
            val name = call.request.queryParameters["name"].orEmpty()
            val owner = call.request.queryParameters["owner"].orEmpty()
            page(title) {
                if (csrf != null) outcome(OUTCOME)
                list(reservations)
                if (csrf != null) reserveForm(csrf, name, owner)
            }
        }
        get("$path/{id}") {
            val reservation = call.parameters["id"]?.toLongOrNull()?.let { id -> operations.reservations().firstOrNull { it.id == id } }
            if (reservation == null) return@get page(title) { p { +"No such reservation." } }
            val withheld = IdentityAdminQueries.withheld(db, reservation)
            val suggested = IdentityAdminQueries.suggestedOwners(db, reservation)
            val vouched = VouchAdminQueries.vouchedOwners(db, reservation)
            val csrf = admin.operatorCsrf
            val now = now
            page("Reserved: ${reservation.name}") {
                if (csrf != null) outcome(OUTCOME)
                details(reservation, csrf)
                h2 { +"Withheld now" }
                withheldList(withheld)
                h2 { +"Owning through a vouch" }
                vouchedList(vouched)
                h2 { +"Suggested owners" }
                suggestedList(reservation, suggested, csrf, now)
            }
        }
        actions()
    }

    @Suppress("CyclomaticComplexMethod") // One branch per action.
    private fun AdminRoutes.actions() {
        action("$path/reserve", "names.reserve") {
            val name = params["name"]?.trim()?.takeIf { it.isNotEmpty() } ?: return@action noName()
            val owners = lines(params["owners"]).map { ReservationOwner.parse(it) ?: return@action badOwner(it) }
            val id = operations.reserve(name, lines(params["variants"]), owners, params["notes"], admin.did)
            ActionResult("Reserved $name.", detail = "reservation $id")
        }
        action("$path/edit", "names.edit") {
            val id = idOf(target) ?: return@action notFound()
            val name = params["name"]?.trim()?.takeIf { it.isNotEmpty() } ?: return@action noName()
            if (operations.edit(id, name, params["notes"], admin.did)) ActionResult("Saved.") else notFound()
        }
        action("$path/remove", "names.remove") {
            val id = idOf(target) ?: return@action notFound()
            if (operations.unreserve(id)) ActionResult("Removed the reservation.") else notFound()
        }
        action("$path/variant/add", "names.addVariant") {
            val id = idOf(target) ?: return@action notFound()
            val name = params["variant"]?.trim()?.takeIf { it.isNotEmpty() } ?: return@action noName()
            if (operations.addVariant(id, name, admin.did)) ActionResult("Added $name.") else unchanged()
        }
        action("$path/variant/remove", "names.removeVariant") {
            val id = idOf(target) ?: return@action notFound()
            val name = params["variant"].orEmpty()
            if (operations.removeVariant(id, name, admin.did)) ActionResult("Removed $name.") else unchanged()
        }
        action("$path/owner/add", "names.addOwner") {
            val id = idOf(target) ?: return@action notFound()
            val text = params["owner"].orEmpty()
            val owner = ReservationOwner.parse(text) ?: return@action badOwner(text)
            if (operations.addOwner(id, owner, admin.did)) ActionResult("Added ${owner.value} as an owner.") else unchanged()
        }
        action("$path/owner/remove", "names.removeOwner") {
            val id = idOf(target) ?: return@action notFound()
            val text = params["owner"].orEmpty()
            val owner = ReservationOwner.parse(text) ?: return@action badOwner(text)
            if (operations.removeOwner(id, owner, admin.did)) ActionResult("Removed ${owner.value}.") else unchanged()
        }
    }

    private fun FlowContent.list(reservations: List<Reservation>) {
        if (reservations.isEmpty()) {
            p { +"No name is reserved." }
            return
        }
        dataTable(listOf("Name", "Variants", "Owners", "Notes"), numeric = setOf("Variants", "Owners")) {
            reservations.forEach { r ->
                tr {
                    td { a(href = "/admin/$path/${r.id}") { +r.name } }
                    num(r.variants.size)
                    num(r.ownerDids.size + r.ownerDomains.size + r.ownerVerifiers.size)
                    td { +r.notes.orEmpty() }
                }
            }
        }
    }

    private fun FlowContent.reserveForm(csrf: String, name: String, owner: String) {
        h2 { +"Reserve a name" }
        actionForm("/admin/$path/reserve", "Reserve", csrf, OUTCOME) {
            label {
                +"Name "
                textInput(name = "name") {
                    required = true
                    value = name
                }
            }
            label {
                +"Variants (one a line) "
                textArea(rows = "3") { attributes["name"] = "variants" }
            }
            label {
                +"Owners: DIDs, domains or verifier:<DID> for a trusted verifier's vouches, one a line "
                textArea(rows = "3") {
                    attributes["name"] = "owners"
                    +owner
                }
            }
            label {
                +"Notes "
                textArea(rows = "2") { attributes["name"] = "notes" }
            }
        }
    }

    private fun FlowContent.details(r: Reservation, csrf: String?) {
        stats {
            stat("Name", r.name)
            stat("Notes", r.notes ?: "—")
        }
        h2 { +"Variants" }
        if (r.variants.isEmpty()) p { +"None." }
        ul {
            r.variants.forEach { variant ->
                li {
                    +variant
                    if (csrf != null) {
                        actionForm("/admin/$path/variant/remove", "Remove", csrf, OUTCOME, target = "${r.id}", inline = true) {
                            hiddenInput(name = "variant") { value = variant }
                        }
                    }
                }
            }
        }
        h2 { +"Owners" }
        val owners =
            r.ownerDids.map { ReservationOwner(NameReservationOwners.KIND_DID, it) } +
                r.ownerDomains.map { ReservationOwner(NameReservationOwners.KIND_DOMAIN, it) } +
                r.ownerVerifiers.map { ReservationOwner(NameReservationOwners.KIND_VERIFIER, it) }
        if (owners.isEmpty()) p { +"None: every account and club using this name shows without it." }
        ul {
            owners.forEach { owner ->
                li {
                    +"${owner.value} (${owner.kind})"
                    if (csrf != null) {
                        actionForm("/admin/$path/owner/remove", "Remove", csrf, OUTCOME, target = "${r.id}", inline = true) {
                            hiddenInput(name = "owner") { value = owner.written }
                        }
                    }
                }
            }
        }
        if (csrf != null) editForms(r, csrf)
    }

    private fun FlowContent.editForms(r: Reservation, csrf: String) {
        actionForm("/admin/$path/variant/add", "Add variant", csrf, OUTCOME, target = "${r.id}") {
            label {
                +"Variant "
                textInput(name = "variant") { required = true }
            }
        }
        actionForm("/admin/$path/owner/add", "Add owner", csrf, OUTCOME, target = "${r.id}") {
            label {
                +"DID, domain or verifier:<DID> "
                textInput(name = "owner") { required = true }
            }
        }
        h2 { +"Edit" }
        actionForm("/admin/$path/edit", "Save", csrf, OUTCOME, target = "${r.id}") {
            label {
                +"Name "
                textInput(name = "name") {
                    required = true
                    value = r.name
                }
            }
            label {
                +"Notes "
                textArea(rows = "2") {
                    attributes["name"] = "notes"
                    +r.notes.orEmpty()
                }
            }
        }
        actionForm(
            "/admin/$path/remove",
            "Remove reservation",
            csrf,
            OUTCOME,
            target = "${r.id}",
            confirm = "Remove the reservation of ${r.name}? Every name it withholds shows again.",
        )
    }

    private fun FlowContent.withheldList(rows: List<WithheldRow>) {
        if (rows.isEmpty()) {
            p { +"No account or club is withheld by it." }
            return
        }
        dataTable(listOf("Handle", "DID", "Kind", "Withheld")) {
            rows.forEach { row ->
                tr {
                    td {
                        if (row.club) +row.handle else a(href = "/admin/accounts/${row.did.encodeURLParameter()}") { +row.handle }
                    }
                    td { +row.did }
                    td { +if (row.club) "club" else "account" }
                    td { badge(if (row.nameReserved == NameReserved.NAME) "name" else "handle marked", TileStatus.Warn) }
                }
            }
        }
        if (rows.size >= IdentityAdminQueries.LISTED) p(classes = "muted") { +"The first ${IdentityAdminQueries.LISTED} shown." }
    }

    /** The accounts and clubs a verifier owner's counted vouch makes owners (clubs/delegated-verification). */
    private fun FlowContent.vouchedList(rows: List<VouchedOwner>) {
        if (rows.isEmpty()) {
            p { +"No account or club owns it through a verifier's vouch." }
            return
        }
        dataTable(listOf("Handle", "DID", "Through")) {
            rows.forEach { row ->
                tr {
                    td { +row.handle }
                    td { +row.did }
                    td { +"${row.verifier}'s vouch" }
                }
            }
        }
    }

    private fun FlowContent.suggestedList(r: Reservation, rows: List<SuggestedOwner>, csrf: String?, now: Instant) {
        if (rows.isEmpty()) {
            p { +"No account verified under this name is left out." }
            return
        }
        dataTable(listOf("Handle", "DID", "Verified by", "When", "")) {
            rows.forEach { row ->
                tr {
                    td { +row.handle }
                    td { +row.did }
                    td { +row.verifier }
                    timeCell(instantOfMs(row.createdAt), now)
                    td {
                        if (csrf != null) {
                            actionForm("/admin/$path/owner/add", "Add as owner", csrf, OUTCOME, target = "${r.id}", inline = true) {
                                hiddenInput(name = "owner") { value = row.did }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun lines(text: String?): List<String> = text.orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() }

    private fun idOf(text: String?): Long? = text?.trim()?.toLongOrNull()

    private fun noName() = ActionResult.refused("invalid", "Give a name.")

    private fun notFound() = ActionResult.refused("not-found", "No such reservation.")

    private fun unchanged() = ActionResult.refused("unchanged", "Nothing changed.")

    private fun badOwner(text: String) = ActionResult.refused("invalid", "$text is neither a DID, a domain nor verifier:<DID>.")

    companion object {
        private const val OUTCOME = "names-outcome"

        /** The reservation form filled with [name] and [owner], for the Stewards page's Reserve this name. */
        fun reserveHref(name: String, owner: String): String =
            "/admin/names?name=${name.encodeURLParameter()}&owner=${owner.encodeURLParameter()}"
    }
}
