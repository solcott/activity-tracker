package io.github.solcott.activitytracker.appview.admin

import io.github.solcott.activitytracker.appview.identity.IdentityOperations
import io.github.solcott.activitytracker.appview.identity.TrustedVerifier
import io.github.solcott.activitytracker.appview.identity.VouchRegion
import io.github.solcott.activitytracker.appview.segments.BoundaryCandidateStore
import io.github.solcott.activitytracker.atproto.identity.isResolvableDid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.ktor.http.encodeURLParameter
import kotlin.time.Instant
import kotlinx.html.FlowContent
import kotlinx.html.a
import kotlinx.html.checkBoxInput
import kotlinx.html.h2
import kotlinx.html.hiddenInput
import kotlinx.html.label
import kotlinx.html.p
import kotlinx.html.td
import kotlinx.html.textArea
import kotlinx.html.textInput
import kotlinx.html.tr
import org.jetbrains.exposed.v1.jdbc.Database

/**
 * The trusted outside verifiers page (admin/account-tools "Trusted outside verifiers page"): the accounts whose
 * `app.bsky.graph.verification` records the AppView reads, in the order views list them, each with how many of its verifications it holds
 * and how many count now. An operator adds one by handle or DID with the name views show for it, renames, reorders or removes it; adding
 * one reindexes its verifications, removing one drops them. [resolveHandle] turns a handle into its DID, or null.
 *
 * Each row also says what it counts (clubs/delegated-verification): its outside verifications, its vouches, or both, with the kinds its
 * vouches may cover, its region and its delegation, and warns when its vouches can't count. A verifier's page sets those, each an audited
 * action, and lists its vouches, its delegates and their vouches, each with its status.
 */
@Suppress("TooManyFunctions") // One renderer per part of the list and the verifier's page.
class VerifiersPage(
    private val db: Database,
    private val operations: IdentityOperations,
    /** The staged boundaries a verifier's region is picked from; none offers only a drawn one. */
    private val boundaries: BoundaryCandidateStore? = null,
    private val resolveHandle: suspend (String) -> Did?,
) : AdminPage {
    override val path = "verifiers"
    override val title = "Outside verifiers"

    override fun privacyProbes(subject: String): List<String> = listOf(path, "$path/one?did=${subject.encodeURLParameter()}")

    override fun AdminRoutes.install() {
        get(path) {
            val rows = IdentityAdminQueries.verifiers(db)
            val trusts = operations.verifiers().associateBy { it.did.value }
            val counted = VouchAdminQueries.countedByRoot(db)
            val problems = VouchAdminQueries.rootProblems(db, trusts.filterValues { it.vouchKinds != null }.keys)
            val csrf = admin.operatorCsrf
            val now = now
            page(title) {
                if (csrf != null) outcome(OUTCOME)
                list(rows, trusts, counted, problems, csrf, now)
                if (csrf != null) addForm(csrf)
            }
        }
        get("$path/one") { verifierPage() }
        action("$path/add", "verifiers.add") { add() }
        action("$path/rename", "verifiers.rename") {
            val did = didOf(target) ?: return@action invalidTarget()
            val name = params["name"]?.trim()?.takeIf { it.isNotEmpty() } ?: return@action noName()
            if (operations.renameVerifier(did, name)) ActionResult("Renamed to $name.") else notTrusted()
        }
        action("$path/move", "verifiers.move") {
            val did = didOf(target) ?: return@action invalidTarget()
            val up = params["direction"] == "up"
            if (operations.moveVerifier(did, up)) ActionResult(if (up) "Moved up." else "Moved down.")
            else ActionResult.refused("cannot-move", "It can't move that way.")
        }
        scopeActions()
        action("$path/remove", "verifiers.remove") {
            val did = didOf(target) ?: return@action invalidTarget()
            val dropped = operations.untrustVerifier(did) ?: return@action notTrusted()
            ActionResult("Removed; $dropped verifications dropped.", detail = "$dropped verifications")
        }
    }

    /** What a trust covers (clubs/delegated-verification): whether its outside verifications count, its vouches' scope, and vouches off. */
    private fun AdminRoutes.scopeActions() {
        action("$path/counts-outside", "verifiers.countsOutside") {
            val did = didOf(target) ?: return@action invalidTarget()
            val counts = params["counts"] == "yes"
            if (operations.setCountsOutside(did, counts)) {
                ActionResult(if (counts) "Its outside verifications count." else "Its outside verifications no longer count.")
            } else notTrusted()
        }
        action("$path/vouch-scope", "verifiers.vouchScope") { vouchScope() }
        action("$path/vouches-off", "verifiers.vouchesOff") {
            val did = didOf(target) ?: return@action invalidTarget()
            if (operations.setVouchTrust(did, kinds = null)) ActionResult("Its vouches no longer count.") else notTrusted()
        }
    }

    @Suppress("ReturnCount") // One refusal per missing or unknown field.
    private suspend fun ActionCall.add(): ActionResult {
        val given = params["account"]?.trim()?.removePrefix("@").orEmpty()
        val name = params["name"]?.trim()?.takeIf { it.isNotEmpty() } ?: return noName()
        val did =
            when {
                given.isEmpty() -> return ActionResult.refused("invalid-target", "Give a handle or DID.")
                given.startsWith("did:") -> didOf(given) ?: return invalidTarget()
                else -> resolveHandle(given.lowercase()) ?: return ActionResult.refused("not-found", "No account has the handle $given.")
            }
        audit("did", did.value)
        return if (operations.trustVerifier(did, name, admin.did))
            ActionResult("Trusted ${did.value} as $name; its verifications are reindexing.")
        else ActionResult.refused("exists", "${did.value} is already trusted.")
    }

    @Suppress("LongParameterList") // The rows and what each counts, read before the page draws.
    private fun FlowContent.list(
        rows: List<VerifierRow>,
        trusts: Map<String, TrustedVerifier>,
        counted: Map<String, Int>,
        problems: Map<String, String>,
        csrf: String?,
        now: Instant,
    ) {
        if (rows.isEmpty()) {
            p { +"No outside verifier is trusted. Until one is, no outside verification shows." }
            return
        }
        dataTable(
            listOf("Shown as", "Handle", "DID", "Stored", "Counted", "Vouches", "Vouches counted", "Added", ""),
            numeric = setOf("Stored", "Counted", "Vouches counted"),
        ) {
            rows.forEachIndexed { index, row ->
                val trust = trusts[row.did]
                tr {
                    td { a(href = verifierHref(row.did)) { +row.name } }
                    td { +(row.handle ?: "—") }
                    td { +row.did }
                    num(row.stored)
                    td {
                        if (trust?.countsOutside == false) badge("off", TileStatus.Warn) else +"${row.counted}"
                    }
                    td {
                        scopeOf(trust)
                        problems[row.did]?.let { problem ->
                            +" "
                            badge(problem, TileStatus.Bad)
                        }
                    }
                    num(counted[row.did] ?: 0)
                    td {
                        at(instantOfMs(row.addedAt), now)
                        +" by ${row.addedBy}"
                    }
                    td {
                        if (csrf != null) {
                            actionForm("/admin/$path/rename", "Rename", csrf, OUTCOME, target = row.did, inline = true) {
                                label {
                                    +"Shown as "
                                    textInput(name = "name") { value = row.name }
                                }
                            }
                            if (index > 0) moveForm(row.did, "up", "Move up", csrf)
                            if (index < rows.lastIndex) moveForm(row.did, "down", "Move down", csrf)
                            actionForm(
                                "/admin/$path/remove",
                                "Remove",
                                csrf,
                                OUTCOME,
                                target = row.did,
                                confirm = "Stop trusting ${row.name}? Its verifications are dropped and its vouches stop counting.",
                                inline = true,
                            )
                        }
                    }
                }
            }
        }
    }

    /** What a trust's vouches cover: off, or its kinds, its delegation and its region. */
    private fun FlowContent.scopeOf(trust: TrustedVerifier?) {
        val kinds = trust?.vouchKinds
        if (kinds == null) {
            +"off"
            return
        }
        +kinds.joinToString().ifEmpty { "no kinds" }
        if (trust.vouchDepth >= 1) +", may delegate"
        +", ${trust.regionName ?: "anywhere"}"
    }

    /** A verifier's page: what it counts, the forms that set it, and its vouches and delegates with their statuses. */
    private suspend fun AdminGet.verifierPage() {
        val did = didOf(call.request.queryParameters["did"])
        val trust = did?.let { d -> operations.verifiers().firstOrNull { it.did == d } }
        val vouches = did?.let { VouchAdminQueries.vouchesBy(db, it.value) }.orEmpty()
        if (did == null || (trust == null && vouches.isEmpty()))
            return page(title) { p { +"No trusted verifier or vouching account has that DID." } }
        val delegates = if (trust != null) VouchAdminQueries.delegatesOf(db, did.value) else emptyList()
        val problem = trust?.takeIf { it.vouchKinds != null }?.let { VouchAdminQueries.rootProblems(db, listOf(did.value))[did.value] }
        val picker = if (trust != null && admin.isOperator) boundaryPickerOf() else null
        val csrf = admin.operatorCsrf
        val now = now
        page(trust?.name ?: did.value) {
            if (csrf != null) outcome(OUTCOME)
            if (trust != null) trustSection(trust, problem, csrf, picker)
            h2 { +"Its vouches" }
            vouchTable(vouches, now, bySubject = true, empty = "It vouched for no organization.")
            if (trust != null) delegatesSection(delegates, now)
        }
    }

    /** The boundary picker's search and pick from the request, when boundaries are staged. */
    private suspend fun AdminGet.boundaryPickerOf(): BoundaryPicker? {
        val staged = boundaries ?: return null
        val query = call.request.queryParameters[BoundaryPicker.QUERY]?.trim().orEmpty()
        return BoundaryPicker(query, staged.search(query), call.request.queryParameters[BoundaryPicker.PICK]?.let { staged.pick(it) })
    }

    /** A trusted verifier's scope at a glance, its problem, and for operators the forms that change it. */
    private fun FlowContent.trustSection(trust: TrustedVerifier, problem: String?, csrf: String?, picker: BoundaryPicker?) {
        val did = trust.did.value
        stats {
            stat("DID", did)
            stat("Outside verifications", if (trust.countsOutside) "count" else "don't count")
            stat("Vouches", trust.vouchKinds?.joinToString()?.ifEmpty { "no kinds" } ?: "off")
            stat("Delegation", if (trust.vouchDepth >= 1) "one level" else "none")
            stat("Region", trust.regionName ?: "anywhere")
        }
        problem?.let { p { badge(it, TileStatus.Bad) } }
        if (csrf != null) scopeForms(trust, csrf, picker)
        picker?.let { found -> boundaryPicker("/admin/$path/one", mapOf("did" to did), found) { id -> pickHref(did, found.query, id) } }
    }

    /** The organizations a root's vouches let vouch in turn, each with its grant's status and its own vouches. */
    private fun FlowContent.delegatesSection(delegates: List<DelegateRow>, now: Instant) {
        h2 { +"Its delegates" }
        if (delegates.isEmpty()) p { +"None: no organization it vouched for may vouch in turn." }
        delegates.forEach { delegate ->
            h2 { +"${delegate.vouch.subjectName ?: "—"} (@${delegate.vouch.subjectHandle})" }
            p {
                +"May vouch for ${delegate.vouch.mayVouch.sorted().joinToString()}; its grant is "
                vouchStatus(delegate.vouch.status)
            }
            vouchTable(delegate.vouches, now, bySubject = true, empty = "It vouched for no organization.")
        }
    }

    /** Whether its outside verifications count, what its vouches cover, and turning them off. */
    private fun FlowContent.scopeForms(trust: TrustedVerifier, csrf: String, picker: BoundaryPicker?) {
        val did = trust.did.value
        actionForm("/admin/$path/counts-outside", "Save", csrf, OUTCOME, target = did) {
            label {
                checkBoxInput(name = "counts") {
                    value = "yes"
                    checked = trust.countsOutside
                }
                +" Its app.bsky.graph.verification records count"
            }
        }
        h2 { +"Vouches" }
        actionForm("/admin/$path/vouch-scope", "Save vouches", csrf, OUTCOME, target = did) {
            p { +"The kinds of organization its vouches count for:" }
            OrganizationKind.all.forEach { kind ->
                label {
                    checkBoxInput(name = "kind.$kind") {
                        value = "yes"
                        checked = trust.vouchKinds?.contains(kind) == true
                    }
                    +" $kind "
                }
            }
            label {
                checkBoxInput(name = "delegate") {
                    value = "yes"
                    checked = trust.vouchDepth >= 1
                }
                +" One level: the organizations it vouches for may vouch for kinds it lets them"
            }
            picker?.picked?.let { picked ->
                hiddenInput(name = BoundaryPicker.PICK) { value = picked.choice.id }
                p { +"Region: ${picked.choice.name}, picked below." }
            }
            label {
                +"Or a drawn region (GeoJSON Polygon or MultiPolygon, used only with nothing picked) "
                textArea(rows = "3") { attributes["name"] = "boundary" }
            }
            label {
                +"Region name "
                textInput(name = "regionName") { value = picker?.picked?.choice?.name ?: trust.regionName.orEmpty() }
            }
            label {
                checkBoxInput(name = "anywhere") { value = "yes" }
                +" Anywhere (drop its region)"
            }
            p(classes = "muted") { +"With no region given and Anywhere unticked, its region stays as it is." }
        }
        if (trust.vouchKinds != null) {
            actionForm(
                "/admin/$path/vouches-off",
                "Turn vouches off",
                csrf,
                OUTCOME,
                target = did,
                confirm = "Stop counting ${trust.name}'s vouches? Every vouch under it, its delegates' too, stops counting.",
            )
        }
    }

    /** Sets what the target's vouches count for: the kinds ticked, one level when asked, and a picked, drawn, kept or no region. */
    @Suppress("ReturnCount", "CyclomaticComplexMethod") // One refusal per malformed field.
    private suspend fun ActionCall.vouchScope(): ActionResult {
        val did = didOf(target) ?: return invalidTarget()
        val trust = operations.verifiers().firstOrNull { it.did == did } ?: return notTrusted()
        val kinds = OrganizationKind.all.filter { params["kind.$it"] == "yes" }.toSet()
        if (kinds.isEmpty()) return ActionResult.refused("invalid", "Tick at least one kind, or turn its vouches off.")
        val depth = if (params["delegate"] == "yes") 1 else 0
        val drawn = params["boundary"]?.trim()?.takeIf { it.isNotEmpty() }
        val pickId = params[BoundaryPicker.PICK]?.trim()?.takeIf { it.isNotEmpty() }
        if (drawn != null && pickId != null) return ActionResult.refused("invalid", "Give a picked region or a drawn one, not both.")
        val picked = pickId?.let { boundaries?.pick(it) ?: return ActionResult.refused("invalid", "No staged boundary $it.") }
        val name = params["regionName"]?.trim()?.takeIf { it.isNotEmpty() }
        val region =
            when {
                picked != null -> VouchRegion(name ?: picked.choice.name, picked.geometry)
                drawn != null -> VouchRegion(name ?: return ActionResult.refused("invalid", "Name the drawn region."), drawn)
                params["anywhere"] == "yes" -> null
                trust.regionGeoJson != null -> VouchRegion(name ?: trust.regionName.orEmpty(), trust.regionGeoJson)
                else -> null
            }
        audit("kinds", kinds.sorted().joinToString(","))
        audit("depth", "$depth")
        audit("region", region?.name ?: "anywhere")
        trust.vouchKinds?.let { audit("previousKinds", it.joinToString(",")) }
        trust.regionName?.let { audit("previousRegion", it) }
        return if (operations.setVouchTrust(did, kinds, depth, region)) {
            ActionResult("Its vouches count for ${kinds.sorted().joinToString()} in ${region?.name ?: "anywhere"}.")
        } else ActionResult.refused("invalid", "That region isn't a GeoJSON Polygon or MultiPolygon.")
    }

    private fun pickHref(did: String, query: String, id: String): String =
        "${verifierHref(did)}&${BoundaryPicker.QUERY}=${query.encodeURLParameter()}&${BoundaryPicker.PICK}=${id.encodeURLParameter()}"

    private fun FlowContent.moveForm(did: String, direction: String, label: String, csrf: String) {
        actionForm("/admin/$path/move", label, csrf, OUTCOME, target = did, inline = true) {
            hiddenInput(name = "direction") { value = direction }
        }
    }

    private fun FlowContent.addForm(csrf: String) {
        h2 { +"Add a verifier" }
        actionForm("/admin/$path/add", "Trust", csrf, OUTCOME) {
            label {
                +"Handle or DID "
                textInput(name = "account") { required = true }
            }
            label {
                +"Shown as "
                textInput(name = "name") { required = true }
            }
        }
    }

    private fun didOf(text: String?): Did? = text?.trim()?.takeIf { isResolvableDid(it) }?.let(::Did)

    private fun invalidTarget() = ActionResult.refused("invalid-target", "That is not a DID.")

    private fun noName() = ActionResult.refused("invalid", "Give the name views show for it.")

    private fun notTrusted() = ActionResult.refused("not-found", "That account isn't a trusted verifier.")

    companion object {
        private const val OUTCOME = "verifier-outcome"
    }
}
