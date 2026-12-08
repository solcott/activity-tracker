package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.api.SegmentPlace
import io.github.solcott.activitytracker.appview.api.usesVisibleTo
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.appview.labels.LabelStore
import io.github.solcott.activitytracker.appview.segments.BoardScope
import io.github.solcott.activitytracker.appview.segments.effortSources
import io.github.solcott.activitytracker.appview.segments.rankableEffort
import io.github.solcott.activitytracker.appview.segments.refreshBoardEfforts
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.SegmentBoard
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.ranked
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update

/**
 * The world `segment_board_efforts`' tests share (dev/appview-read-path): athletes in every relationship, efforts at every pair of tiers on
 * two boards and over a year of dates, labels, an inactive account, a hidden athlete and excluded and implausible efforts, plus today's
 * board predicate over the source tables, [oracle], which the table must agree with.
 *
 * Alice is the athlete under test. Bob follows her; carol and she follow each other; she blocks dave. Erin needs approval to be followed:
 * frank is approved (and she follows him back), dave is pending. Gina's account is deactivated. Hank hides from leaderboards. Bob, carol
 * and frank ride too, at times that tie with alice's and erin's.
 */
abstract class BoardFixture : SegmentTestBase() {
    protected val dave = "did:plc:dave"
    protected val erin = "did:plc:erin"
    protected val frank = "did:plc:frank"
    protected val gina = "did:plc:gina"
    protected val hank = "did:plc:hank"
    protected val labeler = "did:plc:labeler"
    protected val tiers = listOf(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.MUTUALS, Visibility.SELF)

    /** Every (author, activity tier, effort tier), alice's then erin's: activity `3k<n>` is the n-th. */
    protected val tierPairs = listOf(alice, erin).flatMap { a -> tiers.flatMap { t -> tiers.map { e -> Triple(a, t, e) } } }
    /** The AppView's UTC date, which board periods count from. */
    protected val today: LocalDate = LocalDate.now(ZoneOffset.UTC)

    /** The date of the [n]-th tier pair's effort: nine dates from today back over a year, so each period window holds some, not all. */
    protected fun dayOf(n: Int): LocalDate = today.minusDays(n % 9 * 47L)

    protected val viewers = listOf(null, alice, bob, carol, dave, erin, frank, gina, hank, "did:plc:stranger").map { it?.let(::Did) }

    @BeforeTest
    fun trustLabeler() {
        LabelSources.trusted = listOf(labeler)
    }

    @AfterTest
    fun forgetLabeler() {
        LabelSources.trusted = emptyList()
    }

    /** [did]'s activity [rkey] at [tier] with its matched effort on the segment, ridden at [speed] m/s on [date]. */
    @Suppress("LongParameterList")
    protected fun effort(
        did: String,
        rkey: String,
        tier: String = Visibility.PUBLIC,
        speed: Double = 5.0,
        sport: String = "ride",
        subSport: String? = null,
        date: LocalDate = today.minusDays(3),
        excluded: Boolean = false,
    ) {
        matching(true, did)
        activity(
            rkey,
            tier = tier,
            sport = sport,
            subSport = subSport,
            did = did,
            startedAt = "${date}T07:00:00Z",
        )
        track(rkey, did = did, speed = speed, excluded = excluded)
    }

    /** Sets the tier of [activity]'s efforts to [tier] behind the matcher's back, as a narrower Map category would, and refreshes it. */
    protected fun effortTier(activity: String, tier: String) = runBlocking {
        db.tx {
            SegmentEfforts.update({ SegmentEfforts.activityUri eq activity }) { it[visibility] = tier }
            refreshBoardEfforts(BoardScope.Activity(activity))
        }
    }

    @Suppress("LongParameterList") // A label's fields.
    protected fun label(
        seq: Long,
        subject: String,
        value: String,
        exp: String? = null,
        cid: String? = null,
        neg: Boolean = false,
        cts: String = "2026-10-21T10:00:00Z",
    ) = runBlocking {
        LabelStore(db, labeler, null)
            .apply(labeler, seq, listOf(testLabel(labeler, subject, value, cts, labelExtras(neg = neg, cid = cid, exp = exp))))
    }

    protected fun account(did: String, active: Boolean, status: String? = null) = runBlocking {
        indexer.handle(
            JetstreamEvent.Account(did, "2026-10-15T12:00:00.000000Z", account = JetstreamEvent.Account.Body(did, active, status)),
        )
    }

    protected fun activate() = runBlocking {
        match()
        db.tx { Segments.update({ Segments.uri eq segmentUri("3ks", carol) }) { it[status] = SegmentStatus.ACTIVE } }
    }

    /** One board row as both sides give it. */
    protected data class Row(val id: String, val board: String, val author: String, val elapsed: Long, val on: String, val at: Long)

    /** The oracle: efforts today's predicates rank for [viewer], over the source tables. */
    protected fun JdbcTransaction.oracle(viewer: Did?, viewerSets: Boolean): Set<Row> =
        effortSources()
            .select(SegmentEfforts.columns + Activities.sport)
            .where {
                SegmentPlace.usesVisibleTo(viewer, viewerSets) and
                    (Segments.status eq SegmentStatus.ACTIVE) and
                    (Segments.kind inList SegmentKind.ranked) and
                    rankableEffort()
            }
            .map {
                Row(
                    it[SegmentEfforts.id],
                    if (it[SegmentEfforts.eBike]) SegmentBoard.E_BIKE else it[Activities.sport],
                    it[SegmentEfforts.authorDid],
                    it[SegmentEfforts.elapsedS],
                    it[SegmentEfforts.startedOn],
                    it[SegmentEfforts.startedAt],
                )
            }
            .toSet()

    protected fun seed() {
        listOf(alice, bob, carol, dave, frank, gina, hank).forEach {
            commit(it, Nsid.ACTOR_PROFILE, "self", """{"displayName":"${it.last()}"}""")
        }
        commit(erin, Nsid.ACTOR_PROFILE, "self", """{"displayName":"e","followPolicy":"approve"}""")
        follow(bob, alice)
        follow(carol, alice)
        follow(alice, carol)
        block(alice, dave)
        follow(dave, erin)
        follow(frank, erin)
        commit(erin, Nsid.GRAPH_FOLLOW_APPROVAL, frank, """{"subject":"$frank","createdAt":"2026-10-01T09:00:00Z"}""")
        follow(erin, frank)
        segment("3ks", sport = "ride", did = carol)
        // Every pair of activity and effort tiers, for alice and for erin, on two boards (rides and e-bike rides) and several dates.
        tierPairs.forEachIndexed { i, (author, activityTier, _) ->
            val n = i + 1
            effort(author, "3k$n", activityTier, speed = 4.0 + n % 5, subSport = if (n % 3 == 0) "eBike" else null, date = dayOf(n))
        }
        // Others on the boards, tying with alice's and erin's times and dates.
        effort(bob, "3kb1", speed = 6.0, date = dayOf(1))
        effort(bob, "3kb2", speed = 5.0, date = today)
        effort(carol, "3kc1", Visibility.FOLLOWERS, speed = 8.0, date = dayOf(2))
        effort(carol, "3kc2", Visibility.MUTUALS, speed = 6.0, subSport = "eBike", date = dayOf(3))
        effort(frank, "3kf1", Visibility.FOLLOWERS, speed = 5.0, date = dayOf(4))
        effort(frank, "3kf2", speed = 4.0, date = dayOf(1))
        effort(alice, "3kx", excluded = true, speed = 9.0)
        effort(alice, "3kz", speed = 30.0)
        effort(gina, "3kg")
        effort(hank, "3kh")
        spaceWrite(
            self(hank),
            Nsid.ACTOR_SEGMENT_PREFS,
            "self",
            """{"matching":true,"hideFromLeaderboards":true,"updatedAt":"2026-10-15T12:00:00Z"}""",
        )
        activate()
        tierPairs.forEachIndexed { i, (author, _, tier) -> effortTier(activityUri("3k${i + 1}", author), tier) }
        account(gina, active = false, status = "deactivated")
        label(1, activityUri("3k1", alice), "!hide")
        label(2, activityUri("3k2", alice), "!takedown", exp = "2100-01-01T00:00:00Z")
        label(3, activityUri("3k5", alice), "!takedown", cid = "bafyold")
        label(4, activityUri("3k6", alice), "!takedown", exp = "2020-01-01T00:00:00Z")
        label(5, erin, "!hide", exp = "2101-01-01T00:00:00Z")
    }
}
