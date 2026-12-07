package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.StewardshipApplications
import io.github.solcott.activitytracker.appview.db.StewardshipSubjects
import io.github.solcott.activitytracker.appview.db.Stewardships
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.decodeStringList
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipApplicationRecord
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipState
import kotlin.time.Clock
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert

/** An application or stewardship as the review queue lists it: identifiers, state, times and the club's own text for operators. */
data class StewardshipEntry(
    val club: String,
    val handle: String,
    /** The club's handle as its own domain, while it is one. */
    val domain: String?,
    val organization: Boolean,
    /** The derived state ([stewardshipStanding]). */
    val state: String,
    val appliedAt: Long?,
    val decidedAt: Long?,
    val decidedBy: String?,
    val domainFailingSince: Long?,
    /** The application's text, written for operators to read (clubs/trail-stewards). */
    val about: String?,
    val relationship: String?,
    val contact: String?,
    val askedSubjects: List<String>,
    val askedArea: StewardBox?,
    val approvedSubjects: List<String>,
    val approvedArea: StewardBox?,
)

/** What an operator's decision did. */
sealed interface StewardshipDecision {
    data object Done : StewardshipDecision

    /** Refused with a short fixed [reason] and a [message] for the operator. */
    data class Refused(val reason: String, val message: String) : StewardshipDecision
}

/**
 * Operators' decisions on stewardships (clubs/trail-stewards, admin/segment-tools): approve (or narrow, approving again with fewer trails
 * or a smaller box), reject and suspend. Operator data like segment pins: each decision records who made it and when, and the admin site
 * audits the action itself.
 */
class StewardshipDecisions(private val db: Database, private val domains: ClubDomains, private val clock: Clock = Clock.System) {
    /** Open applications first (oldest first), then every decided stewardship. */
    suspend fun entries(): List<StewardshipEntry> = db.tx {
        val now = clock.now().toEpochMilliseconds()
        val clubs =
            (StewardshipApplications.select(StewardshipApplications.clubDid).map { it[StewardshipApplications.clubDid] } +
                    Stewardships.select(Stewardships.clubDid).map { it[Stewardships.clubDid] })
                .distinct()
        clubs
            .mapNotNull { entryOf(it, now) }
            .sortedWith(compareBy<StewardshipEntry> { it.state != ClubStewardshipState.WAITING }.thenBy { it.appliedAt ?: Long.MAX_VALUE })
    }

    /** [club]'s entry, or null with neither an application nor a decision. */
    suspend fun entry(club: String): StewardshipEntry? = db.tx { entryOf(club, clock.now().toEpochMilliseconds()) }

    private fun JdbcTransaction.entryOf(club: String, now: Long): StewardshipEntry? {
        val standing = stewardshipStanding(club, now) ?: return null
        val clubRow = Clubs.select(Clubs.handle, Clubs.kind).where { Clubs.did eq club }.singleOrNull()
        val application = StewardshipApplications.selectAll().where { StewardshipApplications.clubDid eq club }.singleOrNull()
        val decision = Stewardships.selectAll().where { Stewardships.clubDid eq club }.singleOrNull()
        val handle = clubRow?.get(Clubs.handle) ?: "handle.invalid"
        return StewardshipEntry(
            club,
            handle = handle,
            domain = domains.of(handle),
            organization = clubRow?.get(Clubs.kind) == ClubKind.ORGANIZATION,
            state = standing.state,
            appliedAt = standing.appliedAt,
            decidedAt = decision?.get(Stewardships.decidedAt),
            decidedBy = decision?.get(Stewardships.decidedBy),
            domainFailingSince = standing.domainFailingSince,
            about = application?.get(StewardshipApplications.about),
            relationship = application?.get(StewardshipApplications.relationship),
            contact = application?.get(StewardshipApplications.contact),
            askedSubjects = application?.let { decodeStringList(it[StewardshipApplications.subjects]) }.orEmpty(),
            askedArea = application?.let(::applicationArea),
            approvedSubjects =
                if (decision == null) emptyList()
                else
                    StewardshipSubjects.select(StewardshipSubjects.subjectUri)
                        .where { StewardshipSubjects.clubDid eq club }
                        .orderBy(StewardshipSubjects.subjectUri to SortOrder.ASC)
                        .map { it[StewardshipSubjects.subjectUri] },
            approvedArea =
                decision?.let {
                    StewardBox.of(
                        it[Stewardships.areaMinLat],
                        it[Stewardships.areaMinLng],
                        it[Stewardships.areaMaxLat],
                        it[Stewardships.areaMaxLng],
                    )
                },
        )
    }

    private fun applicationArea(row: ResultRow) =
        StewardBox.of(
            row[StewardshipApplications.areaMinLat],
            row[StewardshipApplications.areaMinLng],
            row[StewardshipApplications.areaMaxLat],
            row[StewardshipApplications.areaMaxLng],
        )

    /**
     * Approves [club]'s application by [operator], over [subjects] and [area] (null: as asked; [noArea] approves no box at all), so
     * narrowing is approving again with less. Refused unless it's an organization whose handle is a verified domain of its own, with an
     * application, and every subject a path or segment URI it asked for (an area within the one asked for); and, given [seen] (the
     * application's `indexed_at` the operator read), refused as `changed` when the club has applied again since. An approval already
     * running keeps its start, which decides which steward holds a trail two cover.
     */
    @Suppress("LongParameterList", "CyclomaticComplexMethod") // One refusal per rule.
    suspend fun approve(
        club: String,
        subjects: List<String>?,
        area: StewardBox?,
        operator: String,
        noArea: Boolean = false,
        seen: Long? = null,
    ): StewardshipDecision = db.tx {
        val now = clock.now().toEpochMilliseconds()
        val clubRow =
            Clubs.select(Clubs.handle, Clubs.kind).where { Clubs.did eq club }.singleOrNull()
                ?: return@tx StewardshipDecision.Refused("not-found", "No indexed club $club.")
        if (clubRow[Clubs.kind] != ClubKind.ORGANIZATION) {
            return@tx StewardshipDecision.Refused("not-organization", "$club isn't an organization club.")
        }
        if (domains.of(clubRow[Clubs.handle]) == null) {
            return@tx StewardshipDecision.Refused("no-domain", "$club's handle isn't a verified domain of its own.")
        }
        val application =
            StewardshipApplications.selectAll().where { StewardshipApplications.clubDid eq club }.singleOrNull()
                ?: return@tx StewardshipDecision.Refused("no-application", "$club has no application.")
        if (seen != null && application[StewardshipApplications.indexedAt] != seen) return@tx changed(club)
        val asked = decodeStringList(application[StewardshipApplications.subjects]).orEmpty()
        val askedArea = applicationArea(application)
        val chosen = subjects ?: asked
        val outside = chosen.filter { it !in asked }
        if (outside.isNotEmpty())
            return@tx StewardshipDecision.Refused("not-asked", "Not asked for: ${outside.take(NAMED_OUTSIDE).joinToString()}.")
        if (noArea && area != null) return@tx StewardshipDecision.Refused("invalid", "Give a box or no box, not both.")
        val box = if (noArea) null else area ?: askedArea
        if (area != null && (askedArea == null || !askedArea.holds(area))) {
            return@tx StewardshipDecision.Refused("not-asked", "The box isn't within the one asked for.")
        }
        if (chosen.isEmpty() && box == null) return@tx StewardshipDecision.Refused("empty", "Approve at least one trail or a box.")
        val previous = Stewardships.selectAll().where { Stewardships.clubDid eq club }.singleOrNull()
        val running = previous?.takeIf { it[Stewardships.state] == ClubStewardshipState.APPROVED }
        Stewardships.upsert {
            it[clubDid] = club
            it[state] = ClubStewardshipState.APPROVED
            it[areaMinLat] = box?.minLat
            it[areaMinLng] = box?.minLng
            it[areaMaxLat] = box?.maxLat
            it[areaMaxLng] = box?.maxLng
            it[applicationIndexedAt] = application[StewardshipApplications.indexedAt]
            it[decidedAt] = now
            it[decidedBy] = operator
            it[approvedAt] = running?.get(Stewardships.approvedAt) ?: now
            it[domainFailingSince] = null
        }
        replaceSubjects(club, chosen)
        StewardshipDecision.Done
    }

    /** Rejects [club]'s application, or ends its stewardship as rejected; a later application reads as waiting again. */
    suspend fun reject(club: String, operator: String, seen: Long? = null): StewardshipDecision =
        end(club, ClubStewardshipState.REJECTED, operator, seen)

    /** Suspends [club]'s approved stewardship: its updates count for nothing until an operator approves it again. */
    suspend fun suspend(club: String, operator: String, seen: Long? = null): StewardshipDecision =
        end(club, ClubStewardshipState.SUSPENDED, operator, seen)

    /**
     * [club]'s decision as [to]; given [seen], refused as `changed` when the application it would decide isn't the one the operator read.
     */
    private suspend fun end(club: String, to: String, operator: String, seen: Long?): StewardshipDecision = db.tx {
        val now = clock.now().toEpochMilliseconds()
        val application =
            StewardshipApplications.select(StewardshipApplications.indexedAt)
                .where { StewardshipApplications.clubDid eq club }
                .singleOrNull()
                ?.get(StewardshipApplications.indexedAt)
        val previous = Stewardships.selectAll().where { Stewardships.clubDid eq club }.singleOrNull()
        if (to == ClubStewardshipState.SUSPENDED && previous?.get(Stewardships.state) != ClubStewardshipState.APPROVED) {
            return@tx StewardshipDecision.Refused("not-approved", "$club has no approved stewardship to suspend.")
        }
        val decided =
            application
                ?: previous?.get(Stewardships.applicationIndexedAt)
                ?: return@tx StewardshipDecision.Refused("no-application", "$club has no application.")
        if (seen != null && decided != seen) return@tx changed(club)
        Stewardships.upsert {
            it[clubDid] = club
            it[state] = to
            it[areaMinLat] = null
            it[areaMinLng] = null
            it[areaMaxLat] = null
            it[areaMaxLng] = null
            it[applicationIndexedAt] = decided
            it[decidedAt] = now
            it[decidedBy] = operator
            it[approvedAt] = null
            it[domainFailingSince] = previous?.get(Stewardships.domainFailingSince)
        }
        replaceSubjects(club, emptyList())
        StewardshipDecision.Done
    }

    private fun changed(club: String) =
        StewardshipDecision.Refused("changed", "$club applied again since this page was loaded: reload it and decide again.")

    private fun JdbcTransaction.replaceSubjects(club: String, subjects: List<String>) {
        StewardshipSubjects.deleteWhere { clubDid eq club }
        StewardshipSubjects.batchInsert(subjects.filter(::isTrailSubject).distinct()) { subject ->
            this[StewardshipSubjects.clubDid] = club
            this[StewardshipSubjects.subjectUri] = subject
        }
    }

    companion object {
        /** Whether [uri] names a path or a segment. */
        fun isTrailSubject(uri: String): Boolean =
            runCatching { AtUri(uri) }.getOrNull()?.let { it.collection in setOf(Nsid.FEED_PATH, Nsid.FEED_SEGMENT) && it.rkey != null } ==
                true

        /** The most subjects one approval names, as an application may ask for. */
        val MAX_SUBJECTS = ClubStewardshipApplicationRecord.MAX_SUBJECTS
    }
}

/** How many subjects outside the application a refusal names. */
private const val NAMED_OUTSIDE = 3
