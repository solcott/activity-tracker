@file:Suppress(
    "TooManyFunctions",
) // One reader and one rule per kind of text the Inbox lists, reviewed together for whom each is served to.

package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.ClubThreads
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.InboxItems
import io.github.solcott.activitytracker.appview.db.InboxSource
import io.github.solcott.activitytracker.appview.db.Posts
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.SiteReports
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.TrailReports
import io.github.solcott.activitytracker.appview.db.inChunksToSet
import io.github.solcott.activitytracker.appview.index.REPORTED_KINDS
import io.github.solcott.activitytracker.appview.index.clubDescription
import io.github.solcott.activitytracker.appview.index.storedFacets
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.MentioningText
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

// The texts an Inbox lists beside comments (graph/inbox-updates): descriptions, posts, reports' notes, bios, and clubs' threads and
// descriptions that mention the athlete.

/** A text that could be the viewer's to read: the record that holds it, by its [uri] and kind. */
internal class HeldText(val uri: String, val source: InboxSource)

/**
 * Those of [texts] [viewer] may read where they were written, by the rule each one's own page uses, less those of writers they mute: a
 * description as feeds show its activity ([feedRows]), a post ([postRows]), a report on a place that is served ([reportsListedTo],
 * [siteReportsListedTo]), a bio ([recordShownTo]), a club's thread ([threadsShownTo]) while it isn't taken down, and a club's description
 * ([clubsNaming]). One statement for each kind among them, however many there are.
 */
internal fun JdbcTransaction.readableTexts(texts: List<HeldText>, viewer: Did): Set<String> =
    texts.groupBy({ it.source }, { it.uri }).flatMapTo(mutableSetOf()) { (source, uris) ->
        uris.inChunksToSet { chunk -> readable(source, chunk, viewer) }
    }

private fun JdbcTransaction.readable(source: InboxSource, uris: List<String>, viewer: Did): List<String> =
    when (source) {
        InboxSource.ACTIVITY ->
            Activities.select(Activities.uri)
                .where { (Activities.uri inList uris) and feedRows(viewer) and notMuted(viewer, Activities.authorDid) }
                .map { it[Activities.uri] }
        InboxSource.POST ->
            Posts.select(Posts.uri)
                .where { (Posts.uri inList uris) and postRows(viewer) and notMuted(viewer, Posts.authorDid) }
                .map { it[Posts.uri] }
        InboxSource.TRAIL_REPORT ->
            TrailReports.join(Segments, JoinType.INNER, TrailReports.segmentUri, Segments.uri)
                .select(TrailReports.uri)
                .where { (TrailReports.uri inList uris) and reportsListedTo(viewer) and SegmentPlace.servedTo(viewer) }
                .map { it[TrailReports.uri] }
        InboxSource.SITE_REPORT ->
            SiteReports.join(Sites, JoinType.INNER, SiteReports.siteUri, Sites.uri)
                .select(SiteReports.uri)
                .where { (SiteReports.uri inList uris) and siteReportsListedTo(viewer) and reportedSites(viewer) }
                .map { it[SiteReports.uri] }
        // Through the row itself, whose address is the profile record's, so a label on that record counts too.
        InboxSource.BIO ->
            InboxItems.join(Actors, JoinType.INNER, InboxItems.writerDid, Actors.did)
                .select(InboxItems.uri)
                .where {
                    (InboxItems.did eq viewer.value) and (InboxItems.uri inList uris) and recordListedTo(viewer, Actors.did, InboxItems.uri)
                }
                .map { it[InboxItems.uri] }
        InboxSource.THREAD ->
            threadsShownTo(viewer, ClubThreads.uri) {
                    (ClubThreads.uri inList uris) and
                        clubServed(viewer, ClubThreads.authorDid, ClubThreads.uri, ClubThreads.origin, ClubThreads.cid)
                }
                .map { it[ClubThreads.uri] }
                .toList()
        InboxSource.CLUB_ABOUT -> clubsNaming(viewer, uris)
        InboxSource.COMMENT -> error("comments are judged with their subjects")
    }

/**
 * Those of the clubs' descriptions [uris] that name [viewer] where they may read it: the club's page opens for them ([openClubRows]), they
 * don't mute its account, and the mentions held are for the description as it stands.
 */
private fun JdbcTransaction.clubsNaming(viewer: Did, uris: List<String>): List<String> {
    val clubs = uris.associateBy { AtUri(it).authority }
    return openClubRows(clubs.keys, viewer, notMuted(viewer, Clubs.did))
        .filter { clubDescription(it) != null }
        .map { clubs.getValue(it[Clubs.did]) }
}

/** The [Sites] rows whose reports list opens for [viewer], as `getSiteReports` finds them. */
private fun reportedSites(viewer: Did): Op<Boolean> = SitePlace.servedTo(viewer) and knownKinds() and (Sites.kind inList REPORTED_KINDS)

/** A mention's text as an Inbox item carries it, and where it is. */
internal class ListedText(val text: MentioningText, val subject: NotificationSubject)

/** A text with its mentions, the version of the record it is in ([cid], null for a bio), and where it is once its writer is known. */
private class Written(val text: WrittenText, val cid: String?, val subject: (ProfileViewBasic) -> NotificationSubject)

/**
 * What the Inbox of [viewer] says of [texts], which they may read ([readableTexts]), by URI: the whole text with the mentions they're
 * served and the labels on the record it is in.
 */
internal fun JdbcTransaction.listedTexts(
    texts: List<HeldText>,
    viewer: Did,
    avatars: AvatarUrls,
    clubImages: ClubImageUrls,
): Map<String, ListedText> {
    if (texts.isEmpty()) return emptyMap()
    val written =
        texts.groupBy({ it.source }, { it.uri }).flatMap { (source, uris) -> written(source, uris).entries }.associate { it.toPair() }
    val mentions = servedMentions(written.mapValues { it.value.text }, viewer)
    val (byClubs, byPeople) = written.values.map { it.text }.partition { it.author == it.club }
    val clubs = clubRows(byClubs.map { it.author })
    val authors = basicProfiles(byPeople.map { it.author }, avatars) + clubsAsWriters(clubs.values, clubImages)
    val labels = labelViews(written.mapValues { it.value.cid })
    return written.mapValues { (uri, held) ->
        val author = authors[held.text.author] ?: unknownProfile(held.text.author)
        // A club's description names here only whom its page would: nobody outside it learns who is in it.
        val club = clubs[held.text.author]
        val served = mentions[uri]
        val facets = if (club == null || served == null) served else nameableMentions(club, viewer, served)
        ListedText(
            MentioningText(author = author, text = held.text.text, facets = facets, labels = labels[uri]),
            held.subject(author),
        )
    }
}

private fun textOf(row: ResultRow, author: Column<String>, text: Column<String?>, facets: Column<String?>) =
    WrittenText(row[author], row[text].orEmpty(), row[facets])

private fun JdbcTransaction.written(source: InboxSource, uris: List<String>): Map<String, Written> =
    when (source) {
        InboxSource.ACTIVITY ->
            Activities.select(ActivityNamed + Activities.uri + Activities.cid)
                .where { Activities.uri inList uris }
                .associate { row ->
                    val record = AtJson.decodeFromString(ActivityRecord.serializer(), row[Activities.record])
                    row[Activities.uri] to
                        Written(
                            WrittenText(row[Activities.authorDid], record.description.orEmpty(), storedFacets(record.descriptionFacets)),
                            row[Activities.cid],
                        ) {
                            activitySubject(row, it)
                        }
                }
        InboxSource.POST ->
            Posts.select(Posts.uri, Posts.cid, Posts.authorDid, Posts.text, Posts.facets)
                .where { Posts.uri inList uris }
                .associate { row ->
                    row[Posts.uri] to
                        Written(textOf(row, Posts.authorDid, Posts.text, Posts.facets), row[Posts.cid]) {
                            NotificationSubject.Post(uri = AtUri(row[Posts.uri]), author = it)
                        }
                }
        InboxSource.TRAIL_REPORT -> writtenTrailReports(uris)
        InboxSource.SITE_REPORT -> writtenSiteReports(uris)
        InboxSource.BIO -> {
            val byWriter = uris.associateBy { AtUri(it).authority }
            Actors.select(Actors.did, Actors.description, Actors.descriptionFacets)
                .where { Actors.did inList byWriter.keys }
                .associate { row ->
                    byWriter.getValue(row[Actors.did]) to
                        Written(textOf(row, Actors.did, Actors.description, Actors.descriptionFacets), cid = null) {
                            NotificationSubject.Profile(account = it)
                        }
                }
        }
        InboxSource.THREAD -> writtenThreads(uris)
        InboxSource.CLUB_ABOUT -> {
            val rows = Clubs.selectAll().where { Clubs.did inList uris.map { AtUri(it).authority } }.associateBy { it[Clubs.did] }
            val names = clubNamesShown(rows.values.map { clubIdentityOf(it) })
            uris
                .mapNotNull { uri ->
                    val row = rows[AtUri(uri).authority] ?: return@mapNotNull null
                    val club = row[Clubs.did]
                    clubDescription(row)?.let { text ->
                        uri to Written(text, cid = null) { NotificationSubject.Club(club = Did(club), clubName = names.getValue(club)) }
                    }
                }
                .toMap()
        }
        InboxSource.COMMENT -> error("comments have views of their own")
    }

private fun JdbcTransaction.writtenThreads(uris: List<String>): Map<String, Written> {
    val rows =
        ClubThreads.join(Clubs, JoinType.INNER, ClubThreads.clubDid, Clubs.did)
            .select(ClubThreads.columns + Clubs.did + Clubs.displayName + Clubs.handle)
            .where { ClubThreads.uri inList uris }
            .toList()
    val names = clubNamesShown(rows.map { clubIdentityOf(it) })
    return rows.associate { row ->
        val club = row[ClubThreads.clubDid]
        row[ClubThreads.uri] to
            Written(
                WrittenText(row[ClubThreads.authorDid], row[ClubThreads.text].orEmpty(), row[ClubThreads.facets], club = club),
                row[ClubThreads.cid],
            ) {
                NotificationSubject.Discussion(
                    uri = AtUri(row[ClubThreads.uri]),
                    club = Did(club),
                    clubName = names.getValue(club),
                    title = row[ClubThreads.title],
                )
            }
    }
}

/** The [Clubs] rows of [clubs], by DID. */
private fun JdbcTransaction.clubRows(clubs: List<String>): Map<String, ResultRow> =
    if (clubs.isEmpty()) emptyMap() else Clubs.selectAll().where { Clubs.did inList clubs }.associateBy { it[Clubs.did] }

/** The clubs [rows] as the writers of their descriptions, with the name and picture their pages show. */
private fun JdbcTransaction.clubsAsWriters(rows: Collection<ResultRow>, images: ClubImageUrls): Map<String, ProfileViewBasic> {
    if (rows.isEmpty()) return emptyMap()
    val names = clubNamesShown(rows.map { clubIdentityOf(it) })
    return rows.associate {
        it[Clubs.did] to
            ProfileViewBasic(
                did = Did(it[Clubs.did]),
                handle = Handle(it[Clubs.handle]),
                displayName = names.getValue(it[Clubs.did]),
                avatar = images.clubImageOf(it, it[Clubs.avatarCid]),
            )
    }
}

private fun JdbcTransaction.writtenTrailReports(uris: List<String>): Map<String, Written> =
    TrailReports.join(Segments, JoinType.INNER, TrailReports.segmentUri, Segments.uri)
        .select(
            TrailReports.uri,
            TrailReports.cid,
            TrailReports.authorDid,
            TrailReports.note,
            TrailReports.facets,
            Segments.uri,
            Segments.currentName,
        )
        .where { TrailReports.uri inList uris }
        .associate { row ->
            row[TrailReports.uri] to
                Written(textOf(row, TrailReports.authorDid, TrailReports.note, TrailReports.facets), row[TrailReports.cid]) {
                    reportSubject(row[TrailReports.uri], row[Segments.uri], row[Segments.currentName])
                }
        }

private fun JdbcTransaction.writtenSiteReports(uris: List<String>): Map<String, Written> =
    SiteReports.join(Sites, JoinType.INNER, SiteReports.siteUri, Sites.uri)
        .select(SiteReports.uri, SiteReports.cid, SiteReports.authorDid, SiteReports.note, SiteReports.facets, Sites.uri, Sites.currentName)
        .where { SiteReports.uri inList uris }
        .associate { row ->
            row[SiteReports.uri] to
                Written(textOf(row, SiteReports.authorDid, SiteReports.note, SiteReports.facets), row[SiteReports.cid]) {
                    reportSubject(row[SiteReports.uri], row[Sites.uri], row[Sites.currentName])
                }
        }

private fun reportSubject(uri: String, place: String, name: String) =
    NotificationSubject.Report(uri = AtUri(uri), place = AtUri(place), placeName = name.ifBlank { null })
