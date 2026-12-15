package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.width
import io.github.solcott.activitytracker.appview.segments.refreshCourseHoldsOfClubs
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationRecord
import io.github.solcott.activitytracker.lexicon.app.clampText
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.upsert

// An account's declaration that it is an organization (clubs/organization-accounts), from its repo only: public, like every repo record.
// Whether its club link counts (both ways) and whether its grant applies are decided when read, so either side changing needs no reindex.

/** The record key of an account's one `actor.organization`. */
internal const val ORGANIZATION_RKEY = "self"

/**
 * [author]'s organization record: an unknown kind reads as a trail organization, free text is held to the lexicon's limits, and a club
 * naming the account itself, or named by a brand, which never links one, is dropped. A rewrite keeps its first indexing time.
 */
internal fun JdbcTransaction.upsertOrganization(author: Did, json: JsonObject, now: Long) {
    val record = AtJson.decodeFromJsonElement(OrganizationRecord.serializer(), json)
    val kind = record.kind.takeIf { it in OrganizationKind.all } ?: OrganizationKind.TRAIL_ORGANIZATION
    val stored =
        Organizations.select(Organizations.indexedAt, Organizations.clubDid).where { Organizations.did eq author.value }.firstOrNull()
    val wasOrganization = isOrganization(author.value)
    Organizations.upsert {
        it[did] = author.value
        it[Organizations.kind] = kind
        it[about] =
            record.about?.trim()?.let { text -> ActivityRecord.clampText(text, OrganizationRecord.MAX_ABOUT_GRAPHEMES) }?.ifEmpty { null }
        it[contact] =
            record.contact
                ?.trim()
                ?.let { text -> ActivityRecord.clampText(text, OrganizationRecord.MAX_CONTACT_GRAPHEMES) }
                ?.take(contact.width)
                ?.ifEmpty { null }
        it[clubDid] =
            record.club?.value?.takeIf { club ->
                club.length <= clubDid.width && club != author.value && kind != OrganizationKind.BRAND
            }
        it[createdAt] = record.createdAt.toEpochMilliseconds()
        it[indexedAt] = stored?.get(Organizations.indexedAt) ?: now
    }
    // Newly an organization (a first declaration, a kind no longer brand, or a brand that counts): the vouches it wrote before were
    // dropped, so read them again (clubs/delegated-verification). A brand's approval does the same (BrandReviewDecisions).
    if (!wasOrganization && isOrganization(author.value)) backfillVouchesOf(author.value, now)
    // A changed kind or club can end a club's being a race organizer (segments/trail-updates).
    refreshCourseHoldsOfClubs(clubsNaming(author) + listOfNotNull(stored?.get(Organizations.clubDid), record.club?.value), now)
}

/** The clubs whose profile names [org] as the organization they act for. */
private fun JdbcTransaction.clubsNaming(org: Did): List<String> =
    Clubs.select(Clubs.did).where { Clubs.orgDid eq org.value }.map { it[Clubs.did] }

/** [author]'s organization record, deleted: it is an athlete again, and any link or grant it had counts as none. */
internal fun JdbcTransaction.deleteOrganization(author: Did) {
    val club =
        Organizations.select(Organizations.clubDid).where { Organizations.did eq author.value }.firstOrNull()?.get(Organizations.clubDid)
    Organizations.deleteWhere { did eq author.value }
    refreshCourseHoldsOfClubs(clubsNaming(author) + listOfNotNull(club))
}
