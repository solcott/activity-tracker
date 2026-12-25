@file:Suppress("TooManyFunctions") // Whose mentions count and who is served them, kept together so their privacy is reviewed together.

package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubThreads
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.Posts
import io.github.solcott.activitytracker.appview.db.SiteReports
import io.github.solcott.activitytracker.appview.db.TrailReports
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.db.inChunksToSet
import io.github.solcott.activitytracker.appview.index.FACETS
import io.github.solcott.activitytracker.appview.index.resolveHandoffs
import io.github.solcott.activitytracker.appview.index.storedFacets
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.CommentRecord
import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.placeOrNull
import org.jetbrains.exposed.v1.core.Coalesce
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.stringLiteral
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

// Which mentions in a text are served as links (feed/mentions, graph/mention-policy), judged each time it's read: the one rule every text
// that takes mentions goes through. A mention that isn't served is left out without a word, since the reason may be a private block.

/**
 * A text by [author], as served, with the facets its record holds ([stored], a JSON array; null for none). [club] is the club it is in: a
 * thread's or a comment's on one, or that whose description it is, when it is the [author] too.
 */
internal class WrittenText(val author: String, val text: String, val stored: String?, val club: String? = null)

/**
 * The columns a table keeps a text that takes mentions in: what its rows are known by ([key]), its [author], the [text], its [facets] and,
 * for a text of a club's, the [club]. Which rows a viewer is served is each kind's own rule, never said here.
 */
internal class TextColumns(
    val key: Column<String>,
    private val author: Column<String>,
    private val text: Column<out String?>,
    private val facets: Column<String?>,
    private val club: Column<String>? = null,
) {
    /** What [textOf] reads of a row. */
    val all: List<Column<*>> = listOfNotNull(key, author, text, facets, club).distinct()

    /** The text [row] holds, as [shown] when only a part of it is served, in [club]. */
    fun textOf(row: ResultRow, shown: String = row[text].orEmpty(), club: String? = this.club?.let { row[it] }): WrittenText =
        WrittenText(row[author], shown, row[facets], club)
}

internal val PostText = TextColumns(Posts.uri, Posts.authorDid, Posts.text, Posts.facets)
internal val CommentText = TextColumns(Comments.uri, Comments.authorDid, Comments.text, Comments.facets)
internal val TrailReportText = TextColumns(TrailReports.uri, TrailReports.authorDid, TrailReports.note, TrailReports.facets)
internal val SiteReportText = TextColumns(SiteReports.uri, SiteReports.authorDid, SiteReports.note, SiteReports.facets)
internal val ThreadText = TextColumns(ClubThreads.uri, ClubThreads.authorDid, ClubThreads.text, ClubThreads.facets, ClubThreads.clubDid)

/** An athlete's bio, known by their DID. */
internal val BioText = TextColumns(Actors.did, Actors.did, Actors.description, Actors.descriptionFacets)

/** The description of the activity this is, by [author]. */
internal fun ActivityRecord.descriptionBy(author: String): WrittenText =
    WrittenText(author, description.orEmpty(), storedFacets(descriptionFacets))

/** [servedMentions] of the texts [rows] hold in [columns], by their [TextColumns.key]. */
internal fun JdbcTransaction.servedMentions(
    rows: List<ResultRow>,
    columns: TextColumns,
    viewer: Did?,
): Map<String, List<RichTextFacet>> = servedMentions(rows.associate { it[columns.key] to columns.textOf(it) }, viewer)

/**
 * The facets to serve [viewer] with each of [texts] (by any key), a text with none being absent. A person's mention is served while their
 * account may be shown to the viewer ([accountShownTo]) and admits its writer's ([MentionRule]); a place's while its page opens for the
 * viewer ([placesOpenTo]). A fixed number of queries, however many texts and mentions there are.
 */
internal fun <K> JdbcTransaction.servedMentions(texts: Map<K, WrittenText>, viewer: Did?): Map<K, List<RichTextFacet>> {
    val sound = texts.mapNotNull { (key, text) -> soundFacets(text).ifEmpty { null }?.let { key to it } }.toMap()
    if (sound.isEmpty()) return emptyMap()
    val features = sound.values.flatten().flatMap { it.features }
    val named = features.mapNotNullTo(mutableSetOf()) { (it as? FacetFeature.Mention)?.did?.value }
    val shown = named.inChunksToSet { chunk ->
        Actors.select(Actors.did).where { (Actors.did inList chunk) and accountShownTo(viewer, Actors.did) }.map { it[Actors.did] }
    }
    val rule =
        mentionRule(
            writers = sound.keys.mapTo(mutableSetOf()) { texts.getValue(it).author },
            accounts = shown,
            clubs = sound.keys.mapNotNullTo(mutableSetOf()) { texts.getValue(it).club },
        )
    val places = placesOpenTo(viewer, features.mapNotNullTo(mutableSetOf()) { it.placeOrNull() })
    return sound
        .mapValues { (key, facets) ->
            val text = texts.getValue(key)
            facets.mapNotNull { facet ->
                val served =
                    facet.features.filter { feature ->
                        if (feature is FacetFeature.Mention)
                            feature.did.value.let { it in shown && rule.admits(text.author, it, text.club) }
                        else feature.placeOrNull() in places
                    }
                served.ifEmpty { null }?.let { facet.copy(features = it) }
            }
        }
        .filterValues { it.isNotEmpty() }
}

/**
 * The mentions [text] holds that a client can draw, in the text's order: a range of whole UTF-8 characters inside the text, not empty, that
 * overlaps none before it, naming a person or a place. Links, hashtags and features we don't know are dropped, so they never shadow one.
 */
private fun soundFacets(text: WrittenText): List<RichTextFacet> {
    if (text.stored == null) return emptyList()
    val bytes = text.text.encodeToByteArray()
    var free = 0
    return AtJson.decodeFromString(FACETS, text.stored)
        .mapNotNull { facet ->
            facet.features
                .filter { it is FacetFeature.Mention || it.placeOrNull() != null }
                .ifEmpty { null }
                ?.let { facet.copy(features = it) }
        }
        .filter { (index) -> index.byteStart in 0..<index.byteEnd && bytes.splitsAt(index.byteStart) && bytes.splitsAt(index.byteEnd) }
        .sortedBy { it.index.byteStart }
        .filter { (index) -> (index.byteStart >= free).also { if (it) free = index.byteEnd } }
}

/**
 * The accounts [text] mentions, each once, in its order, at most [CommentRecord.MAX_FACETS]: those a served facet could name
 * ([servedMentions]), so nobody is told of a mention that no reader could see.
 */
internal fun mentionedIn(text: WrittenText): List<String> =
    soundFacets(text)
        .flatMap { it.features }
        .mapNotNull { (it as? FacetFeature.Mention)?.did?.value }
        .distinct()
        .take(CommentRecord.MAX_FACETS)

/** Whether a UTF-8 text may be cut at [offset]: inside it or at its end, and not within a character. */
private fun ByteArray.splitsAt(offset: Int): Boolean =
    offset == size || (offset in indices && this[offset].toInt() and TOP_BITS != CONTINUATION)

/** A UTF-8 continuation byte's top two bits, `10`. */
private const val TOP_BITS = 0xC0
private const val CONTINUATION = 0x80

/**
 * [MentionRule] in SQL for one [writer], to search accounts by: those whose policy admits them. Like [MentionRule.refusal] it leaves a
 * block to its caller ([accountShownTo]).
 */
internal fun mentionableBy(writer: String): Op<Boolean> {
    val follows = Actors.did inSubQuery effectivelyFollowedBy(writer)
    val followedBack = Actors.did inSubQuery effectiveFollowersOf(writer)
    // Never null, so the rule's negation finds those who chose nothing too.
    val policy = Coalesce(Actors.mentionPolicy, stringLiteral(""))
    return (Actors.did eq writer) or mentionableByAll() or (follows and ((policy eq MentionPolicy.FOLLOWERS) or followedBack))
}

/** [openToAll] in SQL, to search accounts by: never null, so its negation finds everyone else. */
internal fun mentionableByAll(): Op<Boolean> {
    val organization = exists(Organizations.select(Organizations.did).where { Organizations.did eq Actors.did })
    return (Coalesce(Actors.mentionPolicy, stringLiteral("")) eq MentionPolicy.PUBLIC) or (Actors.mentionPolicy.isNull() and organization)
}

/**
 * Whose mentions each of a group of accounts admits (graph/mention-policy), as their policies, follows, blocks and places in clubs stand
 * now. [members] are the confirmed members among them and their writers.
 */
internal class MentionRule(
    private val policies: Map<String, String>,
    private val relations: Relations,
    private val members: Set<ClubMembership> = emptySet(),
) {
    /**
     * The policy of [account] when it doesn't admit [writer]'s mention; null when it does. A block between them is no policy's to tell:
     * callers leave such an account out first ([admits], or [accountShownTo] for a viewer).
     */
    fun refusal(writer: String, account: String): String? {
        val policy = policies[account] ?: MentionPolicy.MUTUALS
        val admitted =
            writer == account ||
                when (policy) {
                    MentionPolicy.PUBLIC -> true
                    MentionPolicy.FOLLOWERS -> relations.follows(writer, account)
                    else -> relations.mutual(writer, account)
                }
        return policy.takeUnless { admitted }
    }

    /**
     * Whether a mention of [account] by [writer] counts, in a text of [club]'s when it names one: they're in no block, and its policy
     * admits them or the club does. A club admits its members to its threads, and names its own in its description, where a follow or a
     * mutual admits no club: a link there may only ever say Public, or a member.
     */
    fun admits(writer: String, account: String, club: String? = null): Boolean =
        !relations.blocked(writer, account) &&
            when (club) {
                null -> refusal(writer, account) == null
                writer -> ClubMembership(club, account) in members || policies[account] == MentionPolicy.PUBLIC
                else ->
                    (ClubMembership(club, writer) in members && ClubMembership(club, account) in members) ||
                        refusal(writer, account) == null
            }
}

/**
 * The rule for mentions of [accounts] by [writers], in texts of [clubs] among others. An account that states no policy admits mutuals, or
 * everyone once it has declared itself an organization (clubs/organization-accounts), so a declaration changes it without a reindex.
 */
internal fun JdbcTransaction.mentionRule(
    writers: Collection<String>,
    accounts: Collection<String>,
    clubs: Collection<String> = emptySet(),
): MentionRule =
    MentionRule(mentionPolicies(accounts), relationsBetween(writers, accounts), confirmedMembersAmong(clubs, writers + accounts))

/** That [member] is a confirmed member of [club]. */
internal data class ClubMembership(val club: String, val member: String)

/** The confirmed members of [clubs] among [accounts]; no query without a club. */
private fun JdbcTransaction.confirmedMembersAmong(clubs: Collection<String>, accounts: Collection<String>): Set<ClubMembership> =
    if (clubs.isEmpty()) emptySet()
    else
        accounts.distinct().inChunksToSet { chunk ->
            ClubMembers.select(ClubMembers.clubDid, ClubMembers.memberDid)
                .where { (ClubMembers.clubDid inList clubs) and (ClubMembers.memberDid inList chunk) and confirmedMember() }
                .map { ClubMembership(it[ClubMembers.clubDid], it[ClubMembers.memberDid]) }
        }

/** Those of [accounts] who let everyone mention them, as [mentionRule] says. */
internal fun JdbcTransaction.openToAll(accounts: Collection<String>): Set<String> =
    mentionPolicies(accounts).filterValues { it == MentionPolicy.PUBLIC }.keys

/** Whom each of [accounts] admits mentions by, as [mentionRule] says; one we hold nothing of is absent. */
private fun JdbcTransaction.mentionPolicies(accounts: Collection<String>): Map<String, String> =
    accounts
        .inChunks { chunk ->
            Actors.join(Organizations, JoinType.LEFT, Actors.did, Organizations.did)
                .select(Actors.did, Actors.mentionPolicy, Organizations.did)
                .where { Actors.did inList chunk }
                .map {
                    val organization = it.getOrNull(Organizations.did) != null
                    val default = if (organization) MentionPolicy.PUBLIC else MentionPolicy.MUTUALS
                    it[Actors.did] to (it[Actors.mentionPolicy] ?: default)
                }
        }
        .toMap()

/** Whom [account] admits mentions by, as [mentionRule] says. */
internal fun JdbcTransaction.mentionPolicyOf(account: String): String = mentionPolicies(listOf(account))[account] ?: MentionPolicy.MUTUALS

/**
 * Those of [places] (paths, segments and sites) whose page opens for [viewer]: served to them ([Place.servedTo], [pathServed]) and not
 * hidden from them by a label ([unhidden]). A handed-off segment's or site's old URI opens its successor, as its page does.
 */
internal fun JdbcTransaction.placesOpenTo(viewer: Did?, places: Set<AtUri>): Set<AtUri> {
    if (places.isEmpty()) return emptySet()
    val byCollection = places.groupBy({ it.collection }, { it.value })
    val open =
        byCollection[Nsid.FEED_PATH].orEmpty().inChunksToSet { chunk ->
            Paths.select(Paths.uri)
                .where { (Paths.uri inList chunk) and pathServed() and unhidden(viewer, Paths.authorDid, Paths.uri) }
                .map { it[Paths.uri] }
        } +
            openPlaces(viewer, SegmentPlace, byCollection[Nsid.FEED_SEGMENT].orEmpty()) +
            openPlaces(viewer, SitePlace, byCollection[Nsid.FEED_SITE].orEmpty(), knownKinds())
    return places.filterTo(mutableSetOf()) { it.value in open }
}

/** Those of [asked], URIs of one kind of place, that open for [viewer] themselves or through a handoff, among the rows [admitted]. */
private fun JdbcTransaction.openPlaces(viewer: Did?, place: Place, asked: List<String>, admitted: Op<Boolean> = Op.TRUE): Set<String> {
    if (asked.isEmpty()) return emptySet()
    fun among(uris: Collection<String>, rule: Op<Boolean>) = uris.inChunksToSet { chunk ->
        place.table.select(place.uri).where { (place.uri inList chunk) and rule }.map { it[place.uri] }
    }
    val indexed = among(asked, Op.TRUE)
    val successors = resolveHandoffs(asked.filterNot { it in indexed }) { among(it, Op.TRUE) }
    val open = among(indexed + successors.values, place.servedTo(viewer) and unhidden(viewer, place.author, place.uri) and admitted)
    return asked.filterTo(mutableSetOf()) { (successors[it] ?: it) in open }
}
