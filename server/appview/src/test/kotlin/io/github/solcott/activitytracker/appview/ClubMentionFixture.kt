package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.admin.sha256Hex
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.index.setConfirmation
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/**
 * What the tests of mentions in clubs share (feed/mentions, clubs/club-page): Lone Peak Riders of [riders], their threads and description
 * with mentions, and accounts of every kind to name. Each account's handle is its DID's last part at `.test`.
 */
open class ClubMentionFixture : ClubDiscussionFixture() {
    protected val members = SpaceUri.of(Did(CLUB), Nsid.ATGRP_MEMBERS, "self")
    protected val meta = SpaceUri.of(Did(CLUB), Nsid.ATGRP_META, "self")
    protected val clubSpace = SpaceUri.of(Did(CLUB), Nsid.SPACE_CLUB, "self")

    /** [did]'s profile, stating [policy] when given. */
    protected fun admits(did: String, policy: String?) =
        commit(
            did,
            Nsid.ACTOR_PROFILE,
            "self",
            """{"displayName":"${did.substringAfterLast(':')}",${policy?.let { """"mentionPolicy":"$it",""" }.orEmpty()}""" +
                """"createdAt":"2026-10-01T00:00:00Z"}""",
        )

    protected fun organization(did: String) =
        commit(
            did,
            Nsid.ACTOR_ORGANIZATION,
            "self",
            """{"kind":"${OrganizationKind.LAND_MANAGER}","createdAt":"2026-10-01T00:00:00Z"}""",
        )

    /** The field [field] holding a mention over each `@name` of [named] in [text]; empty when none is. */
    protected fun mentions(text: String, vararg named: String, field: String = "facets"): String {
        if (named.isEmpty()) return ""
        val facets = named.joinToString { did ->
            val words = "@${did.substringAfterLast(':')}"
            val start = text.substringBefore(words).encodeToByteArray().size
            """{"index":{"byteStart":$start,"byteEnd":${start + words.encodeToByteArray().size}},""" +
                """"features":[{"${'$'}type":"${Nsid.BSKY_RICHTEXT_FACET}#mention","did":"$did"}]}"""
        }
        return ""","$field":[$facets]"""
    }

    /** [author]'s thread [rkey] saying [text], which mentions [named]. */
    protected fun names(author: String, rkey: String, text: String, vararg named: String, minutesIn: Int = 0): String {
        thread(author, rkey, minutesIn, text, mentions(text, *named))
        return threadUri(author, rkey)
    }

    /** [author]'s comment [rkey] on [thread], with a mention of [named] over its first word. */
    protected fun commentNames(author: String, rkey: String, thread: String, named: String, minutesIn: Int = 1) =
        threadComment(
            author,
            rkey,
            thread,
            minutesIn,
            ""","facets":[{"index":{"byteStart":0,"byteEnd":3},""" +
                """"features":[{"${'$'}type":"${Nsid.BSKY_RICHTEXT_FACET}#mention","did":"$named"}]}]""",
        )

    /** The club's group record as any app may write it: its name and [description], indexed [minutesIn] minutes in. */
    protected fun about(description: String?, name: String = "Lone Peak Riders", minutesIn: Int = 0, club: String = CLUB) =
        transaction(db) {
            val text = description?.let { ""","description":${JsonPrimitive(it)}""" }.orEmpty()
            upsertClubRecord(
                SpaceUri.of(Did(club), Nsid.ATGRP_META, "self"),
                Nsid.ATGRP_ABOUT,
                "self",
                json("""{"${'$'}type":"${Nsid.ATGRP_ABOUT}","displayName":"$name"$text}"""),
                now + minutesIn * 60_000L,
            )
        }

    /** The club's profile with the mentions of [named] in [text], as our app writes it beside the group's record. */
    @Suppress("LongParameterList") // The record's fields.
    protected fun clubProfile(
        text: String?,
        vararg named: String,
        minutesIn: Int = 0,
        membersShown: Boolean = false,
        unlisted: Boolean = false,
        createdAt: String = "2026-10-14T07:00:00Z",
        sport: String = "ride",
        club: String = CLUB,
    ) =
        transaction(db) {
            val written =
                if (text == null || named.isEmpty()) ""
                else """${mentions(text, *named, field = "descriptionFacets")},"descriptionSha256":"${sha256Hex(text)}""""
            upsertClubRecord(
                SpaceUri.of(Did(club), Nsid.SPACE_CLUB, "self"),
                Nsid.CLUB_PROFILE,
                "self",
                json(
                    """{"${'$'}type":"${Nsid.CLUB_PROFILE}","sports":["$sport"],"createdAt":"$createdAt",""" +
                        """"unlisted":$unlisted,"membersShown":$membersShown$written}""",
                ),
                now + minutesIn * 60_000L,
            )
        }

    /** The club's description [text], mentioning [named], saved as our app does: the profile, then the group's record. */
    protected fun describes(
        text: String,
        vararg named: String,
        minutesIn: Int = 0,
        membersShown: Boolean = false,
        unlisted: Boolean = false,
    ) {
        clubProfile(text, *named, minutesIn = minutesIn, membersShown = membersShown, unlisted = unlisted)
        about(text, minutesIn = minutesIn)
    }

    protected fun joins(member: String, vararg roles: String = arrayOf("member"), confirmed: Boolean = true) =
        transaction(db) {
            upsertClubRecord(
                members,
                Nsid.ATGRP_MEMBERSHIP,
                member,
                json(
                    """{"${'$'}type":"org.atgrp.membership","roles":[${roles.joinToString { "\"$it\"" }}],""" +
                        """"createdAt":"2026-10-14T07:00:00Z"}""",
                ),
                now,
            )
            if (confirmed) setConfirmation(Did(CLUB), Did(member), "3m1", present = true, now = now)
        }

    protected fun leaves(member: String) =
        transaction(db) {
            ClubMembers.deleteWhere { (clubDid eq CLUB) and (memberDid eq member) }
        }

    protected fun bans(member: String, banned: Boolean = true) =
        transaction(db) {
            ClubMembers.update({ (ClubMembers.clubDid eq CLUB) and (ClubMembers.memberDid eq member) }) { it[ClubMembers.banned] = banned }
        }

    protected fun block(author: String, subject: String) =
        selfWrite(
            space(author, AthleteSpace.INTERACTIONS),
            Nsid.GRAPH_BLOCK,
            subject,
            """{"${'$'}type":"${Nsid.GRAPH_BLOCK}","subject":"$subject","createdAt":"2026-10-14T07:00:00Z"}""",
        )

    protected fun unblock(author: String, subject: String) = runBlocking {
        indexer.spaceDelete(space(author, AthleteSpace.INTERACTIONS), Nsid.GRAPH_BLOCK, subject)
    }

    /** Whom [this] text's mentions name, as their DIDs' last parts. */
    protected fun List<RichTextFacet>?.people(): List<String> =
        orEmpty().flatMap { it.features }.filterIsInstance<FacetFeature.Mention>().map { it.did.value.substringAfterLast(':') }

    protected companion object {
        /** Accounts outside the club until a test says otherwise. */
        const val ERIN = "did:plc:erin"
        const val FAY = "did:plc:fay"
        const val TRAILS = "did:plc:trails"
    }
}
