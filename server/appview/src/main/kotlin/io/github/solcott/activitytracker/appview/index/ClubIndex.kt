@file:Suppress("TooManyFunctions") // One indexer per club collection, and the club rows they share.

package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.api.WrittenText
import io.github.solcott.activitytracker.appview.db.ClubLabelers
import io.github.solcott.activitytracker.appview.db.ClubLabels
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubRoles
import io.github.solcott.activitytracker.appview.db.ClubRules
import io.github.solcott.activitytracker.appview.db.ClubSports
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.width
import io.github.solcott.activitytracker.appview.segments.refreshCourseHoldsOfClubs
import io.github.solcott.activitytracker.appview.sha256Hex
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubProfileRecord
import io.github.solcott.activitytracker.lexicon.atgrp.AboutRecord
import io.github.solcott.activitytracker.lexicon.atgrp.ConfigRecord
import io.github.solcott.activitytracker.lexicon.atgrp.MembershipRecord
import io.github.solcott.activitytracker.lexicon.atgrp.RoleRecord
import io.github.solcott.activitytracker.lexicon.atgrp.RuleRecord
import io.github.solcott.activitytracker.lexicon.atgrp.SpacePolicy
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import java.text.Normalizer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

// Indexing of clubs (clubs/club-records) from their meta, members, club and discussion spaces, which the space syncer reads with the
// AppView's app
// role (sync/ClubSpaces.kt). Records are untrusted: decoded with the shared models, held to the lexicons' limits, keyed by club DID. A
// club's other writers (its members) are read only for their confirmation (ClubSpaces.syncWriters).

/** The club spaces the AppView syncs, and which collections it indexes from each. */
object ClubSpaceTypes {
    /** The record each space's host publishes with its `org.atgrp.policy`: `publicRead` decides Public and member-list visibility. */
    const val POLICY = "com.atproto.space.policy"

    /** Every club space's key. */
    const val SKEY = "self"

    private val COLLECTIONS =
        mapOf(
            Nsid.ATGRP_META to setOf(Nsid.ATGRP_ABOUT, Nsid.ATGRP_CONFIG, POLICY),
            // The club's labels (clubs/club-moderation) come from its own copy of members, discussion and events: about a record in that
            // same space, or from members about an account. Its labeler declaration gives its values' severity.
            Nsid.ATGRP_MEMBERS to
                setOf(Nsid.ATGRP_MEMBERSHIP, Nsid.ATGRP_ROLE, Nsid.ATGRP_RULE, POLICY, Nsid.ATGRP_LABELER, Nsid.LABEL_RECORD),
            Nsid.SPACE_CLUB to setOf(Nsid.CLUB_PROFILE, Nsid.CLUB_STEWARDSHIP_APPLICATION, Nsid.CLUB_GOAL),
            // The club's own copy holds only its pins; members' copies are read as writers ([WRITER_COLLECTIONS]).
            Nsid.SPACE_CLUB_DISCUSSION to setOf(Nsid.CLUB_PIN, Nsid.LABEL_RECORD),
            // The club's own copy holds its events; members' copies are read as writers ([EVENT_WRITER_COLLECTIONS]).
            Nsid.SPACE_CLUB_EVENTS to setOf(Nsid.CALENDAR_EVENT, Nsid.CLUB_EVENT_DETAILS, Nsid.LABEL_RECORD),
            // An organization's trail updates (segments/trail-updates), written only as the club: no member writes a copy here.
            Nsid.SPACE_CLUB_TRAILS to setOf(Nsid.CLUB_TRAIL_UPDATE),
        )

    /**
     * The collections indexed from members' copies of a club's discussion space (clubs/club-discussions): threads, and the comments and
     * likes on them. Never from the club's own copy, and nothing else from members'.
     */
    val WRITER_COLLECTIONS = setOf(Nsid.CLUB_THREAD, Nsid.FEED_COMMENT, Nsid.FEED_LIKE)

    /**
     * The collections indexed from members' copies of a club's events space (clubs/club-events): their RSVPs and the pace groups beside
     * them. Never from the club's own copy, and nothing else from members'.
     */
    val EVENT_WRITER_COLLECTIONS = setOf(Nsid.CALENDAR_RSVP, Nsid.CLUB_RSVP_DETAILS)

    /** Whether [space] is a club's events space. */
    fun isEvents(space: SpaceUri): Boolean = space.type == Nsid.SPACE_CLUB_EVENTS && space.skey == SKEY

    /** Whether [space] is a club's discussion space. */
    fun isDiscussion(space: SpaceUri): Boolean = space.type == Nsid.SPACE_CLUB_DISCUSSION && space.skey == SKEY

    /** Whether [space] is a club space this AppView syncs. */
    fun isClubSpace(space: SpaceUri): Boolean = space.type in COLLECTIONS && space.skey == SKEY

    /** The collections indexed from [space]; empty for any other space. */
    fun collections(space: SpaceUri): Set<String> = if (isClubSpace(space)) COLLECTIONS.getValue(space.type) else emptySet()

    /** [club]'s spaces: meta, members, club, discussion, events and trails. */
    fun spacesOf(club: Did): List<SpaceUri> = COLLECTIONS.keys.map { SpaceUri.of(club, it, SKEY) }
}

/** The rkeys indexed from [space] for [collection]: what a backfill compares with its listing and deletes the rest of. */
internal fun JdbcTransaction.clubRkeys(space: SpaceUri, collection: String): Set<String> {
    val club = space.authority.value
    return when (collection) {
        Nsid.ATGRP_MEMBERSHIP ->
            ClubMembers.select(ClubMembers.memberDid)
                .where { (ClubMembers.clubDid eq club) and (ClubMembers.hasMembership eq true) }
                .map { it[ClubMembers.memberDid] }
                .toSet()
        Nsid.ATGRP_ROLE -> ClubRoles.select(ClubRoles.rkey).where { ClubRoles.clubDid eq club }.map { it[ClubRoles.rkey] }.toSet()
        Nsid.ATGRP_RULE -> ClubRules.select(ClubRules.rkey).where { ClubRules.clubDid eq club }.map { it[ClubRules.rkey] }.toSet()
        Nsid.CLUB_PIN -> clubPinRkeys(space.authority)
        Nsid.CLUB_TRAIL_UPDATE -> clubTrailUpdateRkeys(space.authority)
        Nsid.CLUB_GOAL -> clubGoalRkeys(space.authority)
        Nsid.LABEL_RECORD -> clubLabelRkeys(space)
        Nsid.CALENDAR_EVENT -> clubEventRkeys(space.authority, details = false)
        Nsid.CLUB_EVENT_DETAILS -> clubEventRkeys(space.authority, details = true)
        // A singleton: deleting it when the listing lacks it only clears what it set.
        else -> setOf(ClubSpaceTypes.SKEY)
    }
}

/**
 * Indexes [record], [collection]/[rkey] in [space]'s authority repo (the club's). Throws `IllegalArgumentException` or
 * `SerializationException` for a record that doesn't decode or breaks a rule, which the caller skips.
 */
internal fun JdbcTransaction.upsertClubRecord(space: SpaceUri, collection: String, rkey: String, record: JsonObject, now: Long) {
    val club = space.authority
    ensureClub(club, now)
    when (collection) {
        Nsid.ATGRP_ABOUT -> {
            require(rkey == ClubSpaceTypes.SKEY) { "about under $rkey" }
            upsertAbout(club, AtJson.decodeFromJsonElement(AboutRecord.serializer(), record), now)
        }
        Nsid.ATGRP_CONFIG -> {
            require(rkey == ClubSpaceTypes.SKEY) { "config under $rkey" }
            val config = AtJson.decodeFromJsonElement(ConfigRecord.serializer(), record)
            Clubs.update({ Clubs.did eq club.value }) {
                it[joinPolicy] = config.joinPolicy.take(POLICY_CHARS)
                it[updatedAt] = now
            }
        }
        ClubSpaceTypes.POLICY -> {
            val policy = record["policy"]?.jsonObject ?: throw IllegalArgumentException("policy record without a policy")
            val public = AtJson.decodeFromJsonElement(SpacePolicy.serializer(), policy).publicRead == true
            setPolicy(space, public, now)
        }
        Nsid.CLUB_PROFILE -> {
            require(rkey == ClubSpaceTypes.SKEY) { "profile under $rkey" }
            upsertProfile(club, AtJson.decodeFromJsonElement(ClubProfileRecord.serializer(), record), now)
        }
        Nsid.ATGRP_MEMBERSHIP -> upsertMembership(club, rkey, AtJson.decodeFromJsonElement(MembershipRecord.serializer(), record), now)
        Nsid.ATGRP_ROLE -> upsertRole(club, rkey, AtJson.decodeFromJsonElement(RoleRecord.serializer(), record))
        Nsid.ATGRP_RULE -> upsertRule(club, rkey, AtJson.decodeFromJsonElement(RuleRecord.serializer(), record))
        Nsid.CLUB_PIN -> upsertClubPin(club, rkey, record, now)
        Nsid.CLUB_TRAIL_UPDATE -> upsertClubTrailUpdate(club, rkey, record, now)
        Nsid.CLUB_STEWARDSHIP_APPLICATION -> {
            require(rkey == ClubSpaceTypes.SKEY) { "stewardship application under $rkey" }
            upsertStewardshipApplication(club, record, now)
        }
        Nsid.LABEL_RECORD -> upsertClubLabel(space, rkey, record, now)
        Nsid.ATGRP_LABELER -> {
            require(rkey == ClubSpaceTypes.SKEY) { "labeler under $rkey" }
            upsertClubLabeler(club, record, now)
        }
        else -> throw IllegalArgumentException("$collection isn't a club collection")
    }
}

/** What [clubDescription] reads of a club. */
internal val ClubDescribed: List<Column<*>> = listOf(Clubs.did, Clubs.description, Clubs.descriptionFacets, Clubs.descriptionSha256)

/**
 * The description of the club [row] ([ClubDescribed]) with the mentions its profile holds, as the club's own text (clubs/club-records);
 * null when it has none, or they were written for other words: the description is the group's record, which any app may rewrite.
 */
internal fun clubDescription(row: ResultRow): WrittenText? {
    val description = row[Clubs.description]
    val facets = row[Clubs.descriptionFacets]
    return if (description == null || facets == null || row[Clubs.descriptionSha256] != sha256Hex(description)) null
    else WrittenText(row[Clubs.did], description, facets, club = row[Clubs.did])
}

/** What [column] holds of [club], to tell whether the AppView had a record of its before. */
private fun <T> JdbcTransaction.heldOf(club: Did, column: Column<T?>): T? =
    Clubs.select(column).where { Clubs.did eq club.value }.singleOrNull()?.get(column)

private fun JdbcTransaction.upsertAbout(club: Did, about: AboutRecord, now: Long) {
    val held = heldOf(club, Clubs.displayName) != null
    val avatar = about.avatar?.takeIf { it.mimeType in IMAGE_TYPES }
    Clubs.update({ Clubs.did eq club.value }) {
        it[displayName] = about.displayName.take(MAX_NAME_CHARS)
        it[description] = about.description?.take(MAX_TEXT_CHARS)
        it[avatarCid] = avatar?.ref?.link?.take(avatarCid.width)
        it[avatarMime] = avatar?.mimeType
        it[website] = about.website?.takeIf { url -> url.startsWith("https://") || url.startsWith("http://") }?.take(URL_CHARS)
        it[updatedAt] = now
    }
    refreshSearchName(club)
    indexClubDescription(club, held, now)
}

/** The club's membership of [rkey], a DID: its roles, and the first half of a member. */
private fun JdbcTransaction.upsertMembership(club: Did, rkey: String, membership: MembershipRecord, now: Long) {
    require(rkey.startsWith("did:")) { "membership under $rkey" }
    val member = Did(rkey)
    val roles = membership.roles.take(MAX_ROLES).map { it.take(ROLE_CHARS) }
    ClubMembers.insertIgnore {
        it[clubDid] = club.value
        it[memberDid] = member.value
        it[updatedAt] = now
    }
    ClubMembers.update({ (ClubMembers.clubDid eq club.value) and (ClubMembers.memberDid eq member.value) }) {
        it[ClubMembers.roles] = AtJson.encodeToString(ListSerializer(String.serializer()), roles)
        it[hasMembership] = true
        it[updatedAt] = now
    }
    markJoined(club, member, now)
    refreshBanned(club, member)
    settleWaitlistsOf(club, member, now)
}

private fun JdbcTransaction.upsertRole(club: Did, rkey: String, role: RoleRecord) {
    val strings = ListSerializer(String.serializer())
    ClubRoles.upsert {
        it[clubDid] = club.value
        it[ClubRoles.rkey] = rkey.take(ROLE_CHARS)
        it[displayName] = role.displayName?.take(MAX_NAME_CHARS)
        it[permissions] = role.permissions?.take(MAX_ROLES)?.let { list -> AtJson.encodeToString(strings, list) }
        it[canAssign] = role.canAssign?.take(MAX_ROLES)?.let { list -> AtJson.encodeToString(strings, list) }
        it[isDefault] = role.default == true
    }
}

private fun JdbcTransaction.upsertRule(club: Did, rkey: String, rule: RuleRecord) {
    ClubRules.upsert {
        it[clubDid] = club.value
        it[ClubRules.rkey] = rkey
        it[title] = rule.title.take(MAX_NAME_CHARS)
        it[body] = rule.text.take(MAX_TEXT_CHARS)
        it[ord] = rule.order?.coerceAtLeast(0)
    }
}

/** Removes what [collection]/[rkey] in [space] set, after it was deleted. */
internal fun JdbcTransaction.deleteClubRecord(space: SpaceUri, collection: String, rkey: String, now: Long) {
    val club = space.authority.value
    when (collection) {
        Nsid.ATGRP_ABOUT -> {
            Clubs.update({ Clubs.did eq club }) {
                it[displayName] = null
                it[description] = null
                it[avatarCid] = null
                it[avatarMime] = null
                it[website] = null
                it[updatedAt] = now
            }
            refreshSearchName(space.authority)
        }
        Nsid.ATGRP_CONFIG -> Clubs.update({ Clubs.did eq club }) { it[joinPolicy] = null }
        ClubSpaceTypes.POLICY -> setPolicy(space, false, now)
        Nsid.CLUB_PROFILE -> clearProfile(space.authority, now)
        Nsid.ATGRP_MEMBERSHIP -> {
            val member = ClubMembers.memberDid eq rkey
            ClubMembers.update({ (ClubMembers.clubDid eq club) and member }) {
                it[roles] = null
                it[hasMembership] = false
                // Its `banned` role went with it; a `banned` account label still holds, read live.
                it[banned] = false
                it[joinedAt] = null
                it[updatedAt] = now
            }
            ClubMembers.deleteWhere { (clubDid eq club) and member and (confirmed eq false) }
            if (rkey.startsWith("did:")) {
                leftClubEvents(space.authority, Did(rkey))
                settleWaitlistsOf(space.authority, Did(rkey), now)
            }
        }
        Nsid.ATGRP_ROLE -> ClubRoles.deleteWhere { (clubDid eq club) and (ClubRoles.rkey eq rkey) }
        Nsid.ATGRP_RULE -> ClubRules.deleteWhere { (clubDid eq club) and (ClubRules.rkey eq rkey) }
        Nsid.CLUB_PIN -> deleteClubPin(space.authority, rkey)
        Nsid.CLUB_TRAIL_UPDATE -> deleteClubTrailUpdate(space.authority, rkey)
        Nsid.CLUB_GOAL -> deleteClubGoal(space.authority, rkey)
        Nsid.CLUB_STEWARDSHIP_APPLICATION -> deleteStewardshipApplication(space.authority)
        Nsid.LABEL_RECORD -> deleteClubLabel(space, rkey, now)
        Nsid.ATGRP_LABELER -> deleteClubLabeler(space.authority)
    }
}

/** Everything indexed from [space], after it was dropped. */
internal fun JdbcTransaction.dropClubSpace(space: SpaceUri, now: Long) {
    if (space.type == Nsid.ATGRP_MEMBERS) {
        // Confirmations are read from members' repos, not the club's: they go with the space too. All at once and first, so no member is
        // told of the places the others leave.
        ClubMembers.deleteWhere { clubDid eq space.authority.value }
        Clubs.update({ Clubs.did eq space.authority.value }) { it[writersCursor] = null }
        // With no members left, no one's calendar feed or event links stand.
        dropMembersEventRows(space.authority)
    }
    for (collection in ClubSpaceTypes.collections(space)) {
        clubRkeys(space, collection).forEach { deleteClubRecord(space, collection, it, now) }
    }
    // Threads, comments and likes come from members' copies, not the club's: they go with the space too.
    if (ClubSpaceTypes.isDiscussion(space)) dropClubDiscussion(space)
    // So do RSVPs, and the links derived from the events.
    if (ClubSpaceTypes.isEvents(space)) dropClubEvents(space)
}

/**
 * [member]'s `org.atgrp.confirmation` in [club]'s members space, as read at their repo revision [rev]: [present] or gone. A lone
 * confirmation is kept but never counts.
 */
internal fun JdbcTransaction.setConfirmation(club: Did, member: Did, rev: String?, present: Boolean, now: Long) {
    ensureClub(club, now)
    val row = (ClubMembers.clubDid eq club.value) and (ClubMembers.memberDid eq member.value)
    if (present) {
        ClubMembers.insertIgnore {
            it[clubDid] = club.value
            it[memberDid] = member.value
            it[updatedAt] = now
        }
    }
    ClubMembers.update({ row }) {
        it[confirmed] = present
        it[confirmationRev] = rev?.take(confirmationRev.width)
        if (!present) it[joinedAt] = null
        it[updatedAt] = now
    }
    if (present) {
        markJoined(club, member, now)
        refreshBanned(club, member)
    } else {
        ClubMembers.deleteWhere { row and (hasMembership eq false) }
        leftClubEvents(club, member)
    }
    settleWaitlistsOf(club, member, now)
}

/** The member revision [member]'s confirmation in [club] was last read at, or null if it never was. */
internal fun JdbcTransaction.confirmationRev(club: Did, member: Did): String? =
    ClubMembers.select(ClubMembers.confirmationRev)
        .where { (ClubMembers.clubDid eq club.value) and (ClubMembers.memberDid eq member.value) }
        .singleOrNull()
        ?.get(ClubMembers.confirmationRev)

/**
 * Records how much of [club] the AppView reads now that [space] synced ([synced]) or was dropped: its members space makes it
 * [ClubAccess.FULL], its meta alone [ClubAccess.LIMITED], neither [ClubAccess.UNAVAILABLE].
 */
internal fun JdbcTransaction.updateClubAccess(club: Did, space: SpaceUri, synced: Boolean, now: Long) {
    ensureClub(club, now)
    val row = Clubs.did eq club.value
    // A club's spaces sync in parallel, so the meta space never writes back an access it read: a members space dropped meanwhile
    // would be overwritten. It only lifts a club that isn't FULL to LIMITED, in one conditional update.
    when {
        space.type == Nsid.ATGRP_MEMBERS && synced -> Clubs.update({ row }) { it[Clubs.access] = ClubAccess.FULL }
        space.type == Nsid.ATGRP_MEMBERS -> {
            val metaPublic = Clubs.select(Clubs.metaPublic).where { row }.single()[Clubs.metaPublic]
            Clubs.update({ row }) { it[Clubs.access] = if (metaPublic) ClubAccess.LIMITED else ClubAccess.UNAVAILABLE }
        }
        space.type == Nsid.ATGRP_META && synced ->
            Clubs.update({ row and (Clubs.access neq ClubAccess.FULL) }) { it[Clubs.access] = ClubAccess.LIMITED }
        space.type == Nsid.ATGRP_META -> Clubs.update({ row }) { it[Clubs.access] = ClubAccess.UNAVAILABLE }
    }
}

/** Every club row naming [did], when its account goes: the club itself if [did] is one, and [did]'s place in every club. */
internal fun JdbcTransaction.deleteClubRowsOf(did: Did, now: Long) {
    deleteClubDiscussionRowsOf(did)
    deleteClubEventRowsOf(did, now)
    deleteStewardRowsOf(did)
    deleteClubGoalsOf(did)
    ClubMembers.deleteWhere { memberDid eq did.value }
    ClubMembers.deleteWhere { clubDid eq did.value }
    ClubRoles.deleteWhere { clubDid eq did.value }
    ClubRules.deleteWhere { clubDid eq did.value }
    ClubSports.deleteWhere { clubDid eq did.value }
    // A club's labels go with it, and every club's labels on an account go with the account.
    ClubLabels.deleteWhere { (clubDid eq did.value) or (subjectUri eq did.value) }
    ClubLabelers.deleteWhere { clubDid eq did.value }
    dropClubDescription(did)
    Clubs.deleteWhere { Clubs.did eq did.value }
}

/**
 * A row for [club], made the first time anything of it is seen, as `handle.invalid` with its handle check due now: the handle sweep fills
 * the handle in (identity/handle-verification), so nothing here looks anything up.
 */
internal fun JdbcTransaction.ensureClub(club: Did, now: Long) {
    Clubs.insertIgnore {
        it[did] = club.value
        it[Clubs.handle] = Handle.INVALID.value
        it[handleCheckDueAt] = null
        it[createdAt] = now
        it[updatedAt] = now
    }
}

/**
 * Makes [club]'s handle check due now, for the handle sweep; nothing for a club with no row. [at] null (a sighting) is taken first, as a
 * new account is; an `#identity` event passes its time, as it does for an account, so it queues with the accounts it names.
 */
internal fun JdbcTransaction.markClubHandleDue(club: Did, at: Long? = null) {
    Clubs.update({ Clubs.did eq club.value }) { it[handleCheckDueAt] = at }
}

/**
 * Stores a check of [club]'s handle: [handle] (the verified one or `handle.invalid`; null keeps what's stored, for an unreachable check)
 * and when it's next due. Returns false when the club has no row.
 */
internal fun JdbcTransaction.storeClubHandle(club: Did, handle: String?, nextDue: Long): Boolean {
    val updated =
        Clubs.update({ Clubs.did eq club.value }) {
            if (handle != null) it[Clubs.handle] = handle.take(HANDLE_CHARS)
            it[handleCheckDueAt] = nextDue
        }
    if (updated > 0 && handle != null) refreshSearchName(club)
    return updated > 0
}

/** Lower case with accents taken off, as search compares names ([ClubSearchText]). */
object ClubSearchText {
    private val MARKS = Regex("\\p{M}+")

    fun fold(text: String): String = MARKS.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "").lowercase()
}

private fun JdbcTransaction.refreshSearchName(club: Did) {
    val row = Clubs.select(Clubs.displayName, Clubs.handle).where { Clubs.did eq club.value }.singleOrNull() ?: return
    val text = listOfNotNull(row[Clubs.displayName], row[Clubs.handle].takeUnless { it == Handle.INVALID.value }).joinToString(" ")
    Clubs.update({ Clubs.did eq club.value }) { it[searchName] = ClubSearchText.fold(text) }
}

private fun JdbcTransaction.setPolicy(space: SpaceUri, public: Boolean, now: Long) {
    when (space.type) {
        Nsid.ATGRP_META -> Clubs.update({ Clubs.did eq space.authority.value }) { it[metaPublic] = public }
    }
    Clubs.update({ Clubs.did eq space.authority.value }) { it[updatedAt] = now }
}

private fun JdbcTransaction.upsertProfile(club: Did, profile: ClubProfileRecord, now: Long) {
    val wasOrganization = isOrganization(club.value)
    val held = heldOf(club, Clubs.profileCreatedAt) != null
    val home = profile.homeLocation?.takeIf { validLat(it.lat) && validLng(it.lng) }
    val area = profile.homeArea?.takeIf { validLat(it.minLat) && validLat(it.maxLat) && validLng(it.minLng) && validLng(it.maxLng) }
    val cover = profile.cover?.takeIf { it.mimeType in IMAGE_TYPES }
    Clubs.update({ Clubs.did eq club.value }) {
        it[homeLat] = home?.lat
        it[homeLng] = home?.lng
        it[homeName] = home?.name?.take(MAX_NAME_CHARS)
        it[areaMinLat] = area?.minLat
        it[areaMinLng] = area?.minLng
        it[areaMaxLat] = area?.maxLat
        it[areaMaxLng] = area?.maxLng
        it[coverCid] = cover?.ref?.link?.take(coverCid.width)
        it[coverMime] = cover?.mimeType
        it[kind] = profile.kind?.take(POLICY_CHARS)
        // A link to the club itself would make it its own staff; it counts as none.
        it[orgDid] = profile.org?.value?.takeIf { did -> did.length <= orgDid.width && did != club.value }
        it[unlisted] = profile.unlisted == true
        it[membersShown] = profile.membersShown == true
        it[descriptionFacets] = storedFacets(profile.descriptionFacets?.take(ClubProfileRecord.MAX_DESCRIPTION_FACETS))
        it[descriptionSha256] = profile.descriptionSha256?.takeIf { hash -> hash.length == descriptionSha256.width }
        it[profileCreatedAt] = profile.createdAt.toEpochMilliseconds()
        it[updatedAt] = now
    }
    indexClubDescription(club, held, now)
    // Newly an organization: the vouches the club wrote before were dropped, so read them again (clubs/delegated-verification).
    if (!wasOrganization && isOrganization(club.value)) backfillVouchesOf(club.value, now)
    // A changed kind or link can end the club's being a race organizer, and so what its races' course grants hold (segments/trail-updates).
    refreshCourseHoldsOfClubs(listOf(club.value), now)
    ClubSports.deleteWhere { clubDid eq club.value }
    val sports = profile.sports.map { it.take(SPORT_CHARS) }.distinct().take(ClubProfileRecord.MAX_SPORTS)
    ClubSports.batchInsert(sports) {
        this[ClubSports.clubDid] = club.value
        this[ClubSports.sport] = it
    }
}

private fun JdbcTransaction.clearProfile(club: Did, now: Long) {
    Clubs.update({ Clubs.did eq club.value }) {
        it[homeLat] = null
        it[homeLng] = null
        it[homeName] = null
        it[areaMinLat] = null
        it[areaMinLng] = null
        it[areaMaxLat] = null
        it[areaMaxLng] = null
        it[coverCid] = null
        it[coverMime] = null
        it[kind] = null
        it[orgDid] = null
        it[unlisted] = false
        it[membersShown] = false
        it[descriptionFacets] = null
        it[descriptionSha256] = null
        it[profileCreatedAt] = null
        it[updatedAt] = now
    }
    dropClubDescription(club)
    refreshCourseHoldsOfClubs(listOf(club.value), now)
    ClubSports.deleteWhere { clubDid eq club.value }
}

/** Dates [member]'s joining [club] the first time both halves are there. */
private fun JdbcTransaction.markJoined(club: Did, member: Did, now: Long) {
    ClubMembers.update({
        (ClubMembers.clubDid eq club.value) and
            (ClubMembers.memberDid eq member.value) and
            (ClubMembers.hasMembership eq true) and
            (ClubMembers.confirmed eq true) and
            ClubMembers.joinedAt.isNull()
    }) {
        it[joinedAt] = now
    }
}

private fun validLat(lat: Int) = lat in -MAX_LAT_E7..MAX_LAT_E7

private fun validLng(lng: Int) = lng in -MAX_LNG_E7..MAX_LNG_E7

private val IMAGE_TYPES = setOf("image/png", "image/jpeg", "image/webp")
/** 64 graphemes, generously in chars. */
private const val MAX_NAME_CHARS = 640
/** 2000 graphemes. */
private const val MAX_TEXT_CHARS = 20_000
private const val URL_CHARS = 2_000
private const val HANDLE_CHARS = 255
private const val POLICY_CHARS = 32
private const val SPORT_CHARS = 64
private const val ROLE_CHARS = 512
private const val MAX_ROLES = 100
