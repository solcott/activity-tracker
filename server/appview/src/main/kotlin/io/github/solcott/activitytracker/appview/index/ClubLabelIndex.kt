package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.api.rolesOf
import io.github.solcott.activitytracker.appview.db.ClubLabelers
import io.github.solcott.activitytracker.appview.db.ClubLabels
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.width
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubLabelReason
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.clubReason
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.atgrp.LabelerRecord
import io.github.solcott.activitytracker.lexicon.atproto.LabelRecord
import io.github.solcott.activitytracker.lexicon.atproto.LabelValueDefinition
import io.github.solcott.activitytracker.lexicon.atproto.SpaceRecordUri
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

// A club's own moderation (clubs/club-moderation, moderation/labels): label records the club wrote as itself in its own copy of one of its
// spaces. Only the club's own copy reaches here (ClubSpaces.write), and a label counts only about a record in that same space, or, from the
// members space, about an account. Anything else is dropped, so a club's power stops at its own spaces.

/** The account label a club writes on a banned member, which outlives their membership. */
internal const val BANNED_LABEL = "banned"

/**
 * Indexes the club's label [record] at [rkey] in [space]. Throws `IllegalArgumentException` for one naming a subject outside [space] (or an
 * account from any space but members), which the caller skips.
 */
internal fun JdbcTransaction.upsertClubLabel(space: SpaceUri, rkey: String, record: JsonObject, now: Long) {
    val label = AtJson.decodeFromJsonElement(LabelRecord.serializer(), record)
    val club = space.authority
    val (subject, subjectSpace) = labelSubject(space, label.uri) ?: throw IllegalArgumentException("label outside ${space.type}")
    // A record rewritten to name someone else lets the first account back in.
    val before = labelledAccount(space, rkey)
    ClubLabels.upsert {
        it[spaceUri] = space.value
        it[ClubLabels.rkey] = rkey.take(ClubLabels.rkey.width)
        it[clubDid] = club.value
        it[subjectUri] = subject.take(subjectUri.width)
        it[ClubLabels.subjectSpace] = subjectSpace?.value
        it[value] = label.value.take(LabelRecord.MAX_VAL)
        it[cid] = label.cid?.take(cid.width)
        it[cts] = label.cts.toEpochMilliseconds()
        it[exp] = label.exp?.toEpochMilliseconds()
        it[indexedAt] = now
        val reason = label.clubReason?.let { why -> ClubLabelReason.of(why.reasonType, why.rule) }
        it[reasonType] = reason?.reasonType
        it[ruleTitle] = reason?.rule
    }
    setOfNotNull(before, subject.takeIf { subjectSpace == null }).forEach { settleWaitlistsOf(club, Did(it), now) }
}

/** The account the club's label at [rkey] in [space] is on; null for one on a record, or none. */
private fun JdbcTransaction.labelledAccount(space: SpaceUri, rkey: String): String? =
    ClubLabels.select(ClubLabels.subjectUri)
        .where { (ClubLabels.spaceUri eq space.value) and (ClubLabels.rkey eq rkey) and ClubLabels.subjectSpace.isNull() }
        .singleOrNull()
        ?.get(ClubLabels.subjectUri)

/** Drops the club's label at [rkey] in [space], after it was deleted. */
internal fun JdbcTransaction.deleteClubLabel(space: SpaceUri, rkey: String, now: Long) {
    val account = labelledAccount(space, rkey)
    ClubLabels.deleteWhere { (spaceUri eq space.value) and (ClubLabels.rkey eq rkey) }
    if (account != null) settleWaitlistsOf(space.authority, Did(account), now)
}

/** The label keys indexed from [space]. */
internal fun JdbcTransaction.clubLabelRkeys(space: SpaceUri): Set<String> =
    ClubLabels.select(ClubLabels.rkey).where { ClubLabels.spaceUri eq space.value }.map { it[ClubLabels.rkey] }.toSet()

/** The club's `org.atgrp.labeler`: only its value definitions are kept. */
internal fun JdbcTransaction.upsertClubLabeler(club: Did, record: JsonObject, now: Long) {
    val labeler = AtJson.decodeFromJsonElement(LabelerRecord.serializer(), record)
    val definitions = labeler.policies.labelValueDefinitions.orEmpty().take(MAX_DEFINITIONS)
    ClubLabelers.upsert {
        it[clubDid] = club.value
        it[ClubLabelers.definitions] = AtJson.encodeToString(DEFINITIONS, definitions).takeIf { definitions.isNotEmpty() }
        it[indexedAt] = now
    }
}

internal fun JdbcTransaction.deleteClubLabeler(club: Did) {
    ClubLabelers.deleteWhere { clubDid eq club.value }
}

/** The club's value definitions; empty without a labeler. */
internal fun JdbcTransaction.clubLabelDefinitions(club: String): List<LabelValueDefinition> =
    ClubLabelers.select(ClubLabelers.definitions)
        .where { ClubLabelers.clubDid eq club }
        .singleOrNull()
        ?.get(ClubLabelers.definitions)
        ?.let { runCatching { AtJson.decodeFromString(DEFINITIONS, it) }.getOrNull() }
        .orEmpty()

/**
 * Sets [member]'s [ClubMembers.banned] in [club]: their membership holds [ClubRole.BANNED]. A `banned` account label counts too, but is
 * read live (`bannedByLabel` in the views), so it applies with no membership row and stops when it expires.
 */
internal fun JdbcTransaction.refreshBanned(club: Did, member: Did) {
    val row = (ClubMembers.clubDid eq club.value) and (ClubMembers.memberDid eq member.value)
    val roles = ClubMembers.select(ClubMembers.roles).where { row }.singleOrNull() ?: return
    ClubMembers.update({ row }) { it[banned] = ClubRole.BANNED in rolesOf(roles) }
}

/**
 * What a label in [space] names, as the AppView keys it: a record in that same space as its repo-style URI and the space, or, from the
 * club's members space, an account's DID with no space. Null for anything else: a record in another space or repo, or an account from
 * elsewhere.
 */
private fun labelSubject(space: SpaceUri, uri: String): Pair<String, SpaceUri?>? =
    when {
        uri.startsWith("did:") -> if (space.type == Nsid.ATGRP_MEMBERS) uri to null else null
        else ->
            runCatching { SpaceRecordUri(uri) }
                .getOrNull()
                ?.takeIf { it.space == space }
                ?.let { AtUri.of(it.repo, it.collection, it.rkey).value to space }
    }

private val DEFINITIONS = ListSerializer(LabelValueDefinition.serializer())
private const val MAX_DEFINITIONS = 100
