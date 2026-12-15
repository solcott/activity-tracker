package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.ClubTrailUpdateBlobs
import io.github.solcott.activitytracker.appview.db.ClubTrailUpdateSubjects
import io.github.solcott.activitytracker.appview.db.ClubTrailUpdateTags
import io.github.solcott.activitytracker.appview.db.ClubTrailUpdates
import io.github.solcott.activitytracker.appview.db.StewardshipApplications
import io.github.solcott.activitytracker.appview.db.StewardshipSubjects
import io.github.solcott.activitytracker.appview.db.Stewardships
import io.github.solcott.activitytracker.appview.segments.APPLICATION_AREA
import io.github.solcott.activitytracker.appview.segments.StewardBox
import io.github.solcott.activitytracker.appview.segments.isTrailSubject
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipApplicationRecord
import io.github.solcott.activitytracker.lexicon.app.ClubTrailUpdateRecord
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.TrailCondition
import io.github.solcott.activitytracker.lexicon.app.clampText
import io.github.solcott.activitytracker.lexicon.app.effectiveExpiry
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.knownStatus
import kotlin.time.Duration.Companion.days
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.upsert

// Indexing of trail stewards' records (clubs/trail-stewards, segments/trail-updates) from organization clubs' spaces, which the space
// syncer reads with the AppView's app role: `club.trailUpdate` from the club's trails space and `club.stewardshipApplication` from its club
// space, only from the club's own copies. Records are untrusted: decoded with the shared models and held to the lexicons' limits. Whether
// an
// update applies (the club's stewardship covering its subject) is decided when read, so an approval made later needs no reindex.

/** [AtUri]s naming a path or a segment, each kept once, the rest dropped. */
private fun trailSubjects(uris: List<AtUri>, max: Int): List<String> =
    uris.asSequence().filter { isTrailSubject(it) && it.value.length <= MAX_URI_LENGTH }.map { it.value }.distinct().take(max).toList()

/**
 * [club]'s trail update [rkey]. Its subjects are kept only when they name paths or segments, and one naming none is dropped; its expiry is
 * capped at 90 days after it was created; a rewrite keeps its first indexing time, which dates it.
 */
internal fun JdbcTransaction.upsertClubTrailUpdate(club: Did, rkey: String, json: JsonObject, now: Long) {
    val record = AtJson.decodeFromJsonElement(ClubTrailUpdateRecord.serializer(), json)
    val uri = AtUri.of(club, Nsid.CLUB_TRAIL_UPDATE, rkey).value
    val subjects = trailSubjects(record.subjects, ClubTrailUpdateRecord.MAX_SUBJECTS)
    if (subjects.isEmpty()) {
        deleteClubTrailUpdates(listOf(uri))
        return
    }
    val stored = ClubTrailUpdates.select(ClubTrailUpdates.indexedAt).where { ClubTrailUpdates.uri eq uri }.firstOrNull()
    val indexedAt = stored?.get(ClubTrailUpdates.indexedAt) ?: now
    val schedule = scheduleOf(record, indexedAt)
    // A schedule that can't hold (its end not after its start, its start over 90 days ahead) leaves the update without a status.
    val status = record.knownStatus.takeIf { schedule != null }
    val tags = TrailCondition.known(record.conditions.take(ClubTrailUpdateRecord.MAX_CONDITIONS))
    val photos = boundedPhotos(record.images.take(ClubTrailUpdateRecord.MAX_IMAGES)).orEmpty()
    ClubTrailUpdates.upsert {
        it[ClubTrailUpdates.uri] = uri
        it[clubDid] = club.value
        it[ClubTrailUpdates.status] = status
        // A reopening date only means something with closed (the lexicon's `reopensAt`), and an end replaces it.
        it[reopensAt] = record.reopensAt?.toEpochMilliseconds()?.takeIf { status == OfficialTrailState.CLOSED && schedule?.endsAt == null }
        it[startsAt] = schedule?.startsAt.takeIf { status != null }
        it[endsAt] = schedule?.endsAt.takeIf { status != null }
        it[notice] =
            record.notice
                ?.trim()
                ?.let { text -> ActivityRecord.clampText(text, ClubTrailUpdateRecord.MAX_NOTICE_GRAPHEMES) }
                ?.ifEmpty { null }
        it[createdAt] = record.createdAt.toEpochMilliseconds()
        it[expiresAt] = record.effectiveExpiry.toEpochMilliseconds()
        it[ClubTrailUpdates.indexedAt] = indexedAt
    }
    ClubTrailUpdateSubjects.deleteWhere { updateUri eq uri }
    ClubTrailUpdateSubjects.batchInsert(subjects) { subject ->
        this[ClubTrailUpdateSubjects.updateUri] = uri
        this[ClubTrailUpdateSubjects.subjectUri] = subject
    }
    ClubTrailUpdateTags.deleteWhere { updateUri eq uri }
    ClubTrailUpdateTags.batchInsert(tags) { tag ->
        this[ClubTrailUpdateTags.updateUri] = uri
        this[ClubTrailUpdateTags.tag] = tag
    }
    replacePhotos(ClubTrailUpdateBlobs, uri, club.value, photos)
}

/** An update's schedule as stored: its start and end, each null when absent (or both, for an update without one). */
private data class UpdateSchedule(val startsAt: Long?, val endsAt: Long?)

/**
 * [record]'s schedule (segments/trail-updates): a start (absent: [indexedAt] when read) and an explicit end, capped at the expiry (absent:
 * stored null, so a closed update keeps its `reopensAt`; the window then ends at the expiry); null when it can't hold, the end (or expiry)
 * not after the start or the start more than [MAX_SCHEDULE_LEAD] after it was created, so the update sets no status. An update without
 * either is unscheduled.
 */
private fun scheduleOf(record: ClubTrailUpdateRecord, indexedAt: Long): UpdateSchedule? {
    val starts = record.startsAt?.toEpochMilliseconds()
    val ends = record.endsAt?.toEpochMilliseconds()
    if (starts == null && ends == null) return UpdateSchedule(null, null)
    val expiry = record.effectiveExpiry.toEpochMilliseconds()
    val end = ends?.let { minOf(it, expiry) }
    val tooFar = starts != null && starts > record.createdAt.toEpochMilliseconds() + MAX_SCHEDULE_LEAD.inWholeMilliseconds
    return UpdateSchedule(starts, end).takeIf { !tooFar && (end ?: expiry) > (starts ?: indexedAt) }
}

/** How far ahead of its posting an update's status may be scheduled to start. */
private val MAX_SCHEDULE_LEAD = 90.days

/** Deleted trail updates, with their subjects, tags and photos. */
internal fun JdbcTransaction.deleteClubTrailUpdates(uris: Collection<String>) {
    if (uris.isEmpty()) return
    ClubTrailUpdateSubjects.deleteWhere { updateUri inList uris }
    ClubTrailUpdateTags.deleteWhere { updateUri inList uris }
    ClubTrailUpdateBlobs.deleteWhere { updateUri inList uris }
    ClubTrailUpdates.deleteWhere { ClubTrailUpdates.uri inList uris }
}

internal fun JdbcTransaction.deleteClubTrailUpdate(club: Did, rkey: String) =
    deleteClubTrailUpdates(listOf(AtUri.of(club, Nsid.CLUB_TRAIL_UPDATE, rkey).value))

/** The rkeys of [club]'s trail updates indexed from its trails space. */
internal fun JdbcTransaction.clubTrailUpdateRkeys(club: Did): Set<String> =
    ClubTrailUpdates.select(ClubTrailUpdates.uri)
        .where { ClubTrailUpdates.clubDid eq club.value }
        .mapNotNull { AtUri(it[ClubTrailUpdates.uri]).rkey }
        .toSet()

/** The jurisdiction [record] names, held to its limit; null when blank. */
private fun jurisdictionOf(record: ClubStewardshipApplicationRecord): String? =
    record.jurisdiction
        ?.trim()
        ?.let { ActivityRecord.clampText(it, ClubStewardshipApplicationRecord.MAX_JURISDICTION_GRAPHEMES) }
        ?.ifEmpty { null }

/**
 * [club]'s stewardship application. A rewrite that changes anything applies again, from now; one that changes nothing (a replayed sync)
 * keeps its time, so it doesn't read as waiting after a decision. One naming neither trails, a sound box nor (for a land manager) a
 * jurisdiction is dropped.
 */
internal fun JdbcTransaction.upsertStewardshipApplication(club: Did, json: JsonObject, now: Long) {
    val record = AtJson.decodeFromJsonElement(ClubStewardshipApplicationRecord.serializer(), json)
    val subjects = trailSubjects(record.subjects, ClubStewardshipApplicationRecord.MAX_SUBJECTS)
    val area = record.area?.let { StewardBox(it.minLat, it.minLng, it.maxLat, it.maxLng) }?.takeIf { it.isSound }
    val role = if (record.role == GrantRole.LAND_MANAGER) GrantRole.LAND_MANAGER else GrantRole.STEWARD
    val jurisdiction = jurisdictionOf(record).takeIf { role == GrantRole.LAND_MANAGER }
    // A land manager may ask for a jurisdiction by name alone, whose boundary an operator picks.
    if (subjects.isEmpty() && area == null && jurisdiction == null) {
        deleteStewardshipApplication(club)
        return
    }
    val about = ActivityRecord.clampText(record.about.trim(), ClubStewardshipApplicationRecord.MAX_ABOUT_GRAPHEMES)
    val relationship = ActivityRecord.clampText(record.relationship.trim(), ClubStewardshipApplicationRecord.MAX_RELATIONSHIP_GRAPHEMES)
    val contact = ActivityRecord.clampText(record.contact.trim(), ClubStewardshipApplicationRecord.MAX_CONTACT_GRAPHEMES)
    val subjectsJson = AtJson.encodeToString(ListSerializer(String.serializer()), subjects)
    val stored =
        StewardshipApplications.select(StewardshipApplications.columns)
            .where { StewardshipApplications.clubDid eq club.value }
            .firstOrNull()
    val unchanged =
        stored != null &&
            stored[StewardshipApplications.about] == about &&
            stored[StewardshipApplications.relationship] == relationship &&
            stored[StewardshipApplications.contact] == contact &&
            stored[StewardshipApplications.subjects] == subjectsJson &&
            stored[StewardshipApplications.role] == role &&
            stored[StewardshipApplications.jurisdiction] == jurisdiction &&
            APPLICATION_AREA.of(stored) == area
    StewardshipApplications.upsert {
        it[clubDid] = club.value
        it[StewardshipApplications.about] = about
        it[StewardshipApplications.relationship] = relationship
        it[StewardshipApplications.contact] = contact
        APPLICATION_AREA.set(it, area)
        it[StewardshipApplications.subjects] = subjectsJson
        it[StewardshipApplications.role] = role
        it[StewardshipApplications.jurisdiction] = jurisdiction
        it[createdAt] = record.createdAt.toEpochMilliseconds()
        it[indexedAt] = stored?.get(StewardshipApplications.indexedAt)?.takeIf { unchanged } ?: now
    }
}

/** [club]'s application, deleted: an operator's decision on it stays. */
internal fun JdbcTransaction.deleteStewardshipApplication(club: Did) {
    StewardshipApplications.deleteWhere { clubDid eq club.value }
}

/**
 * Everything of [club]'s stewardship, when its account goes: its trail updates, its application, and the operator's decision and the trails
 * it names, which are about an account that no longer exists (the admin log keeps who decided what).
 */
internal fun JdbcTransaction.deleteStewardRowsOf(club: Did) {
    val updates =
        ClubTrailUpdates.select(ClubTrailUpdates.uri).where { ClubTrailUpdates.clubDid eq club.value }.map { it[ClubTrailUpdates.uri] }
    deleteClubTrailUpdates(updates)
    ClubTrailUpdateBlobs.deleteWhere { clubDid eq club.value }
    deleteStewardshipApplication(club)
    StewardshipSubjects.deleteWhere { orgDid eq club.value }
    Stewardships.deleteWhere { orgDid eq club.value }
}
