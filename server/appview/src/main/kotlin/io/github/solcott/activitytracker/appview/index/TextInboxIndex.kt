@file:Suppress("TooManyFunctions") // One write and one drop per kind of text that can name someone.

package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.api.WrittenText
import io.github.solcott.activitytracker.appview.api.mentionedIn
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityMembers
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.ClubThreads
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.InboxItems
import io.github.solcott.activitytracker.appview.db.InboxSource
import io.github.solcott.activitytracker.appview.db.Posts
import io.github.solcott.activitytracker.appview.db.SiteReports
import io.github.solcott.activitytracker.appview.db.TrailReports
import io.github.solcott.activitytracker.appview.db.width
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ProfileRecord
import io.github.solcott.activitytracker.lexicon.app.RKEY
import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select

// Whom the descriptions, posts, bios and reports that mention someone are for (graph/inbox-updates), written with each from its record
// alone. As for comments (`InboxIndex.kt`), nothing here decides who may read one: `api/InboxTexts.kt` does, on every read.

/** Whether [json], a record of [source]'s kind, says anything about mentions: most don't, so indexing them costs nothing here. */
private fun InboxSource.mentionsIn(json: JsonObject): Boolean =
    when (this) {
        InboxSource.ACTIVITY,
        InboxSource.BIO,
        InboxSource.CLUB_ABOUT -> "descriptionFacets"
        InboxSource.TRAIL_REPORT,
        InboxSource.SITE_REPORT -> "noteFacets"
        InboxSource.COMMENT,
        InboxSource.POST,
        InboxSource.THREAD -> "facets"
    } in json

/**
 * Writes the record [json] at [uri] with [write], then the Inbox rows of the text it holds, when that takes mentions. [held] says the
 * AppView has the text already in another copy; without it, whether it does is looked up first.
 */
internal fun JdbcTransaction.indexingTextMentions(
    uri: AtUri,
    json: JsonObject,
    now: Long,
    held: Boolean = false,
    write: JdbcTransaction.() -> Unit,
) {
    val source = uri.collection?.let(InboxSource::textIn) ?: return write()
    val mentions = source.mentionsIn(json)
    val before = held || (mentions && heldText(source, uri) != null)
    write()
    val places = inboxPlaces(uri.value)
    if (!mentions && places.isEmpty()) return
    val place = if (before) now else inboxPlace(writtenAt = writtenAt(json) ?: now, heldAt = now)
    indexTextMentions(source, uri, places, place)
}

/** The places of [uri]'s rows by the account each is for. */
private fun JdbcTransaction.inboxPlaces(uri: String): Map<String, Long> =
    InboxItems.select(InboxItems.did, InboxItems.sortAt)
        .where { InboxItems.uri eq uri }
        .associate { it[InboxItems.did] to it[InboxItems.sortAt] }

private fun writtenAt(json: JsonObject): Long? =
    (json["createdAt"] as? JsonPrimitive)?.contentOrNull?.let(Instant::parseOrNull)?.toEpochMilliseconds()

/**
 * Replaces the rows of the text at [uri] with those its stored row gives now: one for each account it mentions, except its writer. An
 * account it already mentioned keeps its place ([places]), one a combined activity takes over from a member keeps the member's, and any
 * other is listed at [place].
 */
private fun JdbcTransaction.indexTextMentions(source: InboxSource, uri: AtUri, places: Map<String, Long>, place: Long) {
    val text = heldText(source, uri)
    val mentioned = text?.let(::mentionedIn).orEmpty().filter { it != text?.author && it.length <= InboxItems.did.width }
    val fromMembers = if (source == InboxSource.ACTIVITY) memberPlaces(uri, mentioned - places.keys) else emptyMap()
    if (places.isNotEmpty()) InboxItems.deleteWhere { InboxItems.uri eq uri.value }
    InboxItems.batchInsert(mentioned) { did ->
        this[InboxItems.did] = did
        this[InboxItems.uri] = uri.value
        this[InboxItems.textKind] = source.token
        this[InboxItems.writerDid] = requireNotNull(text).author
        this[InboxItems.clubDid] = text.club
        this[InboxItems.sortAt] = places[did] ?: fromMembers[did] ?: place
        this[InboxItems.mentions] = true
    }
}

/** For each of [accounts] a member of the combined activity [uri] mentions, the latest place such a mention has. */
private fun JdbcTransaction.memberPlaces(uri: AtUri, accounts: List<String>): Map<String, Long> {
    if (accounts.isEmpty()) return emptyMap()
    val latest = InboxItems.sortAt.max()
    return ActivityMembers.join(InboxItems, JoinType.INNER, ActivityMembers.memberUri, InboxItems.uri)
        .select(InboxItems.did, latest)
        .where { (ActivityMembers.combinedUri eq uri.value) and (InboxItems.did inList accounts) }
        .groupBy(InboxItems.did)
        .mapNotNull { row -> row[latest]?.let { row[InboxItems.did] to it } }
        .toMap()
}

/** The text of [source]'s kind stored for [uri], with its mentions; null when there is none, or no such row. */
private fun JdbcTransaction.heldText(source: InboxSource, uri: AtUri): WrittenText? {
    fun written(row: ResultRow, text: Column<String?>, facets: Column<String?>) =
        WrittenText(uri.authority, row[text].orEmpty(), row[facets])
    return when (source) {
        InboxSource.ACTIVITY ->
            Activities.select(Activities.record)
                .where { Activities.uri eq uri.value }
                .firstOrNull()
                ?.let { AtJson.decodeFromString(ActivityRecord.serializer(), it[Activities.record]) }
                ?.let { WrittenText(uri.authority, it.description.orEmpty(), storedFacets(it.descriptionFacets)) }
        InboxSource.POST ->
            Posts.select(Posts.text, Posts.facets)
                .where { Posts.uri eq uri.value }
                .firstOrNull()
                ?.let { written(it, Posts.text, Posts.facets) }
        InboxSource.TRAIL_REPORT ->
            TrailReports.select(TrailReports.note, TrailReports.facets)
                .where { TrailReports.uri eq uri.value }
                .firstOrNull()
                ?.let { written(it, TrailReports.note, TrailReports.facets) }
        InboxSource.SITE_REPORT ->
            SiteReports.select(SiteReports.note, SiteReports.facets)
                .where { SiteReports.uri eq uri.value }
                .firstOrNull()
                ?.let { written(it, SiteReports.note, SiteReports.facets) }
        InboxSource.BIO ->
            Actors.select(Actors.description, Actors.descriptionFacets)
                .where { (Actors.did eq uri.authority) and (Actors.hasProfile eq true) }
                .firstOrNull()
                ?.takeIf { uri.rkey == ProfileRecord.RKEY }
                ?.let { written(it, Actors.description, Actors.descriptionFacets) }
        InboxSource.THREAD ->
            ClubThreads.select(ClubThreads.clubDid, ClubThreads.text, ClubThreads.facets)
                .where { ClubThreads.uri eq uri.value }
                .firstOrNull()
                ?.let { WrittenText(uri.authority, it[ClubThreads.text].orEmpty(), it[ClubThreads.facets], club = it[ClubThreads.clubDid]) }
        InboxSource.CLUB_ABOUT -> Clubs.select(ClubDescribed).where { Clubs.did eq uri.authority }.firstOrNull()?.let(::clubDescription)
        InboxSource.COMMENT -> error("a comment's rows are indexInboxItems'")
    }
}

/** The address of [club]'s description among the Inbox's texts: its profile, which holds the mentions. */
private fun aboutOf(club: Did): AtUri = AtUri.of(club, Nsid.CLUB_PROFILE, ClubSpaceTypes.SKEY)

/**
 * Writes the Inbox rows of [club]'s description after its about or its profile was stored, which are two records of one text. While the
 * mentions held are another description's (`clubDescription`), the rows stay as they are: a save changes one record and then the other, and
 * rows taken out in between would list everyone again as new. The list leaves them out meanwhile. A name that is new is listed now, or
 * where the profile's date puts it when the record that came wasn't [held] before, as for a club the AppView has just found.
 */
internal fun JdbcTransaction.indexClubDescription(club: Did, held: Boolean, now: Long) {
    val uri = aboutOf(club)
    val row = Clubs.select(ClubDescribed + Clubs.profileCreatedAt).where { Clubs.did eq club.value }.single()
    if (row[Clubs.descriptionFacets] == null) return dropClubDescription(club)
    if (clubDescription(row) == null) return
    val place = if (held) now else inboxPlace(writtenAt = row[Clubs.profileCreatedAt] ?: now, heldAt = now)
    indexTextMentions(InboxSource.CLUB_ABOUT, uri, inboxPlaces(uri.value), place)
}

/** Drops the Inbox rows of [club]'s description. */
internal fun JdbcTransaction.dropClubDescription(club: Did) {
    InboxItems.deleteWhere { InboxItems.uri eq aboutOf(club).value }
}

/** Drops the Inbox rows of a record of [collection] at [uri] once no copy of it is stored, after one was deleted. */
internal fun JdbcTransaction.dropTextMentions(collection: String, uri: AtUri) {
    val source = InboxSource.textIn(collection) ?: return
    if (inboxPlaces(uri.value).isNotEmpty() && heldText(source, uri) == null) InboxItems.deleteWhere { InboxItems.uri eq uri.value }
}

/** Drops the Inbox rows of [author]'s descriptions and bio, before their account's rows go; posts and reports take theirs with them. */
internal fun JdbcTransaction.dropTextMentionsBy(author: Did) {
    InboxItems.deleteWhere { InboxItems.uri inSubQuery Activities.select(Activities.uri).where { Activities.authorDid eq author.value } }
    InboxItems.deleteWhere { InboxItems.uri eq AtUri.of(author, Nsid.ACTOR_PROFILE, ProfileRecord.RKEY).value }
}
