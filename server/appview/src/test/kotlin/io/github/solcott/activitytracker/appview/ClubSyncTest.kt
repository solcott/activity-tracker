package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.PdsLookup
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.ClubGoals
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubRoles
import io.github.solcott.activitytracker.appview.db.ClubRules
import io.github.solcott.activitytracker.appview.db.ClubSports
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.SpaceSync
import io.github.solcott.activitytracker.appview.sync.ClubDiscovery
import io.github.solcott.activitytracker.appview.sync.ClubJoiner
import io.github.solcott.activitytracker.appview.sync.ClubSpaces
import io.github.solcott.activitytracker.appview.sync.SpaceSyncer
import io.github.solcott.activitytracker.atproto.space.SpaceMember
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/** The AppView reading clubs with its app role (clubs/club-records, spaces/appview-syncer), against a fake group host. */
class ClubSyncTest : SpaceSyncFixture() {
    private val club = Did("did:plc:club")
    private val dave = "did:plc:dave"
    private val meta = SpaceUri.of(club, Nsid.ATGRP_META, "self")
    private val members = SpaceUri.of(club, Nsid.ATGRP_MEMBERS, "self")
    private val clubSpace = SpaceUri.of(club, Nsid.SPACE_CLUB, "self")
    private val member = SpaceMember(credentials, pds.client)
    private val clubSyncer = SpaceSyncer(db, indexer, member, clock, clubs = ClubSpaces(db, member, indexer, clock))
    private val joiner =
        ClubJoiner(
            pds.client,
            PdsLookup { did -> "http://${did.value.substringAfterLast(':')}pds.test" },
            Did(service),
            key.jwtAlg,
            key::sign,
        )
    private val discovery = ClubDiscovery(db, clubSyncer, indexer, joiner, clock)

    init {
        indexer.clubSightings = discovery
        // As the handle sweep does soon after a sighting in the running AppView (identity/handle-verification).
        indexer.identityChanges.onHandleDue { indexer.recheckClubHandle(it) }
    }

    private fun syncClubs() = runBlocking { clubSyncer.runDue(this) }

    /** A club with about, config, public policies, a profile, roles, a rule, and alice (owner) and carol (invited) as memberships. */
    private fun seedClub() {
        pds.put(
            meta,
            Nsid.ATGRP_ABOUT,
            "self",
            """{"${'$'}type":"org.atgrp.about","displayName":"Lone Péak Riders","description":"Dawn rides"}""",
        )
        pds.put(meta, Nsid.ATGRP_CONFIG, "self", """{"${'$'}type":"org.atgrp.config","joinPolicy":"approval"}""")
        pds.put(meta, POLICY, "self", policy(public = true))
        pds.put(members, POLICY, "self", policy(public = false))
        pds.put(
            members,
            Nsid.ATGRP_ROLE,
            "owner",
            """{"${'$'}type":"org.atgrp.role","canAssign":["*"],"permissions":["include:org.atgrp.authManageAdmin"]}""",
        )
        pds.put(members, Nsid.ATGRP_ROLE, "member", """{"${'$'}type":"org.atgrp.role","default":true}""")
        pds.put(members, Nsid.ATGRP_RULE, "3kr1", """{"${'$'}type":"org.atgrp.rule","title":"No drop","text":"We regroup.","order":0}""")
        pds.put(members, Nsid.ATGRP_MEMBERSHIP, alice, membership("owner", "member"))
        pds.put(members, Nsid.ATGRP_MEMBERSHIP, carol, membership("member"))
        pds.put(
            clubSpace,
            Nsid.CLUB_PROFILE,
            "self",
            """{"${'$'}type":"${Nsid.CLUB_PROFILE}","sports":["ride","run"],"createdAt":"2026-10-14T07:00:00Z",""" +
                """"homeLocation":{"lat":405200000,"lng":-1118600000,"name":"Draper, Utah"},"kind":"club","membersShown":true}""",
        )
        pds.putWriter(members, Did(alice), Nsid.ATGRP_CONFIRMATION, "self", CONFIRMATION)
        pds.putWriter(members, Did(dave), Nsid.ATGRP_CONFIRMATION, "self", CONFIRMATION)
    }

    private fun membership(vararg roles: String) =
        """{"${'$'}type":"org.atgrp.membership","roles":[${roles.joinToString { "\"$it\"" }}],"createdAt":"2026-10-14T07:00:00Z"}"""

    private fun policy(public: Boolean) =
        """{"${'$'}type":"$POLICY","policy":{"${'$'}type":"org.atgrp.policy","grants":[{"role":"member","read":true}],"publicRead":$public}}"""

    private fun declare() = commit(club.value, Nsid.ATGRP_DECLARATION, "self", """{"${'$'}type":"org.atgrp.declaration"}""")

    private fun clubRow() = transaction(db) { Clubs.selectAll().where { Clubs.did eq club.value }.singleOrNull() }

    /** (has membership, confirmed, joined) by member DID. */
    private fun memberRows(): Map<String, Triple<Boolean, Boolean, Boolean>> =
        transaction(db) {
            ClubMembers.selectAll()
                .where { ClubMembers.clubDid eq club.value }
                .associate {
                    it[ClubMembers.memberDid] to
                        Triple(it[ClubMembers.hasMembership], it[ClubMembers.confirmed], it[ClubMembers.joinedAt] != null)
                }
        }

    @Test
    fun declarationSyncsTheClubsSpacesWithoutMakingItAnAthlete() {
        seedClub()
        declare()
        syncClubs()

        val row = clubRow()!!
        assertEquals("Lone Péak Riders", row[Clubs.displayName])
        assertEquals("lone peak riders club.test", row[Clubs.searchName], "folded for search")
        assertEquals("approval", row[Clubs.joinPolicy])
        assertTrue(row[Clubs.metaPublic])
        assertTrue(row[Clubs.membersShown], "from the club profile")
        assertEquals("Draper, Utah", row[Clubs.homeName])
        assertEquals(ClubAccess.FULL, row[Clubs.access])
        assertEquals(setOf("ride", "run"), transaction(db) { ClubSports.selectAll().map { it[ClubSports.sport] }.toSet() })
        assertEquals(setOf("owner", "member"), transaction(db) { ClubRoles.selectAll().map { it[ClubRoles.rkey] }.toSet() })
        assertEquals(listOf("No drop"), transaction(db) { ClubRules.selectAll().map { it[ClubRules.title] } })
        assertTrue(transaction(db) { Actors.selectAll().where { Actors.did eq club.value }.empty() }, "a club isn't an athlete")
        // No join request for a club only seen on Jetstream.
        assertTrue(pds.joinRequests.isEmpty())
    }

    @Test
    fun aMemberNeedsBothHalves() {
        seedClub()
        declare()
        syncClubs()

        assertEquals(
            mapOf(
                alice to Triple(true, true, true),
                // Invited (a membership), not confirmed.
                carol to Triple(true, false, false),
                // A lone confirmation is kept but never counts.
                dave to Triple(false, true, false),
            ),
            memberRows(),
        )

        // Carol confirms; dave's confirmation goes and with it his row.
        pds.putWriter(members, Did(carol), Nsid.ATGRP_CONFIRMATION, "self", CONFIRMATION)
        pds.removeWriter(members, Did(dave))
        transaction(db) { clubDue() }
        syncClubs()
        assertEquals(mapOf(alice to Triple(true, true, true), carol to Triple(true, true, true)), memberRows())

        // Alice leaves: the club deletes her membership and she deletes her confirmation.
        pds.delete(members, Nsid.ATGRP_MEMBERSHIP, alice)
        pds.deleteWriter(members, Did(alice), Nsid.ATGRP_CONFIRMATION, "self")
        transaction(db) { clubDue() }
        syncClubs()
        assertEquals(mapOf(carol to Triple(true, true, true)), memberRows())
    }

    @Test
    fun otherCollectionsInClubSpacesAreIgnored() {
        seedClub()
        pds.put(meta, Nsid.FEED_ACTIVITY, "3kf1", activity())
        pds.put(members, Nsid.FEED_POST, "3kp1", """{"${'$'}type":"${Nsid.FEED_POST}","text":"hi","createdAt":"2026-10-14T07:00:00Z"}""")
        declare()
        syncClubs()

        assertTrue(activities().isEmpty())
        assertEquals(ClubAccess.FULL, clubRow()!![Clubs.access])
    }

    @Test
    fun refusedMembersLeaveALimitedClubAfterADay() {
        seedClub()
        declare()
        syncClubs()
        assertEquals(3, memberRows().size)

        // An owner turned the app's access off: the members and club spaces now answer SpaceNotFound, meta stays public.
        pds.notFound += members
        pds.notFound += clubSpace
        // Past the cached credential's 10 minutes, so the next sync asks the host.
        clock.now += 15.minutes
        transaction(db) { clubDue() }
        syncClubs()
        assertEquals(3, memberRows().size, "kept for now")

        clock.now += 25.hours
        transaction(db) { clubDue() }
        syncClubs()
        assertTrue(memberRows().isEmpty())
        assertEquals(ClubAccess.LIMITED, clubRow()!![Clubs.access])
        assertNull(clubRow()!![Clubs.homeName], "the profile went with its space")
        assertEquals("Lone Péak Riders", clubRow()!![Clubs.displayName])
    }

    @Test
    fun anyRefusalLeavesAClubWithinADay() {
        seedClub()
        declare()
        syncClubs()
        assertEquals(3, memberRows().size)

        // The host refuses the AppView with something other than SpaceNotFound, and a later answer fails another way: one run all the same.
        pds.credentialErrors[members] = "NotAuthorized"
        pds.credentialErrors[clubSpace] = "NotAuthorized"
        clock.now += 15.minutes
        transaction(db) { clubDue() }
        syncClubs()
        assertEquals(3, memberRows().size, "kept for now")

        pds.credentialErrors[members] = "UpstreamFailure"
        clock.now += 23.hours
        transaction(db) { clubDue() }
        syncClubs()
        assertEquals(3, memberRows().size, "still inside the day")

        // The next try is due no later than the day's end, not a backoff past it.
        clock.now += 1.hours
        val due = transaction(db) { SpaceSync.selectAll().where { SpaceSync.space eq members.value }.single()[SpaceSync.nextAttemptAt] }
        assertTrue(due <= clock.now.toEpochMilliseconds())
        transaction(db) { clubDue() }
        syncClubs()
        assertTrue(memberRows().isEmpty())
        assertEquals(ClubAccess.LIMITED, clubRow()!![Clubs.access])
    }

    @Test
    fun notifyClubAsksToJoinAndIgnoresAccountsThatArentGroups() {
        // Not a group: the host answers GroupNotFound, and nothing is synced.
        assertFalse(runBlocking { discovery.notified(Did(bob), Did(bob)) })
        assertTrue(transaction(db) { SpaceSync.selectAll().empty() })
        assertNull(transaction(db) { Clubs.selectAll().singleOrNull() })

        pds.joinAnswers[club] = null
        seedClub()
        assertTrue(runBlocking { discovery.notified(club, Did(bob)) })
        val (issuer, audience) = pds.joinRequests.last()
        assertEquals(Did(service), issuer, "the AppView asks as itself")
        assertEquals("did:web:clubpds.test", audience, "for the host's DID")
        syncClubs()
        assertEquals(ClubAccess.FULL, clubRow()!![Clubs.access])

        // A repeated notice is harmless: the same six spaces, still one club, and no new request, so a member's notice never undoes an
        // owner turning the app's access off.
        val asked = pds.joinRequests.size
        assertTrue(runBlocking { discovery.notified(club, Did(bob)) })
        syncClubs()
        assertEquals(6, transaction(db) { SpaceSync.selectAll().where { SpaceSync.authorityDid eq club.value }.count() })
        assertEquals(1, transaction(db) { Clubs.selectAll().count() })
        assertEquals(asked, pds.joinRequests.size)

        // Only the club itself asks again: a member's join notice is a plain notice, and the owner turning access back on (as the club)
        // asks.
        assertTrue(runBlocking { discovery.notified(club, Did(bob), join = true) })
        assertEquals(asked, pds.joinRequests.size)
        assertTrue(runBlocking { discovery.notified(club, club, join = true) })
        assertEquals(asked + 1, pds.joinRequests.size)
    }

    @Test
    fun anAccountWhoseHostFailsTheJoinIsntAClub() {
        // A PDS that isn't a group host answers requestJoin some other way: nothing is kept until a notice finds a group.
        pds.joinAnswers[Did(bob)] = "MethodNotImplemented"
        assertFalse(runBlocking { discovery.notified(Did(bob), Did(bob)) })
        assertTrue(transaction(db) { SpaceSync.selectAll().empty() })
        assertNull(transaction(db) { Clubs.selectAll().singleOrNull() })
    }

    @Test
    fun anInviteOnlyClubIsStillSynced() {
        pds.joinAnswers[club] = "JoinClosed"
        seedClub()
        assertTrue(runBlocking { discovery.notified(club, Did(bob)) })
        syncClubs()
        assertEquals("Lone Péak Riders", clubRow()!![Clubs.displayName])
    }

    @Test
    fun aHostThatCantBeReachedIsAskedAgainLater() {
        val offline =
            ClubJoiner(
                HttpClient(MockEngine { throw IOException("Connection refused") }),
                PdsLookup { "http://clubpds.test" },
                Did(service),
                key.jwtAlg,
                key::sign,
            )
        val discovery = ClubDiscovery(db, clubSyncer, indexer, offline, clock)
        assertFalse(runBlocking { discovery.notified(club, Did(bob)) })
        assertNull(transaction(db) { Clubs.selectAll().singleOrNull() })
    }

    @Test
    fun withoutASigningKeyANewAccountIsntAClub() {
        val discovery = ClubDiscovery(db, clubSyncer, indexer, joiner = null, clock = clock)
        assertFalse(runBlocking { discovery.notified(Did(bob), Did(bob)) })
        assertNull(transaction(db) { Clubs.selectAll().singleOrNull() })
    }

    private fun clubGoal(
        measure: String = "distance",
        sport: String? = "ride",
        target: Long = 500_000,
        start: String = "2026-10-01",
        end: String = "2026-10-31",
    ) =
        """{"${'$'}type":"${Nsid.CLUB_GOAL}","name":"October miles","measure":"$measure",""" +
            sport?.let { """"sport":"$it",""" }.orEmpty() +
            """"target":$target,"start":"$start","end":"$end","createdAt":"2026-10-01T07:00:00Z"}"""

    /** Target, frozen target and span by rkey. */
    private fun clubGoalRows(): Map<String, Triple<Long, Long?, Pair<Long, Long>>> =
        transaction(db) {
            ClubGoals.selectAll().associate {
                it[ClubGoals.rkey] to
                    Triple(it[ClubGoals.target], it[ClubGoals.targetAtEnd], it[ClubGoals.startDay] to it[ClubGoals.endDay])
            }
        }

    @Test
    fun clubGoalsAreReadFromTheClubsOwnCopyOnly() {
        seedClub()
        pds.put(clubSpace, Nsid.CLUB_GOAL, "3kg1", clubGoal())
        // Alice's own copy of the club space: a member can't set a club goal.
        pds.putWriter(clubSpace, Did(alice), Nsid.CLUB_GOAL, "3kg2", clubGoal())
        declare()
        syncClubs()
        val october = LocalDate(2026, 10, 1).toEpochDays() to LocalDate(2026, 10, 31).toEpochDays()
        assertEquals(mapOf("3kg1" to Triple(500_000L, null, october)), clubGoalRows())

        pds.delete(clubSpace, Nsid.CLUB_GOAL, "3kg1")
        transaction(db) { clubDue() }
        syncClubs()
        assertTrue(clubGoalRows().isEmpty())
    }

    @Test
    fun clubGoalsBreakingARuleAreDropped() {
        seedClub()
        pds.put(clubSpace, Nsid.CLUB_GOAL, "3kg1", clubGoal())
        pds.put(clubSpace, Nsid.CLUB_GOAL, "3kg2", clubGoal(start = "2026-01-01", end = "2027-01-02"))
        pds.put(clubSpace, Nsid.CLUB_GOAL, "3kg3", clubGoal(sport = "other"))
        pds.put(clubSpace, Nsid.CLUB_GOAL, "3kg4", clubGoal(sport = "other", measure = "count", target = 50))
        pds.put(clubSpace, Nsid.CLUB_GOAL, "3kg5", clubGoal(sport = "skate"))
        pds.put(clubSpace, Nsid.CLUB_GOAL, "3kg6", clubGoal(start = "2026-01-01", end = "2026-12-31", sport = null))
        declare()
        syncClubs()
        assertEquals(setOf("3kg1", "3kg4", "3kg6"), clubGoalRows().keys, "a span over 366 days, other's distance, an unknown sport")

        // A rewrite that breaks a rule takes the goal away rather than keeping the version before.
        pds.put(clubSpace, Nsid.CLUB_GOAL, "3kg1", clubGoal(target = 0))
        transaction(db) { clubDue() }
        syncClubs()
        assertEquals(setOf("3kg4", "3kg6"), clubGoalRows().keys)
    }

    @Test
    fun aTargetLoweredAfterTheSpanIsJudgedByTheTargetItHad() {
        seedClub()
        // September has ended everywhere by October 14; October hasn't.
        pds.put(clubSpace, Nsid.CLUB_GOAL, "3kg1", clubGoal(start = "2026-09-01", end = "2026-09-30"))
        pds.put(clubSpace, Nsid.CLUB_GOAL, "3kg2", clubGoal())
        declare()
        syncClubs()
        pds.put(clubSpace, Nsid.CLUB_GOAL, "3kg1", clubGoal(start = "2026-09-01", end = "2026-09-30", target = 1_000))
        pds.put(clubSpace, Nsid.CLUB_GOAL, "3kg2", clubGoal(target = 1_000))
        transaction(db) { clubDue() }
        syncClubs()
        val rows = clubGoalRows()
        assertEquals(1_000L to 500_000L, rows.getValue("3kg1").let { it.first to it.second })
        assertEquals(1_000L to null, rows.getValue("3kg2").let { it.first to it.second }, "a span still running takes the new target")

        // A later rewrite keeps the target it had at the end.
        pds.put(clubSpace, Nsid.CLUB_GOAL, "3kg1", clubGoal(start = "2026-09-01", end = "2026-09-30", target = 2_000))
        transaction(db) { clubDue() }
        syncClubs()
        assertEquals(500_000L, clubGoalRows().getValue("3kg1").second)
    }

    /** Every club space due now. */
    private fun JdbcTransaction.clubDue() {
        SpaceSync.update({ SpaceSync.authorityDid eq club.value }) { it[SpaceSync.nextAttemptAt] = 0 }
    }

    private companion object {
        const val POLICY = "com.atproto.space.policy"
        const val CONFIRMATION = $$"""{"$type":"org.atgrp.confirmation","createdAt":"2026-10-14T07:00:00Z"}"""
    }
}
