package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.Follows
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.identity.NameHolder
import io.github.solcott.activitytracker.appview.identity.ReservedNames.Companion.reservedNames
import io.github.solcott.activitytracker.appview.segments.linksOf
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.CheckName
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.GetBlueskyMatches
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.SearchActors
import org.jetbrains.exposed.v1.core.Case
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.intLiteral
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.notInSubQuery
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

/**
 * Finds athletes by handle, display name or DID. Only accounts in `actors` can match, and the indexer adds an account there only when it
 * writes one of this app's records, so other atproto accounts never show up. Nobody in a block with the viewer is found.
 */
class ActorSearch(private val db: Database, private val avatars: AvatarUrls) {
    suspend fun search(viewer: Did, params: SearchActors.Params): SearchActors.Output {
        val q = normalize(params.q)
        if (q.isEmpty()) return SearchActors.Output(emptyList())
        val pageSize = Paging.clamp(params.limit)
        val offset = offsetOf(params.cursor)
        return db.tx {
            // An unresolvable account's handle is the placeholder handle.invalid, which isn't the athlete's to be found by.
            val hasHandle = Actors.handle neq Handle.INVALID.value
            val name = Actors.displayName.lowerCase()
            val match = NameMatch(q)
            val rank =
                Case()
                    .When((Actors.did eq q) or (hasHandle and (Actors.handle eq q)), intLiteral(RANK_EXACT))
                    .When(hasHandle and (Actors.handle like match.prefix), intLiteral(RANK_HANDLE_PREFIX))
                    .When((name like match.prefix) or (name like match.wordPrefix), intLiteral(RANK_NAME_WORD))
                    .Else(intLiteral(RANK_ANYWHERE))
            val rows =
                Actors.select(Actors.did)
                    .where {
                        ((Actors.did eq q) or (hasHandle and (Actors.handle like match.anywhere)) or (name like match.anywhere)) and
                            accountShownTo(viewer, Actors.did)
                    }
                    .orderBy(rank to SortOrder.ASC, Actors.handle to SortOrder.ASC, Actors.did to SortOrder.ASC)
                    .limit(pageSize)
                    .offset(offset.toLong())
                    .map { it[Actors.did] }
            val profiles = listedProfiles(rows, viewer, avatars)
            // Filtered after the query (identity/reserved-names): a withheld name, or a handle's reserved first label, finds no one.
            val found =
                rows
                    .mapNotNull { profiles[it] }
                    .filter {
                        findableBy(q, it.did.value, it.handle.value, it.displayName, it.nameReserved, String::lowercase)
                    }
            SearchActors.Output(actors = found, cursor = nextOffset(offset, pageSize, rows.size))
        }
    }

    /**
     * [GetBlueskyMatches] (graph/bluesky-suggestions): which of the DIDs, read from [viewer]'s own Bluesky follows, have an app profile
     * [viewer] is shown, in the order asked, leaving out [viewer], accounts they follow or asked to follow (any `follows` row, approved or
     * not), accounts in a block with them either way and accounts they mute. Stores nothing; the call log keeps the path alone.
     */
    suspend fun blueskyMatches(viewer: Did, params: GetBlueskyMatches.Params): GetBlueskyMatches.Output {
        if (params.actors.size > GetBlueskyMatches.MAX_ACTORS) {
            invalidRequest("At most ${GetBlueskyMatches.MAX_ACTORS} actors, not ${params.actors.size}")
        }
        val asked = params.actors.map { it.value }.distinct().filter { it != viewer.value }
        if (asked.isEmpty()) return GetBlueskyMatches.Output(emptyList())
        return db.tx {
            val followed = Follows.select(Follows.subjectDid).where { Follows.authorDid eq viewer.value }
            val found =
                Actors.select(Actors.did)
                    .where {
                        (Actors.did inList asked) and
                            (Actors.hasProfile eq true) and
                            (Actors.did notInSubQuery followed) and
                            accountShownTo(viewer, Actors.did) and
                            notMuted(viewer, Actors.did)
                    }
                    .map { it[Actors.did] }
                    .toSet()
            val profiles = listedProfiles(found, viewer, avatars)
            GetBlueskyMatches.Output(asked.mapNotNull { profiles[it] })
        }
    }

    /**
     * [CheckName] (identity/reserved-names): whether [CheckName.Params.name] is reserved for someone other than its subject, the caller or
     * a club they manage. Any other subject, or none (a club not yet created), owns nothing, so the answer never tells whether another
     * account owns a reservation. Only the reservation's name as written is told, never its variants or owners.
     */
    suspend fun checkName(viewer: Did, params: CheckName.Params): CheckName.Output = db.tx {
        val holder = params.subject?.value?.let { subject -> holderFor(viewer, subject) } ?: NameHolder("", Handle.INVALID.value)
        val reservation = reservedNames().withheld(params.name.take(CheckName.MAX_NAME_LENGTH), holder)
        CheckName.Output(reserved = reservation != null, name = reservation?.name)
    }

    /** [subject] as reservations judge it when it is [viewer] or a club they manage, else null. */
    private fun JdbcTransaction.holderFor(viewer: Did, subject: String): NameHolder? =
        when {
            subject == viewer.value -> NameHolder(subject, actorHandle(subject) ?: Handle.INVALID.value)
            confirmedRolesOf(subject, viewer).none { it in ClubRole.MANAGERS } -> null
            else -> managedClubHolder(subject)
        }

    /** A club the viewer manages, with the organization it is staff of, if any. */
    private fun JdbcTransaction.managedClubHolder(club: String): NameHolder? {
        val row = Clubs.select(Clubs.did, Clubs.handle).where { Clubs.did eq club }.singleOrNull() ?: return null
        val org = linksOf(clubs = listOf(club)).singleOrNull()?.org
        return NameHolder(club, row[Clubs.handle], staffOf = org?.let { NameHolder(it, actorHandle(it) ?: Handle.INVALID.value) })
    }

    private fun JdbcTransaction.actorHandle(did: String): String? =
        Actors.select(Actors.handle).where { Actors.did eq did }.singleOrNull()?.get(Actors.handle)

    private companion object {
        const val RANK_EXACT = 0
        const val RANK_HANDLE_PREFIX = 1
        const val RANK_NAME_WORD = 2
        const val RANK_ANYWHERE = 3

        /** Lower case (handles are stored lower case), without the `@` people type before a handle, and within the lexicon's maxLength. */
        fun normalize(q: String): String = q.trim().removePrefix("@").trim().take(SearchActors.MAX_Q_LENGTH).lowercase()
    }
}
