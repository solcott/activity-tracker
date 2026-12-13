package io.github.solcott.activitytracker.appview.admin

import io.github.solcott.activitytracker.lexicon.app.VouchStatus
import io.ktor.http.encodeURLParameter
import kotlin.time.Instant
import kotlinx.html.FlowContent
import kotlinx.html.a
import kotlinx.html.p
import kotlinx.html.td
import kotlinx.html.tr

// How the admin site draws vouches (clubs/delegated-verification): public identifiers, handles, names shown, kinds, relations, statuses
// and dates only.

/** [rows] as a table, naming the subject ([bySubject]) or the author of each, with its status as a badge. */
internal fun FlowContent.vouchTable(rows: List<VouchRow>, now: Instant, bySubject: Boolean, empty: String) {
    if (rows.isEmpty()) {
        p { +empty }
        return
    }
    dataTable(listOf(if (bySubject) "Organization" else "Vouched by", "Kind", "Relation", "May vouch for", "Under", "Status", "When")) {
        rows.forEach { row ->
            tr {
                td {
                    if (bySubject) +"${row.subjectName ?: "—"} (@${row.subjectHandle})"
                    else a(href = verifierHref(row.author)) { +"@${row.authorHandle}" }
                }
                td { +row.kind }
                td { +row.relation }
                td { +row.mayVouch.sorted().joinToString().ifEmpty { "—" } }
                td { +(row.root ?: "—") }
                td { vouchStatus(row.status) }
                timeCell(instantOfMs(row.createdAt), now)
            }
        }
    }
}

/** A vouch's status: counted, paused (it stopped matching its subject) or not counted, with the reason. */
internal fun FlowContent.vouchStatus(status: String) {
    when (status) {
        VouchStatus.COUNTED -> badge("counted", TileStatus.Ok)
        VouchStatus.RENAMED,
        VouchStatus.HANDLE_CHANGED,
        VouchStatus.KIND_CHANGED -> badge("paused: $status", TileStatus.Warn)
        else -> badge(status, TileStatus.Bad)
    }
}

/** A trusted verifier's page, or any author's vouches there. */
internal fun verifierHref(did: String): String = "/admin/verifiers/one?did=${did.encodeURLParameter()}"
