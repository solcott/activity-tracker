package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.InboxItems
import io.github.solcott.activitytracker.appview.db.InboxSource
import io.github.solcott.activitytracker.appview.db.Posts
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.SiteReports
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.TrailReports
import io.github.solcott.activitytracker.appview.db.inChunksToSet
import io.github.solcott.activitytracker.appview.index.REPORTED_KINDS
import io.github.solcott.activitytracker.appview.index.storedFacets
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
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

// The texts an Inbox lists beside comments (graph/inbox-updates): descriptions, posts, reports' notes and bios that mention the athlete.

/** A text that could be the viewer's to read: the record that holds it, by its [uri] and kind. */
internal class HeldText(val uri: String, val source: InboxSource)

/**
 * Those of [texts] [viewer] may read where they were written, by the rule each one's own page uses, less those of writers they mute: a
 * description as feeds show its activity ([feedRows]), a post ([postRows]), a report on a place that is served ([reportsListedTo],
 * [siteReportsListedTo]), and a bio ([recordShownTo]). One statement for each kind among them, however many there are.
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
        InboxSource.COMMENT -> error("comments are judged with their subjects")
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
internal fun JdbcTransaction.listedTexts(texts: List<HeldText>, viewer: Did, avatars: AvatarUrls): Map<String, ListedText> {
    if (texts.isEmpty()) return emptyMap()
    val written =
        texts.groupBy({ it.source }, { it.uri }).flatMap { (source, uris) -> written(source, uris).entries }.associate { it.toPair() }
    val mentions = servedMentions(written.mapValues { it.value.text }, viewer)
    val authors = basicProfiles(written.values.map { it.text.author }, avatars)
    val labels = labelViews(written.mapValues { it.value.cid })
    return written.mapValues { (uri, held) ->
        val author = authors[held.text.author] ?: unknownProfile(held.text.author)
        ListedText(
            MentioningText(author = author, text = held.text.text, facets = mentions[uri], labels = labels[uri]),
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
        InboxSource.COMMENT -> error("comments have views of their own")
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
