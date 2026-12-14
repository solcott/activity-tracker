package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.VouchMayVouch
import io.github.solcott.activitytracker.appview.db.Vouches
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.reindex.queueReindex
import io.github.solcott.activitytracker.appview.segments.countedBrands
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.VouchRecord
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.organizationKinds
import kotlin.time.Clock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.upsert
import org.slf4j.LoggerFactory

/**
 * `actor.vouch` records (clubs/delegated-verification), from the repo only: public, and kept only while their author is an organization
 * when they arrive (a declared `actor.organization`, or a club of an organization kind), so an athlete's vouches cost nothing and never
 * make them an actor here, and a club never becomes one. The record key must be the subject's DID. Whether a kept vouch counts is decided
 * when read (`api/Vouches.kt`), so trusting or rescoping a verifier needs no reindex. Deletes go through [Indexer.deleteRecord].
 */
class VouchIndex(private val db: Database, private val clock: Clock = Clock.System) {
    private val log = LoggerFactory.getLogger(VouchIndex::class.java)

    /**
     * [author]'s vouch at [uri]. A malformed one, one keyed by anything but its subject, or one whose subject is too long to keep, is
     * skipped: returns whether it was valid.
     */
    suspend fun put(author: Did, uri: AtUri, json: JsonObject): Boolean {
        val record =
            try {
                AtJson.decodeFromJsonElement(VouchRecord.serializer(), json)
            } catch (e: SerializationException) {
                // Before IllegalArgumentException, which SerializationException extends.
                log.debug("Skipping undecodable vouch {}: {}", uri, e.message)
                null
            } catch (e: IllegalArgumentException) {
                log.debug("Skipping invalid vouch {}: {}", uri, e.message)
                null
            }
        // A subject longer than its column is dropped as invalid, never left to fail the write.
        val keyed = record != null && uri.rkey == record.subject.value && record.subject != author && record.subject.value.length <= MAX_ID
        if (keyed) {
            // An edit by an author who isn't an organization now drops the version kept from before.
            db.tx {
                if (isOrganization(author.value)) putVouch(author.value, checkNotNull(record), clock.now().toEpochMilliseconds())
                else deleteVouch(uri)
            }
        }
        return keyed
    }
}

private fun JdbcTransaction.putVouch(author: String, record: VouchRecord, now: Long) {
    val subject = record.subject.value
    Vouches.upsert {
        it[authorDid] = author
        it[subjectDid] = subject
        it[handle] = record.handle.value.lowercase().take(MAX_ID)
        it[displayName] = record.displayName.take(VouchRecord.MAX_DISPLAY_NAME_LENGTH)
        it[kind] = record.kind.take(VouchRecord.MAX_KIND_LENGTH)
        it[relation] = record.relation.takeIf { r -> r in VouchRelation.all } ?: VouchRelation.MEMBER
        it[createdAt] = record.createdAt.toEpochMilliseconds()
        it[indexedAt] = now
    }
    VouchMayVouch.deleteWhere { (authorDid eq author) and (subjectDid eq subject) }
    val mayVouch = record.mayVouch.orEmpty().filter { it in OrganizationKind.all }.distinct().take(VouchRecord.MAX_MAY_VOUCH)
    VouchMayVouch.batchInsert(mayVouch) { kind ->
        this[VouchMayVouch.authorDid] = author
        this[VouchMayVouch.subjectDid] = subject
        this[VouchMayVouch.kind] = kind
    }
}

/** The vouch at [uri], deleted: its key is its subject's DID. */
internal fun JdbcTransaction.deleteVouch(uri: AtUri) {
    val author = uri.authority
    val subject = uri.rkey ?: return
    Vouches.deleteWhere { (authorDid eq author) and (subjectDid eq subject) }
    VouchMayVouch.deleteWhere { (authorDid eq author) and (subjectDid eq subject) }
}

/** The vouches indexed from [author]'s repo, by record key, for a reindex: the index keeps no CIDs. */
internal fun JdbcTransaction.vouchHoldings(author: Did): Map<String, String?> =
    Vouches.select(Vouches.subjectDid).where { Vouches.authorDid eq author.value }.associate { it[Vouches.subjectDid] to null }

/**
 * Whether [did] is an organization now: an account with an `actor.organization` (a brand only while it counts,
 * clubs/organization-accounts), or a club whose profile's kind is an organization's.
 */
internal fun JdbcTransaction.isOrganization(did: String): Boolean =
    !Organizations.select(Organizations.did)
        .where { (Organizations.did eq did) and (Organizations.kind neq OrganizationKind.BRAND) }
        .empty() ||
        did in countedBrands(listOf(did)) ||
        !Clubs.select(Clubs.did).where { (Clubs.did eq did) and (Clubs.kind inList ClubKind.organizationKinds) }.empty()

/**
 * [did] has just become an organization (its first `actor.organization`, or its club's kind turned an organization's): queues a reindex of
 * its `actor.vouch` records alone, so the ones it wrote before count once it's trusted.
 */
internal fun JdbcTransaction.backfillVouchesOf(did: String, now: Long) {
    queueReindex(Did(did), requestedBy = Did(did), resyncSpaces = false, collections = setOf(Nsid.ACTOR_VOUCH), now = now)
}

private const val MAX_ID = 255
