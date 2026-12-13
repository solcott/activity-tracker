package io.github.solcott.activitytracker.appview.admin

import io.github.solcott.activitytracker.appview.identity.IdentityOperations
import io.github.solcott.activitytracker.atproto.identity.isResolvableDid
import io.github.solcott.activitytracker.lexicon.Did
import kotlin.time.Instant
import kotlinx.html.FlowContent
import kotlinx.html.h2
import kotlinx.html.hiddenInput
import kotlinx.html.label
import kotlinx.html.p
import kotlinx.html.td
import kotlinx.html.textInput
import kotlinx.html.tr
import org.jetbrains.exposed.v1.jdbc.Database

/**
 * The trusted outside verifiers page (admin/account-tools "Trusted outside verifiers page"): the accounts whose
 * `app.bsky.graph.verification` records the AppView reads, in the order views list them, each with how many of its verifications it holds
 * and how many count now. An operator adds one by handle or DID with the name views show for it, renames, reorders or removes it; adding
 * one reindexes its verifications, removing one drops them. [resolveHandle] turns a handle into its DID, or null.
 */
class VerifiersPage(
    private val db: Database,
    private val operations: IdentityOperations,
    private val resolveHandle: suspend (String) -> Did?,
) : AdminPage {
    override val path = "verifiers"
    override val title = "Outside verifiers"

    override fun AdminRoutes.install() {
        get(path) {
            val rows = IdentityAdminQueries.verifiers(db)
            val csrf = admin.operatorCsrf
            val now = now
            page(title) {
                if (csrf != null) outcome(OUTCOME)
                list(rows, csrf, now)
                if (csrf != null) addForm(csrf)
            }
        }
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
        action("$path/remove", "verifiers.remove") {
            val did = didOf(target) ?: return@action invalidTarget()
            val dropped = operations.untrustVerifier(did) ?: return@action notTrusted()
            ActionResult("Removed; $dropped verifications dropped.", detail = "$dropped verifications")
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

    private fun FlowContent.list(rows: List<VerifierRow>, csrf: String?, now: Instant) {
        if (rows.isEmpty()) {
            p { +"No outside verifier is trusted. Until one is, no outside verification shows." }
            return
        }
        dataTable(listOf("Shown as", "Handle", "DID", "Stored", "Counted", "Added", ""), numeric = setOf("Stored", "Counted")) {
            rows.forEachIndexed { index, row ->
                tr {
                    td { +row.name }
                    td { +(row.handle ?: "—") }
                    td { +row.did }
                    num(row.stored)
                    num(row.counted)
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
                                confirm = "Stop trusting ${row.name}? Its verifications are dropped.",
                                inline = true,
                            )
                        }
                    }
                }
            }
        }
    }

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
