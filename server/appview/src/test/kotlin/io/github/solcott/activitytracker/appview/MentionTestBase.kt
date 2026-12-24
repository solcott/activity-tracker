package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.CommentRecord
import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.ReplyRef
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.placeMention
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.update

/**
 * What the mention tests share (feed/mentions, graph/mention-policy): athletes with profiles and policies, comments with facets, and
 * trails, segments and sites, all through the indexer. Alice writes; bob is mentioned; the ride is carol's.
 */
open class MentionTestBase(clock: Clock = Clock.System) : SegmentTestBase(clock = clock) {
    protected val dave = "did:plc:dave"
    protected val erin = "did:plc:erin"
    protected val labeler = "did:plc:labeler"

    /** [did]'s profile, stating [policy] and named [name] when given. Their handle is their DID's last part at `.test`. */
    protected fun profile(did: String, policy: String? = null, name: String? = null, extra: String = "") =
        commit(
            did,
            Nsid.ACTOR_PROFILE,
            "self",
            """{${name?.let { """"displayName":"$it",""" }.orEmpty()}${policy?.let { """"mentionPolicy":"$it",""" }.orEmpty()}$extra""" +
                """"createdAt":"2026-10-01T00:00:00Z"}""",
        )

    protected fun organization(did: String) =
        commit(
            did,
            Nsid.ACTOR_ORGANIZATION,
            "self",
            """{"kind":"${OrganizationKind.LAND_MANAGER}","createdAt":"2026-11-01T00:00:00Z"}""",
        )

    protected fun account(did: String, active: Boolean, status: String?) = runBlocking {
        indexer.handle(
            JetstreamEvent.Account(did, "2026-10-15T12:00:00.000000Z", account = JetstreamEvent.Account.Body(did, active, status)),
        )
    }

    protected fun unfollow(author: String, subject: String) =
        commit(author, Nsid.GRAPH_FOLLOW, "3kf${author.last()}${subject.last()}", null)

    protected fun unblock(author: String, subject: String) = runBlocking {
        indexer.spaceDelete(space(AthleteSpace.INTERACTIONS, author), Nsid.GRAPH_BLOCK, subject)
    }

    protected fun approve(author: String, follower: String) =
        commit(author, Nsid.GRAPH_FOLLOW_APPROVAL, follower, """{"subject":"$follower","createdAt":"2026-10-02T09:00:00Z"}""")

    /** A facet of [text] over the first [words] in it, naming [feature]. */
    protected fun facet(text: String, words: String, feature: FacetFeature): RichTextFacet {
        val start = text.substringBefore(words).encodeToByteArray().size
        return RichTextFacet(RichTextFacet.ByteSlice(start, start + words.encodeToByteArray().size), listOf(feature))
    }

    protected fun person(did: String) = FacetFeature.Mention(Did(did))

    /**
     * [author]'s comment [rkey] on [subject], dated [minute]: in their repo, or in their interactions space for [audience]. With [root], a
     * reply in its thread, to [parent].
     */
    @Suppress("LongParameterList") // The record's fields.
    protected fun comment(
        rkey: String,
        text: String,
        facets: List<RichTextFacet>?,
        author: String = alice,
        subject: String = activityUri("3krun", carol),
        audience: String? = null,
        root: AtUri? = null,
        minute: Int = 0,
        parent: AtUri? = root,
    ): AtUri {
        val record =
            CommentRecord(
                subject = StrongRef(AtUri(subject), cid = Cid("bafysubject")),
                text = text,
                createdAt = Instant.fromEpochMilliseconds(START + minute * 60_000L),
                facets = facets,
                audience = audience,
                reply =
                    root?.let {
                        ReplyRef(StrongRef(it, cid = Cid("bafyroot")), parent = StrongRef(checkNotNull(parent), cid = Cid("bafyparent")))
                    },
            )
        val json = AtJson.encodeToString(CommentRecord.serializer(), record)
        if (audience == null) commit(author, Nsid.FEED_COMMENT, rkey, json)
        else spaceWrite(space(AthleteSpace.INTERACTIONS, author), Nsid.FEED_COMMENT, rkey, json)
        return AtUri("at://$author/${Nsid.FEED_COMMENT}/$rkey")
    }

    protected fun pathUri(rkey: String) = "at://$importer/${Nsid.FEED_PATH}/$rkey"

    /** A trail named [name] along [line], from the importer's repo. */
    protected fun trail(rkey: String, name: String, line: List<Pair<Double, Double>> = straight) =
        commit(
            importer,
            Nsid.FEED_PATH,
            rkey,
            """{"name":"$name","kind":"trail","lines":["${lineOf(line)}"],"source":"osm","license":"ODbL-1.0",""" +
                """"createdAt":"2026-10-01T00:00:00Z"}""",
        )

    protected fun siteUri(rkey: String, did: String = importer) = "at://$did/${Nsid.FEED_SITE}/$rkey"

    @Suppress("LongParameterList") // The record's fields.
    protected fun site(rkey: String, name: String, kind: String = "dive", did: String = importer, east: Double = 0.0, north: Double = 0.0) {
        val p = at(east, north)
        commit(
            did,
            Nsid.FEED_SITE,
            rkey,
            """{"kind":"$kind","name":"$name","lat":${(p.lat * 1e7).roundToInt()},"lng":${(p.lng * 1e7).roundToInt()},"radius":100,""" +
                """"source":"${if (did == importer) "osm" else "athlete"}","license":"CC0-1.0","createdAt":"2026-10-01T00:00:00Z"}""",
        )
    }

    protected fun setStatus(segment: String, status: String) = runBlocking {
        db.tx { Segments.update({ Segments.uri eq segment }) { it[Segments.status] = status } }
    }

    /** [did]'s handle no longer resolves both ways (identity). */
    protected fun unverify(did: String) = runBlocking {
        db.tx { Actors.update({ Actors.did eq did }) { it[Actors.handle] = Handle.INVALID.value } }
    }

    private var labels = 0L

    /** The trusted labeler puts [value] on [subject]; the test sets `LabelSources.trusted`. */
    protected fun label(subject: String, value: String, neg: Boolean = false) =
        applyTestLabel(db, labeler, subject, value, ++labels, "2026-10-21T10:00:0${labels}Z", labelExtras(neg = neg))

    protected fun place(uri: String) = placeMention(AtUri(uri))

    private companion object {
        /** 2026-10-14T10:00:00Z. */
        const val START = 1_792_058_400_000L
    }
}
