package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.api.discussionsReadBy
import io.github.solcott.activitytracker.appview.api.openClubRows
import io.github.solcott.activitytracker.appview.api.readsDiscussion
import io.github.solcott.activitytracker.appview.api.seesClub
import io.github.solcott.activitytracker.appview.api.shownClubRow
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/**
 * What decides whether a viewer may open a club's page and read its discussions is written twice, for one club and for many at once
 * (`shownClubRow` with `seesClub` against `openClubRows`, `readsDiscussion` against `discussionsReadBy`): checked against each other for
 * every kind of club and of membership, so a change to one that the other misses fails here.
 */
class ClubReadParityTest : ClubMentionFixture() {
    private val clubs = listOf("open", "closed", "partial", "gone", "blocks", "blocked", "ownerblocks").map { "did:plc:club$it" }
    private val viewers = listOf(alice, bob, carol, DAVE, ERIN, FAY)

    /** Alice owns each club and bob is in it; carol never confirmed; dave is banned by his membership, erin by a label; fay is outside. */
    private fun seed() {
        (viewers + TRAILS).forEach(::profile)
        for (club in clubs) {
            val owner = if (club.endsWith("ownerblocks")) TRAILS else alice
            club(
                club,
                club.substringAfterLast(':'),
                metaPublic = !club.endsWith("closed"),
                memberships = mapOf(owner to listOf("owner", "member")) + listOf(bob, carol, DAVE, ERIN).associateWith { listOf("member") },
                confirmed = setOf(owner, bob, DAVE, ERIN),
            )
            transaction(db) {
                ClubMembers.update({ (ClubMembers.clubDid eq club) and (ClubMembers.memberDid eq DAVE) }) { it[banned] = true }
                upsertClubRecord(
                    SpaceUri.of(Did(club), Nsid.ATGRP_MEMBERS, "self"),
                    Nsid.LABEL_RECORD,
                    "3l1",
                    json("""{"${'$'}type":"${Nsid.LABEL_RECORD}","uri":"$ERIN","val":"banned","cts":"2026-10-14T09:00:00Z"}"""),
                    now,
                )
            }
        }
        transaction(db) { Clubs.update({ Clubs.did eq "did:plc:clubpartial" }) { it[access] = ClubAccess.LIMITED } }
        LabelSources.trusted = listOf(LABELER)
        label("did:plc:clubgone", "!takedown")
        block("did:plc:clubblocks", bob)
        block(bob, "did:plc:clubblocked")
        block(TRAILS, bob)
    }

    @Test
    fun aClubsPageOpensAloneAsItDoesAmongMany() {
        seed()
        transaction(db) {
            val opened = viewers.associateWith { viewer ->
                val alone =
                    clubs.filterTo(mutableSetOf()) { club ->
                        shownClubRow(club, Did(viewer))?.let { seesClub(it, Did(viewer)) } ?: false
                    }
                assertEquals(alone, openClubRows(clubs, Did(viewer), Op.TRUE).mapTo(mutableSetOf()) { it[Clubs.did] }, viewer)
                alone.map { it.removePrefix("did:plc:club") }.toSet()
            }
            // That the fixture holds each case, so neither form is only ever compared on what both let through.
            assertEquals(setOf("open", "closed", "partial"), opened.getValue(bob))
            assertTrue("closed" in opened.getValue(carol), "a membership she hasn't confirmed opens the page")
            for (outside in listOf(DAVE, ERIN, FAY)) {
                assertEquals(setOf("open", "partial", "blocks", "blocked", "ownerblocks"), opened.getValue(outside), outside)
            }
        }
    }

    @Test
    fun aClubsDiscussionsAreReadAloneAsAmongMany() {
        seed()
        transaction(db) {
            val read = viewers.associateWith { viewer ->
                val alone = clubs.filterTo(mutableSetOf()) { readsDiscussion(it, Did(viewer)) }
                assertEquals(alone, discussionsReadBy(Did(viewer)).toSet(), viewer)
                alone.map { it.removePrefix("did:plc:club") }.toSet()
            }
            assertEquals(setOf("open", "closed"), read.getValue(bob))
            assertEquals(setOf("open", "closed", "blocks", "blocked"), read.getValue(alice))
            for (outside in listOf(carol, DAVE, ERIN, FAY)) assertEquals(emptySet(), read.getValue(outside), outside)
        }
    }
}
