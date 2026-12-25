package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.api.MediaUrls
import io.github.solcott.activitytracker.appview.api.SegmentViews
import io.github.solcott.activitytracker.appview.api.SiteViews
import io.github.solcott.activitytracker.appview.api.trailReportViews
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityGear
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Posts
import io.github.solcott.activitytracker.appview.db.SiteReports
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.TrailReports
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.FACETS
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivitiesByStart
import io.github.solcott.activitytracker.lexicon.app.GetGearActivities
import io.github.solcott.activitytracker.lexicon.app.GetImportBatch
import io.github.solcott.activitytracker.lexicon.app.GetPost
import io.github.solcott.activitytracker.lexicon.app.GetProfile
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.GetSite
import io.github.solcott.activitytracker.lexicon.app.GetSiteReports
import io.github.solcott.activitytracker.lexicon.app.GetSiteVisits
import io.github.solcott.activitytracker.lexicon.app.GetTimeline
import io.github.solcott.activitytracker.lexicon.app.GetTrailReports
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.PostEmbedView
import io.github.solcott.activitytracker.lexicon.app.QuotedPost
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.activities
import io.github.solcott.activitytracker.lexicon.graphemeCount
import io.ktor.client.HttpClient
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Transaction
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.statements.StatementContext
import org.jetbrains.exposed.v1.core.statements.StatementInterceptor
import org.jetbrains.exposed.v1.core.statements.api.PreparedStatementApi
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Mentions in descriptions, posts, reports' notes and bios (feed/mentions): how they are stored, and to whom they are served. */
class TextMentionsTest : TextMentionTestBase() {
    @AfterTest
    fun untrust() {
        LabelSources.trusted = emptyList()
    }

    private fun stored(facets: Column<String?>, uri: Column<String>, of: String): String? = runBlocking {
        db.tx { facets.table.let { it.select(facets).where { uri eq of }.single()[facets] } }
    }

    private fun storedRecord(uri: String): ActivityRecord = runBlocking {
        db.tx {
            AtJson.decodeFromString(
                ActivityRecord.serializer(),
                Activities.selectAll().where { Activities.uri eq uri }.single()[Activities.record],
            )
        }
    }

    /** The words [facets] cover in [text]. */
    private fun words(text: String?, facets: List<RichTextFacet>?) = facets?.map { (index) ->
        text!!.encodeToByteArray().copyOfRange(index.byteStart, index.byteEnd).decodeToString()
    }

    private fun List<RichTextFacet>?.dids() = this?.flatMap { it.features }?.filterIsInstance<FacetFeature.Mention>()?.map { it.did.value }

    // ---------------------------------------------------------------- Stored

    @Test
    fun everyTextsMentionsAreStoredWithIt() {
        places(dave)
        val text = "Hi @bob, hi"
        val facets = mentionsIn(text, bob)
        val post = quotes(dave, "3kq", post(carol), text, facets)
        val trail = reportsTrail(dave, "3kt", text, facets)
        val crag = reportsCrag(dave, "3kc", text, facets)
        bio(dave, text, facets)
        val held =
            listOf(
                stored(Posts.facets, Posts.uri, post),
                stored(TrailReports.facets, TrailReports.uri, trail),
                stored(SiteReports.facets, SiteReports.uri, crag),
                stored(Actors.descriptionFacets, Actors.did, dave),
            )
        held.forEach { assertEquals(facets, AtJson.decodeFromString(FACETS, assertNotNull(it))) }

        quotes(dave, "3kq", post(carol), text)
        reportsTrail(dave, "3kt", text)
        reportsCrag(dave, "3kc", text)
        bio(dave, text)
        assertNull(stored(Posts.facets, Posts.uri, post), "a rewrite without them")
        assertNull(stored(TrailReports.facets, TrailReports.uri, trail))
        assertNull(stored(SiteReports.facets, SiteReports.uri, crag))
        assertNull(stored(Actors.descriptionFacets, Actors.did, dave))
    }

    @Test
    fun aDeletedProfileTakesItsBiosMentions() {
        bio(dave, "With @bob", mentionsIn("With @bob", bob))
        commit(dave, Nsid.ACTOR_PROFILE, "self", null)
        assertNull(stored(Actors.descriptionFacets, Actors.did, dave))
    }

    @Test
    fun aCopyThatTakesOverBringsItsOwnMentions() {
        val quoted = post(carol)
        quotes(dave, "3kq", quoted, "With @bob", mentionsIn("With @bob", bob), tier = Visibility.FOLLOWERS)
        val post = quotes(dave, "3kq", quoted, "With @erin", mentionsIn("With @erin", erin))
        remove(dave, Nsid.FEED_POST, "3kq", tier = Visibility.FOLLOWERS)
        assertEquals(true, stored(Posts.facets, Posts.uri, post)?.contains(erin))
        quotes(dave, "3kq", quoted, "With @bob", mentionsIn("With @bob", bob), tier = Visibility.FOLLOWERS)
        remove(dave, Nsid.FEED_POST, "3kq", tier = Visibility.FOLLOWERS)
        assertEquals(true, stored(Posts.facets, Posts.uri, post)?.contains(erin), "the public copy again")
    }

    @Test
    fun blankLinesBeforeATextMoveItsMentions() {
        val text = "\n\n@bob found it"
        val post = quotes(dave, "3kq", post(carol), text, mentionsIn(text, bob))
        val facets = AtJson.decodeFromString(FACETS, stored(Posts.facets, Posts.uri, post)!!)
        val served = runBlocking { db.tx { Posts.selectAll().where { Posts.uri eq post }.single()[Posts.text] } }
        assertEquals("@bob found it", served)
        assertEquals(listOf("@bob"), words(served, facets))
    }

    @Test
    fun aDescriptionCutThroughAMentionLeavesItPlain() {
        val text = "🚵🏽".repeat(100) + "@bob " + "🚵🏽".repeat(890) + " @carol " + "🚵🏽".repeat(200)
        assertEquals(1_000, graphemeCount("🚵🏽".repeat(100) + "@bob " + "🚵🏽".repeat(890) + " @car"))
        val uri = describes(dave, "3kd", text, mentionsIn(text, bob, carol))
        val record = storedRecord(uri)
        assertEquals(ActivityRecord.MAX_DESCRIPTION_GRAPHEMES, graphemeCount(record.description!!))
        assertEquals(true, record.description!!.endsWith(" @car"))
        assertEquals(listOf("@bob"), words(record.description, record.descriptionFacets))
    }

    // ---------------------------------------------------------------- Served

    // What's current goes by the clock, which the test server's own views don't share with the test.
    private val avatars = AvatarUrls("https://appview.test")
    private val media = MediaUrls("https://appview.test")
    private val segmentViews by lazy { SegmentViews(db, avatars, clock, segmentImporter = Did(importer), media = media) }
    private val siteViews by lazy { SiteViews(db, avatars, clock, Did(importer), media = media) }

    /** Each text that takes mentions, all by dave naming bob and Wiggly Woods, as a reader is served them. */
    private suspend fun HttpClient.served(viewer: String?): Map<String, List<RichTextFacet>?> {
        val post = xrpcOk(GetPost.method, mapOf("uri" to "at://$dave/${Nsid.FEED_POST}/3kq"), viewer).post
        val quoting = xrpcOk(GetPost.method, mapOf("uri" to "at://$erin/${Nsid.FEED_POST}/3kqq"), viewer).post
        val segment = segmentViews.segment(viewer?.let(::Did), GetSegment.Params(AtUri(woods))).segment
        val site = siteViews.site(viewer?.let(::Did), GetSite.Params(AtUri(flank))).site
        return mapOf(
            "description" to xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3kd", dave)), viewer).activity.descriptionFacets,
            "post" to post.facets,
            "quoted" to assertIs<QuotedPost.Post>(assertIs<PostEmbedView.Quote>(quoting.embed).quoted).facets,
            "bio" to xrpcOk(GetProfile.method, mapOf("actor" to dave), viewer).descriptionFacets,
            "trail reports" to xrpcOk(GetTrailReports.method, mapOf("segment" to woods), viewer).reports.single().noteFacets,
            "newest trail note" to segment.conditions?.latestNote?.noteFacets,
            "crag reports" to xrpcOk(GetSiteReports.method, mapOf("site" to flank), viewer).reports.single().noteFacets,
            "newest crag note" to site.cragConditions?.latestNote?.noteFacets,
        )
    }

    private fun writeEachText() {
        places(dave)
        val text = "@bob on Wiggly Woods"
        val facets = listOf(facet(text, "@bob", person(bob)), facet(text, "Wiggly Woods", place(woods)))
        describes(dave, "3kd", text, facets)
        val post = quotes(dave, "3kq", post(carol), text, facets)
        quotes(erin, "3kqq", post, "Look", null)
        reportsTrail(dave, "3kt", text, facets)
        reportsCrag(dave, "3kc", text, facets)
        bio(dave, text, facets)
    }

    @Test
    fun everyTextServesThePersonByTheirPolicyAndBlocks() = served {
        writeEachText()
        val people = { texts: Map<String, List<RichTextFacet>?> -> texts.mapValues { it.value.dids() } }
        assertEquals(setOf(emptyList()), people(served(alice)).values.toSet(), "bob admits mutuals alone: ${served(alice)}")
        profile(bob, policy = MentionPolicy.PUBLIC)
        assertEquals(setOf(listOf(bob)), people(served(alice)).values.toSet())
        assertEquals(setOf(listOf(bob)), people(served(null)).values.toSet(), "signed out")
        block(bob, alice)
        assertEquals(setOf(emptyList()), people(served(alice)).values.toSet(), "a reader he blocks")
        assertEquals(setOf(listOf(bob)), people(served(erin)).values.toSet(), "and nobody else")
        block(bob, dave)
        assertEquals(setOf(emptyList()), people(served(erin)).values.toSet(), "the writer he blocks")
    }

    @Test
    fun someoneHiddenSignedOutIsPlainInEveryText() = served {
        writeEachText()
        profile(bob, policy = MentionPolicy.PUBLIC, extra = """"hideWhenSignedOut":true,""")
        assertEquals(setOf(emptyList()), served(null).mapValues { it.value.dids() }.values.toSet())
        assertEquals(setOf(listOf(bob)), served(alice).mapValues { it.value.dids() }.values.toSet())
    }

    @Test
    fun aPlaceTakenDownIsPlainInEveryText() = served {
        places(dave)
        trail("ridge", "Ridge Trail")
        val text = "On Ridge Trail"
        val facets = listOf(facet(text, "Ridge Trail", place(pathUri("ridge"))))
        describes(dave, "3kd", text, facets)
        val post = quotes(dave, "3kq", post(carol), text, facets)
        quotes(erin, "3kqq", post, "Look", null)
        reportsTrail(dave, "3kt", text, facets)
        reportsCrag(dave, "3kc", text, facets)
        bio(dave, text, facets)
        assertEquals(setOf(1), served(alice).values.map { it?.size }.toSet())
        LabelSources.trusted = listOf(labeler)
        label(pathUri("ridge"), "!takedown")
        assertEquals(setOf<Int?>(null), served(alice).values.map { it?.size }.toSet())
    }

    // ---------------------------------------------------------------- An activity's record

    /** Dave's ride [uri] as each query that lists activities serves it to [viewer]. */
    private suspend fun HttpClient.everywhere(uri: String, viewer: String?): Map<String, ActivityView> {
        val of = mapOf("actor" to dave)
        val lists =
            mapOf(
                "getActivity" to listOf(xrpcOk(GetActivity.method, mapOf("uri" to uri), viewer).activity),
                "getAuthorActivities" to xrpcOk(GetAuthorActivities.method, of, viewer).activities,
                "getAuthorActivitiesByStart" to
                    xrpcOk(
                            GetAuthorActivitiesByStart.method,
                            of + mapOf("since" to "2026-10-01T00:00:00Z", "until" to "2026-11-01T00:00:00Z"),
                            viewer,
                        )
                        .activities,
                "getImportBatch" to xrpcOk(GetImportBatch.method, of + ("batch" to BATCH), viewer).activities,
                "getSiteVisits" to xrpcOk(GetSiteVisits.method, mapOf("site" to flank), viewer).visits,
                "getGearActivities" to
                    xrpcOk(GetGearActivities.method, mapOf("uri" to "at://$dave/${Nsid.GEAR_ITEM}/3kg"), viewer).activities,
            ) + viewer?.let { mapOf("getTimeline" to xrpcOk(GetTimeline.method, emptyMap(), it).activities) }.orEmpty()
        return lists.mapValues { (query, views) -> assertNotNull(views.find { it.uri.value == uri }, "$query for $viewer") }
    }

    @Test
    fun onlyItsAuthorIsServedTheMentionsAsWritten() = served {
        places()
        commit(dave, Nsid.GEAR_ITEM, "3kg", """{"name":"Bike","type":"bike","createdAt":"2026-10-01T09:00:00Z"}""")
        val text = "With @bob"
        val facets = mentionsIn(text, bob)
        val extra = ""","importBatch":"$BATCH","gear":["at://$dave/${Nsid.GEAR_ITEM}/3kg"]"""
        val uri = describes(dave, "3kd", text, facets, extra = extra)
        runBlocking {
            db.tx {
                SiteVisits.insert {
                    it[activityUri] = uri
                    it[siteUri] = flank
                    it[trackUri] = trackUri("3kd", dave)
                    it[authorDid] = dave
                    it[visibility] = Visibility.PUBLIC
                    it[startedOn] = "2026-10-14"
                    it[diveTier] = Visibility.PUBLIC
                }
            }
        }
        assertEquals(1, runBlocking { db.tx { ActivityGear.selectAll().count() } })
        follow(alice, dave)
        follow(bob, dave)
        follow(erin, dave)

        everywhere(uri, dave).forEach { (query, view) ->
            assertEquals(facets, view.record.descriptionFacets, "$query: hers to edit, though bob admits only mutuals")
            assertNull(view.descriptionFacets, "$query: and no link while he doesn't")
        }
        profile(bob, policy = MentionPolicy.PUBLIC)
        block(bob, erin)
        everywhere(uri, dave).forEach { (query, view) -> assertEquals(facets, view.descriptionFacets, query) }
        for (viewer in listOf(alice, bob, erin, null)) {
            everywhere(uri, viewer).forEach { (query, view) ->
                assertNull(view.record.descriptionFacets, "$query for $viewer")
                assertEquals(text, view.record.description)
                assertEquals(facets.takeIf { viewer != erin }, view.descriptionFacets, "$query for $viewer")
            }
        }
    }

    // ---------------------------------------------------------------- What it costs

    @Test
    fun aPagesQueriesDontGrowWithItsMentions() {
        val people = (0 until 12).map { "did:plc:p$it" }.onEach { profile(it, policy = MentionPolicy.PUBLIC) }
        places(*people.toTypedArray())
        val uris = people.mapIndexed { i, did ->
            val next = people[(i + 1) % people.size]
            val text = "@${next.substringAfterLast(':')} knows"
            reportsTrail(did, "3kt$i", text, mentionsIn(text, next), minute = i)
        }
        fun statements(asked: Int): Int = runBlocking {
            db.tx {
                val rows = TrailReports.selectAll().toList().filter { it[TrailReports.uri] in uris.take(asked) }
                var count = 0
                registerInterceptor(
                    object : StatementInterceptor {
                        override fun beforeExecution(transaction: Transaction, context: StatementContext) {
                            count++
                        }

                        override fun afterExecution(
                            transaction: Transaction,
                            contexts: List<StatementContext>,
                            executedStatement: PreparedStatementApi,
                        ) = Unit
                    },
                )
                val views = trailReportViews(rows, Did(erin), 0, avatars, media)
                assertEquals(asked, views.sumOf { it.noteFacets.orEmpty().size })
                count
            }
        }
        statements(1) // The first read also loads the reserved names, which the process then keeps.
        assertEquals(statements(1), statements(people.size))
    }

    private companion object {
        const val BATCH = "3m5zzzzzzzzz2"
    }
}
