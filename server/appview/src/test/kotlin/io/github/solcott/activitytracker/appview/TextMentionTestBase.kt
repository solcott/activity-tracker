package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.FACETS
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.update

/** What the tests of mentions outside comments share (feed/mentions): a writer for each text that takes them, on the Inbox tests' world. */
open class TextMentionTestBase : InboxTestBase() {
    protected val woods = segmentUri("3kwoods", importer)
    protected val flank = siteUri("3kflank")
    private var visits = 0

    /** Wiggly Woods and Left Flank, where a [rider] may report. */
    protected fun places(vararg rider: String) {
        segment("3kwoods", did = importer, name = "Wiggly Woods")
        site("3kflank", "Left Flank", kind = SiteKind.CRAG)
        setStatus(woods, SegmentStatus.ACTIVE)
        rider.forEach(::wasThere)
    }

    /** [did] was on Wiggly Woods and at Left Flank as the tests start, in an activity nobody else sees. */
    private fun wasThere(did: String) {
        val rkey = "3kthere${visits++}"
        activity(rkey, tier = Visibility.SELF, sport = "climb", did = did, startedAt = "$START")
        runBlocking {
            db.tx {
                SegmentEfforts.insert {
                    it[id] = "there-$rkey"
                    it[segmentUri] = woods
                    it[activityUri] = activityUri(rkey, did)
                    it[trackUri] = trackUri(rkey, did)
                    it[authorDid] = did
                    it[sport] = "ride"
                    it[eBike] = false
                    it[startOffsetS] = 0
                    it[elapsedS] = 600
                    it[visibility] = Visibility.SELF
                    it[startedOn] = "2026-10-15"
                    it[startedAt] = START.toEpochMilliseconds()
                }
                SiteVisits.insert {
                    it[activityUri] = activityUri(rkey, did)
                    it[siteUri] = flank
                    it[trackUri] = trackUri(rkey, did)
                    it[authorDid] = did
                    it[visibility] = Visibility.SELF
                    it[startedOn] = "2026-10-15"
                    it[diveTier] = Visibility.SELF
                }
            }
        }
    }

    protected fun List<RichTextFacet>?.json(field: String) = this?.let { ""","$field":${AtJson.encodeToString(FACETS, it)}""" }.orEmpty()

    /** A facet over `@name` in [text] for each of [named], the test accounts written `@name` there. */
    protected fun mentionsIn(text: String, vararg named: String) =
        named.map { facet(text, "@${it.substringAfterLast(':')}", person(it)) }.ifEmpty { null }

    protected fun at(minute: Int) = run { clock.now = START + minute.minutes }

    /** [writer]'s activity [rkey] described by [text], indexed [minute] minutes in, which is also when it says it was written. */
    @Suppress("LongParameterList") // The record's fields.
    protected fun describes(
        writer: String,
        rkey: String,
        text: String,
        facets: List<RichTextFacet>? = null,
        minute: Int = 0,
        tier: String = Visibility.PUBLIC,
        written: String = "${START + minute.minutes}",
        extra: String = "",
    ): String {
        at(minute)
        put(
            writer,
            Nsid.FEED_ACTIVITY,
            rkey,
            """{"sport":"ride","title":"Tuesday lap","startedAt":"2026-10-14T08:00:00Z","elapsedTime":3600,""" +
                """"description":${quoted(text)}""" +
                """${facets.json("descriptionFacets")}$extra,"createdAt":"$written"}""",
            tier,
        )
        return activityUri(rkey, writer)
    }

    /** [writer]'s quote [rkey] of the post [of], saying [text]. */
    @Suppress("LongParameterList") // The record's fields.
    protected fun quotes(
        writer: String,
        rkey: String,
        of: String,
        text: String,
        facets: List<RichTextFacet>? = null,
        minute: Int = 0,
        tier: String = Visibility.PUBLIC,
    ): String {
        at(minute)
        put(
            writer,
            Nsid.FEED_POST,
            rkey,
            """{"embed":{"${'$'}type":"${Nsid.FEED_POST}#quote","subject":{"uri":"$of","cid":"bafyquoted"}},"text":${quoted(text)}""" +
                """${facets.json("facets")},"createdAt":"${START + minute.minutes}"}""",
            tier,
        )
        return "at://$writer/${Nsid.FEED_POST}/$rkey"
    }

    protected fun reportsTrail(writer: String, rkey: String, note: String, facets: List<RichTextFacet>? = null, minute: Int = 0): String {
        at(minute)
        commit(
            writer,
            Nsid.FEED_TRAIL_REPORT,
            rkey,
            """{"segment":{"uri":"$woods","cid":"bafyseg"},"conditions":["muddy"],"images":[],"note":${quoted(note)}""" +
                """${facets.json("noteFacets")},"createdAt":"${START + minute.minutes}"}""",
        )
        return "at://$writer/${Nsid.FEED_TRAIL_REPORT}/$rkey"
    }

    protected fun reportsCrag(writer: String, rkey: String, note: String, facets: List<RichTextFacet>? = null, minute: Int = 0): String {
        at(minute)
        commit(
            writer,
            Nsid.FEED_SITE_REPORT,
            rkey,
            """{"site":{"uri":"$flank","cid":"bafysite"},"conditions":["damp"],"note":${quoted(note)}""" +
                """${facets.json("noteFacets")},"createdAt":"${START + minute.minutes}"}""",
        )
        return "at://$writer/${Nsid.FEED_SITE_REPORT}/$rkey"
    }

    /** [writer]'s profile, which admits everyone's mentions, with the bio [text]. */
    protected fun bio(writer: String, text: String, facets: List<RichTextFacet>? = null, minute: Int = 0): String {
        at(minute)
        profile(writer, policy = "public", extra = """"description":${quoted(text)}${facets.json("descriptionFacets")},""")
        return "at://$writer/${Nsid.ACTOR_PROFILE}/self"
    }

    protected fun retire(segment: String) = runBlocking {
        db.tx { Segments.update({ Segments.uri eq segment }) { it[status] = SegmentStatus.ARCHIVED } }
    }

    private fun quoted(text: String) = kotlinx.serialization.json.JsonPrimitive(text).toString()
}
