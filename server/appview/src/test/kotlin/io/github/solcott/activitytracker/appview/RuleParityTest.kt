package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.api.SpaceAccess
import io.github.solcott.activitytracker.appview.api.Subject
import io.github.solcott.activitytracker.appview.api.accountServed
import io.github.solcott.activitytracker.appview.api.admittedComments
import io.github.solcott.activitytracker.appview.api.blocked
import io.github.solcott.activitytracker.appview.api.blockedAmong
import io.github.solcott.activitytracker.appview.api.boardShows
import io.github.solcott.activitytracker.appview.api.commentTier
import io.github.solcott.activitytracker.appview.api.commentsVisibleTo
import io.github.solcott.activitytracker.appview.api.effectivelyFollowedBy
import io.github.solcott.activitytracker.appview.api.feedRows
import io.github.solcott.activitytracker.appview.api.isAccountServed
import io.github.solcott.activitytracker.appview.api.isBlocked
import io.github.solcott.activitytracker.appview.api.notBlocked
import io.github.solcott.activitytracker.appview.api.ownOrFollowed
import io.github.solcott.activitytracker.appview.api.pairRuleHolds
import io.github.solcott.activitytracker.appview.api.served
import io.github.solcott.activitytracker.appview.api.timelineVisibleTo
import io.github.solcott.activitytracker.appview.api.visibleTo
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityGroupPairs
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.GroupPrefs
import io.github.solcott.activitytracker.appview.labels.LabelStore
import io.github.solcott.activitytracker.appview.segments.mayPair
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GroupMode
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.isOn
import io.github.solcott.activitytracker.lexicon.atproto.ManagedSpace.CheckAccess
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.stringParam
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

/**
 * Rules kept twice, once in Kotlin and once as SQL (or as two SQL shapes), checked against each other over the same fixtures, so a change
 * to one side that the other misses fails here: `mayPair` against `pairRuleHolds`, `SpaceAccess.canRead` against `visibleTo`'s tier
 * admission (over every follow, approval and block between two athletes too), `commentTier` against `commentsVisibleTo`, and the recording
 * rule `hydrate` lists recordings by (in Kotlin, at their primary's visibility) against the one feeds hide them by (`feedRows`, in SQL),
 * `isBlocked` and `blockedAmong` against `blocked`, and `isAccountServed` against `accountServed` and `served`.
 *
 * Alice is the athlete. Bob follows her; carol and she follow each other; dave follows no one she knows but erin, whose follows need
 * approval and who hasn't approved him; erin follows alice, who blocks her.
 */
class RuleParityTest : CommentTestBase() {
    private val viewers = listOf(bob, carol, dave, erin)

    private fun seed() {
        listOf(alice, bob, carol, dave).forEach { commit(it, Nsid.ACTOR_PROFILE, "self", """{"displayName":"${it.last()}"}""") }
        commit(erin, Nsid.ACTOR_PROFILE, "self", """{"displayName":"e","followPolicy":"approve"}""")
        follow(bob, alice)
        follow(carol, alice)
        follow(alice, carol)
        follow(dave, erin)
        follow(erin, alice)
        runBlocking {
            indexer.spaceWrite(
                SpaceUri.of(Did(alice), Nsid.SPACE_ATHLETE, AthleteSpace.INTERACTIONS),
                Nsid.GRAPH_BLOCK,
                erin,
                "bafyblock",
                AtJson.parseToJsonElement("""{"subject":"$erin","createdAt":"2026-10-01T09:00:00Z"}""").jsonObject,
            )
        }
    }

    @Test
    fun mayPairAgreesWithPairRuleHolds() {
        seed()
        val pairs = listOf(alice to bob, bob to alice, alice to carol, alice to dave, alice to erin, dave to erin, bob to carol)
        val modes = listOf(GroupMode.OFF, GroupMode.CONNECTED, GroupMode.ANYONE, "sometimes")
        val outcomes = mutableSetOf<Pair<String, Boolean>>()
        for ((a, b) in pairs) for (modeA in modes) for (modeB in modes) {
            val (kotlin, sql) =
                transaction(db) {
                    ActivityGroupPairs.deleteAll()
                    listOf(a to modeA, b to modeB).forEach { (did, mode) ->
                        GroupPrefs.upsert {
                            it[GroupPrefs.did] = did
                            it[GroupPrefs.mode] = mode
                            it[updatedAt] = 0
                        }
                    }
                    ActivityGroupPairs.insert {
                        it[activityA] = "at://$a/${Nsid.FEED_ACTIVITY}/3ka"
                        it[activityB] = "at://$b/${Nsid.FEED_ACTIVITY}/3kb"
                        it[authorA] = a
                        it[authorB] = b
                        it[visibilityA] = Visibility.PUBLIC
                        it[visibilityB] = Visibility.PUBLIC
                        it[matchedAt] = 0
                    }
                    mayPair(a, modeA, b, modeB) to ActivityGroupPairs.selectAll().where { pairRuleHolds() }.any()
                }
            assertEquals(kotlin, sql, "$a ($modeA) with $b ($modeB)")
            if (modeA == GroupMode.CONNECTED && modeB == GroupMode.CONNECTED) outcomes += "$a $b" to kotlin
        }
        // Both connected: only the effective follows and no block pair.
        assertEquals(
            setOf("$alice $bob" to true, "$bob $alice" to true, "$alice $carol" to true) +
                setOf("$alice $dave", "$alice $erin", "$dave $erin", "$bob $carol").map { it to false },
            outcomes,
        )
    }

    @Test
    fun canReadAgreesWithVisibleTo() = runBlocking {
        seed()
        val tiers = listOf(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.MUTUALS, Visibility.SELF)
        tiers.forEach { post("3k$it", it) }
        val access = SpaceAccess(db, Did("did:web:appview.test"))
        for (tier in tiers) for (viewer in viewers) {
            val space = SpaceUri.of(Did(alice), Nsid.SPACE_ATHLETE, tier)
            val canRead = access.check(Did(alice), CheckAccess.Params(space, repo = Did(viewer))).read
            val admitted =
                transaction(db) {
                    Activities.select(Activities.uri).where { (Activities.uri eq uri("3k$tier")) and visibleTo(Did(viewer)) }.any()
                }
            assertEquals(canRead, admitted, "$viewer reading alice's $tier tier")
            assertEquals(admitsTier(viewer, tier), canRead, "$viewer reading alice's $tier tier, by hand")
        }
    }

    /**
     * The timeline's tier check against [visibleTo], over every author a timeline holds for each viewer (themself and those they
     * effectively follow), every tier, and follows that are open, approved, pending, blocked, one way and both ways (timeline-at-scale D3).
     */
    @Test
    fun timelineVisibleToAgreesWithVisibleToOverTimelineAuthors() {
        seed()
        // Erin approves carol's follow; carol follows dave, who doesn't follow back.
        commit(carol, Nsid.GRAPH_FOLLOW, "3kfcerin", """{"subject":"$erin","createdAt":"2026-10-01T09:00:00Z"}""")
        commit(erin, Nsid.GRAPH_FOLLOW_APPROVAL, carol, """{"subject":"$carol","createdAt":"2026-10-01T09:00:00Z"}""")
        commit(carol, Nsid.GRAPH_FOLLOW, "3kfcdave", """{"subject":"$dave","createdAt":"2026-10-01T09:00:00Z"}""")
        val authors = listOf(alice, bob, carol, dave, erin)
        val tiers = listOf(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.MUTUALS, Visibility.SELF)
        val json = """{"sport":"run","startedAt":"2026-10-14T07:00:00Z","elapsedTime":1800,"createdAt":"2026-10-14T07:31:00Z"}"""
        for (author in authors) for (tier in tiers) {
            val rkey = "3kt${author.removePrefix("did:plc:")}$tier"
            if (tier == Visibility.PUBLIC) commit(author, Nsid.FEED_ACTIVITY, rkey, json)
            else
                runBlocking {
                    indexer.spaceWrite(
                        SpaceUri.of(Did(author), Nsid.SPACE_ATHLETE, tier),
                        Nsid.FEED_ACTIVITY,
                        rkey,
                        "bafy$rkey",
                        AtJson.parseToJsonElement(json).jsonObject,
                    )
                }
        }
        val shown = mutableMapOf<String, Set<String>>()
        for (viewer in authors) {
            transaction(db) {
                val timeline = ownOrFollowed(Activities.authorDid, viewer, effectivelyFollowedBy(viewer))
                fun rows(rule: Op<Boolean>) =
                    Activities.select(Activities.uri).where { timeline and rule }.map { it[Activities.uri].substringAfterLast('/') }.toSet()
                val expected = rows(visibleTo(Did(viewer)))
                assertEquals(expected, rows(timelineVisibleTo(Did(viewer))), viewer)
                shown[viewer] = expected
            }
        }
        val carols = shown.getValue(carol)
        assertTrue("3kterinfollowers" in carols && "3kterinmutuals" !in carols, "an approved one-way follow: $carols")
        assertTrue("3ktalicemutuals" in carols && "3ktdavemutuals" !in carols, "both ways, one way: $carols")
        assertTrue(shown.getValue(erin).none { it.startsWith("3ktalice") }, "a blocked follow holds no timeline author")
        assertTrue(shown.getValue(dave).none { it.startsWith("3kterin") }, "a pending follow holds no timeline author")
    }

    @Test
    fun commentTierAgreesWithCommentsVisibleTo() {
        seed()
        val audiences = listOf(null, Visibility.FOLLOWERS, Visibility.MUTUALS, Visibility.SELF)
        var n = 0
        for (tier in listOf(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.MUTUALS)) {
            val activity = "3kr$tier"
            post(activity, tier)
            for (rootAudience in audiences) {
                val root = comment(alice, "3kc${n++}", n, activity, rootAudience)
                // Replies written wider and narrower than their root, so the root's cap is exercised both ways.
                for (audience in audiences) comment(alice, "3kc${n++}", n, activity, audience, parent = root)
            }
        }
        for (viewer in viewers.map(::Did) + null) {
            transaction(db) {
                val rows = admittedComments(Subject.ACTIVITY).selectAll().where { Comments.authorDid eq alice }.toList()
                val shown =
                    admittedComments(Subject.ACTIVITY)
                        .select(Comments.uri)
                        .where { (Comments.authorDid eq alice) and visibleTo(viewer) and commentsVisibleTo(viewer, Subject.ACTIVITY) }
                        .map { it[Comments.uri] }
                        .toSet()
                for (row in rows) {
                    val expected = admitsTier(viewer?.value, commentTier(row, Subject.ACTIVITY))
                    assertEquals(expected, row[Comments.uri] in shown, "${viewer?.value} on ${row[Comments.uri]}")
                }
            }
        }
    }

    @Test
    fun recordingsListedUnderTheirPrimaryAreTheOnesFeedsHide() = testApplication {
        start()
        seed()
        val tiers = listOf(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.MUTUALS, Visibility.SELF)
        val json = { recordingOf: String? ->
            """{"sport":"run","startedAt":"2026-10-14T07:00:00Z","elapsedTime":1800,"createdAt":"2026-10-14T07:31:00Z"""" +
                recordingOf?.let { ""","recordingOf":"$it"""" }.orEmpty() +
                "}"
        }
        fun write(rkey: String, tier: String, record: String) {
            if (tier == Visibility.PUBLIC) commit(alice, Nsid.FEED_ACTIVITY, rkey, record)
            else
                runBlocking {
                    indexer.spaceWrite(
                        SpaceUri.of(Did(alice), Nsid.SPACE_ATHLETE, tier),
                        Nsid.FEED_ACTIVITY,
                        rkey,
                        "bafy$rkey",
                        AtJson.parseToJsonElement(record).jsonObject,
                    )
                }
        }
        val pairs = tiers.flatMap { primary -> tiers.map { recording -> primary to recording } }
        pairs.forEachIndexed { i, (primary, recording) ->
            write("3kp$i", primary, json(null))
            write("3kq$i", recording, json(uri("3kp$i")))
        }
        var listedAny = false
        for (viewer in listOf(alice, carol)) {
            pairs.forEachIndexed { i, (primary, recording) ->
                val sees = { tier: String -> viewer == alice || admitsTier(viewer, tier) }
                if (!sees(primary) || !sees(recording)) return@forEachIndexed
                val listed =
                    client
                        .query(GetActivity.method, viewer, "?uri=${uri("3kp$i").encodeURLParameter()}")
                        .activity
                        .recordings
                        .orEmpty()
                        .any { it.uri.value == uri("3kq$i") }
                val inFeeds =
                    transaction(db) {
                        Activities.select(Activities.uri).where { (Activities.uri eq uri("3kq$i")) and feedRows(Did(viewer)) }.any()
                    }
                assertEquals(!inFeeds, listed, "$viewer on a $recording recording of a $primary activity")
                assertEquals(primary == recording, listed, "$viewer on a $recording recording of a $primary activity, by hand")
                listedAny = listedAny || listed
            }
        }
        assertTrue(listedAny, "some recording is listed under its primary")
    }

    /**
     * The athlete [a] and the other athlete [b]'s graph as one state of [matrix]: [a]'s follow policy, [b]'s follow of [a] and whether [a]
     * approved it, [a]'s follow of [b], and a block made by either.
     */
    private data class GraphState(
        val approvePolicy: Boolean,
        val bFollowsA: Boolean,
        val approved: Boolean,
        val aFollowsB: Boolean,
        val block: String?,
    ) {
        val bEffectivelyFollowsA = bFollowsA && (!approvePolicy || approved)
        val blocked = block != null
    }

    /** Every [GraphState] between [a] and [b], where a block is made by either. */
    private fun matrix(a: String, b: String): List<GraphState> =
        listOf(false, true).flatMap { approvePolicy ->
            listOf(false to false, true to false, true to true).flatMap { (bFollowsA, approved) ->
                listOf(false, true).flatMap { aFollowsB ->
                    listOf(null, a, b).map { block -> GraphState(approvePolicy, bFollowsA, approved, aFollowsB, block) }
                }
            }
        }

    /** Sets [a] and [b]'s graph to [state] through the indexer, undoing whatever the last state set. */
    private fun apply(a: String, b: String, state: GraphState) {
        val policy = if (state.approvePolicy) ""","followPolicy":"approve"""" else ""
        commit(a, Nsid.ACTOR_PROFILE, "self", """{"displayName":"a"$policy}""")
        commit(b, Nsid.ACTOR_PROFILE, "self", """{"displayName":"b"}""")
        if (state.bFollowsA) follow(b, a) else unfollow(b, a)
        if (state.aFollowsB) follow(a, b) else unfollow(a, b)
        val approval = if (state.approved) """{"subject":"$b","createdAt":"2026-10-01T09:00:00Z"}""" else null
        commit(a, Nsid.GRAPH_FOLLOW_APPROVAL, b, approval)
        for (blocker in listOf(a, b)) {
            val subject = if (blocker == a) b else a
            val record = if (state.block == blocker) """{"subject":"$subject","createdAt":"2026-10-01T09:00:00Z"}""" else null
            commit(blocker, Nsid.BSKY_GRAPH_BLOCK, "3kb${blocker.last()}", record)
        }
    }

    /** `mayPair` and `pairRuleHolds` on a pair of [a]'s and [b]'s activities, with grouping choices [modeA] and [modeB]. */
    private fun pairOutcome(a: String, modeA: String, b: String, modeB: String): Pair<Boolean, Boolean> =
        transaction(db) {
            ActivityGroupPairs.deleteAll()
            listOf(a to modeA, b to modeB).forEach { (did, mode) ->
                GroupPrefs.upsert {
                    it[GroupPrefs.did] = did
                    it[GroupPrefs.mode] = mode
                    it[updatedAt] = 0
                }
            }
            ActivityGroupPairs.insert {
                it[activityA] = "at://$a/${Nsid.FEED_ACTIVITY}/3ka"
                it[activityB] = "at://$b/${Nsid.FEED_ACTIVITY}/3kb"
                it[authorA] = a
                it[authorB] = b
                it[visibilityA] = Visibility.PUBLIC
                it[visibilityB] = Visibility.PUBLIC
                it[matchedAt] = 0
            }
            mayPair(a, modeA, b, modeB) to ActivityGroupPairs.selectAll().where { pairRuleHolds() }.any()
        }

    @Test
    fun mayPairAgreesWithPairRuleHoldsOverEveryGraph() {
        val modes = listOf(GroupMode.OFF, GroupMode.CONNECTED, GroupMode.ANYONE, "sometimes")
        val cases = modes.flatMap { modeA ->
            modes.flatMap { modeB -> listOf(alice to bob, bob to alice).map { Triple(modeA, modeB, it) } }
        }
        var paired = 0
        for (state in matrix(alice, bob)) {
            apply(alice, bob, state)
            for ((modeA, modeB, pair) in cases) {
                val (a, b) = pair
                val (kotlin, sql) = pairOutcome(a, modeA, b, modeB)
                val on = GroupMode.isOn(modeA) && GroupMode.isOn(modeB)
                val connected = modeA == GroupMode.CONNECTED || modeB == GroupMode.CONNECTED
                val expected = on && !state.blocked && (!connected || state.bEffectivelyFollowsA || state.aFollowsB)
                assertEquals(kotlin, sql, "$a ($modeA) with $b ($modeB) in $state")
                assertEquals(expected, kotlin, "$a ($modeA) with $b ($modeB) in $state, by hand")
                if (kotlin) paired++
            }
        }
        assertTrue(paired > 0, "the matrix pairs someone")
    }

    @Test
    fun canReadAgreesWithVisibleToOverEveryGraph() = runBlocking {
        val tiers = listOf(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.MUTUALS, Visibility.SELF, "acquaintances")
        tiers.forEach { post("3k$it", it) }
        val access = SpaceAccess(db, Did("did:web:appview.test"))
        for (state in matrix(alice, bob)) {
            apply(alice, bob, state)
            for (tier in tiers) {
                val space = SpaceUri.of(Did(alice), Nsid.SPACE_ATHLETE, tier)
                val canRead = access.check(Did(alice), CheckAccess.Params(space, repo = Did(bob))).read
                val admitted =
                    transaction(db) {
                        Activities.select(Activities.uri).where { (Activities.uri eq uri("3k$tier")) and visibleTo(Did(bob)) }.any()
                    }
                val bySets =
                    transaction(db) {
                        Activities.select(Activities.uri)
                            .where { (Activities.uri eq uri("3k$tier")) and visibleTo(Did(bob), viewerSets = true) }
                            .any()
                    }
                assertEquals(admitted, bySets, "bob reading alice's $tier tier in $state, by sets")
                val expected =
                    !state.blocked &&
                        when (tier) {
                            Visibility.PUBLIC -> true
                            Visibility.FOLLOWERS -> state.bEffectivelyFollowsA
                            Visibility.MUTUALS -> state.bEffectivelyFollowsA && state.aFollowsB
                            else -> false
                        }
                assertEquals(canRead, admitted, "bob reading alice's $tier tier in $state")
                assertEquals(expected, canRead, "bob reading alice's $tier tier in $state, by hand")
            }
        }
    }

    @Test
    fun isBlockedAndBlockedAmongAgreeWithBlocked() {
        // Every block state through the indexer's Bluesky path, then each way through the interactions space's graph.block.
        val states = matrix(alice, bob).map { it.block }.distinct()
        fun check(blocker: String?) {
            transaction(db) {
                for ((a, b) in listOf(alice to bob, bob to alice)) {
                    val sql = Actors.select(Actors.did).where { (Actors.did eq b) and blocked(stringParam(a), Actors.did) }.any()
                    val notBlockedSql = Actors.select(Actors.did).where { (Actors.did eq b) and notBlocked(Did(a), Actors.did) }.any()
                    assertEquals(blocker != null, sql, "blocked($a, $b) with a block by $blocker")
                    assertEquals(sql, isBlocked(a, b), "isBlocked($a, $b) with a block by $blocker")
                    assertEquals(sql, b in blockedAmong(a, listOf(b, carol)), "blockedAmong($a) with a block by $blocker")
                    assertEquals(!sql, notBlockedSql, "notBlocked($a, $b) with a block by $blocker")
                    assertEquals(!sql, Actors.select(Actors.did).where { (Actors.did eq b) and boardShows(Did(a), Actors.did) }.any())
                }
                assertEquals(emptySet(), blockedAmong(alice, listOf(carol)), "a third party is in no block")
            }
        }
        commit(carol, Nsid.ACTOR_PROFILE, "self", """{"displayName":"c"}""")
        for (blocker in states) {
            apply(alice, bob, matrix(alice, bob).first { it.block == blocker })
            check(blocker)
        }
        apply(alice, bob, matrix(alice, bob).first { it.block == null })
        for (blocker in listOf(alice, bob)) {
            val subject = if (blocker == alice) bob else alice
            val space = SpaceUri.of(Did(blocker), Nsid.SPACE_ATHLETE, AthleteSpace.INTERACTIONS)
            val json = AtJson.parseToJsonElement("""{"subject":"$subject","createdAt":"2026-10-01T09:00:00Z"}""").jsonObject
            runBlocking { indexer.spaceWrite(space, Nsid.GRAPH_BLOCK, subject, "bafyblock", json) }
            check(blocker)
            runBlocking { indexer.spaceDelete(space, Nsid.GRAPH_BLOCK, subject) }
            check(null)
        }
    }

    @Test
    fun isAccountServedAgreesWithAccountServed() {
        // Alice is active, bob deactivated, carol taken down by label, erin both; dave has no actors row at all.
        listOf(alice, bob, carol, erin).forEach { commit(it, Nsid.ACTOR_PROFILE, "self", """{"displayName":"${it.last()}"}""") }
        transaction(db) { Actors.update({ Actors.did inList listOf(bob, erin) }) { it[status] = "deactivated" } }
        val labeler = "did:plc:labeler"
        LabelSources.trusted = listOf(labeler)
        try {
            runBlocking {
                LabelStore(db, labeler, null)
                    .apply(labeler, 1, listOf(testLabel(labeler, carol, "!takedown"), testLabel(labeler, erin, "!takedown")))
            }
            val expected = mapOf(alice to true, bob to false, carol to false, dave to true, erin to false)
            transaction(db) {
                // One row naming each account in a column of a table other than `actors`, which the rule's own subquery reads.
                expected.keys.forEach { account ->
                    ActivityGroupPairs.insert {
                        it[activityA] = "at://$account/${Nsid.FEED_ACTIVITY}/3ka"
                        it[activityB] = "at://$account/${Nsid.FEED_ACTIVITY}/3kb"
                        it[authorA] = account
                        it[authorB] = account
                        it[visibilityA] = Visibility.PUBLIC
                        it[visibilityB] = Visibility.PUBLIC
                        it[matchedAt] = 0
                    }
                }
                for ((account, served) in expected) {
                    val sql = ActivityGroupPairs.selectAll().where { accountServed(stringParam(account)) }.limit(1).any()
                    assertEquals(served, sql, "accountServed($account)")
                    assertEquals(sql, isAccountServed(account, viewer = null), "isAccountServed($account)")
                    for (viewer in listOf(alice, bob, carol, dave, erin).map(::Did)) {
                        val rowSql =
                            ActivityGroupPairs.selectAll()
                                .where { (ActivityGroupPairs.authorA eq account) and served(viewer, ActivityGroupPairs.authorA) }
                                .any()
                        assertEquals(rowSql, isAccountServed(account, viewer), "served($account) to ${viewer.value}")
                        if (viewer.value == account) assertTrue(isAccountServed(account, viewer), "$account to themselves")
                    }
                }
            }
        } finally {
            LabelSources.trusted = emptyList()
        }
    }

    /** Who alice's fixture admits to [tier], written out by hand. */
    private fun admitsTier(viewer: String?, tier: String): Boolean =
        when (tier) {
            Visibility.PUBLIC -> viewer != erin
            Visibility.FOLLOWERS -> viewer == bob || viewer == carol
            Visibility.MUTUALS -> viewer == carol
            else -> false
        }
}
