package io.github.solcott.activitytracker.data.moderation

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.xrpc.atprotoProxy
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.atproto.CreateReport
import io.github.solcott.activitytracker.lexicon.atproto.ReportSubject

/**
 * Sends reports to the app's labeler: `createReport` to the athlete's own PDS with `atproto-proxy: <labelerDid>#atproto_labeler`, which
 * forwards it with service auth of its own. Nothing is stored locally.
 */
@SingleIn(SessionScope::class)
@Inject
class ReportRepository(private val clients: SessionClients) {
    /** Whether a labeler is configured; without one the app offers no Report. */
    val canReport: Boolean
        get() = clients.labelerDid != null

    /**
     * Reports [target] for [reason] with [note] (trimmed, at most [ReportLimits.MAX_NOTE_LENGTH]). Refuses ([IllegalArgumentException]) a
     * [ReportReason.OTHER] without a note, the athlete's own content, and any report when no labeler is configured
     * ([IllegalStateException]).
     */
    suspend fun report(target: ReportTarget, reason: ReportReason, note: String = "") {
        val labeler = checkNotNull(clients.labelerDid) { "No labeler is configured" }
        val text = note.trim().take(ReportLimits.MAX_NOTE_LENGTH)
        require(!reason.requiresNote || text.isNotEmpty()) { "A report for another reason needs a note" }
        require(target.author != clients.did) { "Athletes can't report themselves" }
        val input = CreateReport.Input(reason.reasonType, subjectOf(target), reasonText(target, text))
        clients.pds.procedure(CreateReport.method, input, atprotoProxy(labeler, LABELER_SERVICE))
    }

    companion object {
        private const val LABELER_SERVICE = "atproto_labeler"

        internal fun subjectOf(target: ReportTarget): ReportSubject =
            when (target) {
                is ReportTarget.Activity -> ReportSubject.Record(target.uri, target.cid)
                is ReportTarget.Photo -> subjectOf(target.activity)
                is ReportTarget.Comment -> ReportSubject.Record(target.uri, target.cid)
                is ReportTarget.Post -> ReportSubject.Record(target.uri, target.cid)
                is ReportTarget.TrailReport -> ReportSubject.Record(target.uri, target.cid)
                is ReportTarget.ClubThread -> ReportSubject.Record(target.uri, target.cid)
                is ReportTarget.TrailPhoto -> subjectOf(target.report)
                is ReportTarget.Account -> ReportSubject.Repo(target.did)
            }

        /** The note, led for a photo by which one it is (1-based, as the gallery counts). */
        internal fun reasonText(target: ReportTarget, note: String): String? =
            when (target) {
                is ReportTarget.Photo -> listOf("Photo ${target.position}", note).filter(String::isNotEmpty).joinToString("\n\n")
                is ReportTarget.TrailPhoto -> listOf("Photo ${target.position}", note).filter(String::isNotEmpty).joinToString("\n\n")
                else -> note.ifEmpty { null }
            }
    }
}
