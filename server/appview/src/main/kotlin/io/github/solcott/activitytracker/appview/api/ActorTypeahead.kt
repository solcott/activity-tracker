package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ActorSuggestion
import io.github.solcott.activitytracker.lexicon.app.SearchActorsTypeahead
import io.ktor.http.HttpStatusCode
import org.jetbrains.exposed.v1.core.Case
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.alias
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.intLiteral
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.select

/**
 * Sign-in's handle suggestions (auth/handle-typeahead). Answers every caller as one who isn't signed in, so it lists only accounts served
 * to a viewer-less query (`accountShownTo(null)`: no opt-out, no take-down) and only what their signed-out profile already shows. Matches
 * by prefix alone, so the `varchar_pattern_ops` indexes serve even two characters: the exact handle, then handle prefixes, then
 * display-name prefixes, then, from [WORD_MIN] characters, a word of the name.
 */
class ActorTypeahead(private val db: Database, private val avatars: AvatarUrls) {
    suspend fun suggest(params: SearchActorsTypeahead.Params): SearchActorsTypeahead.Output {
        val q = normalize(params.q)
        if (q.length < MIN_Q || q.length > MAX_Q) {
            throw XrpcError(HttpStatusCode.BadRequest.value, "InvalidRequest", "q must be $MIN_Q to $MAX_Q characters")
        }
        val limit = (params.limit ?: MAX_LIMIT).coerceIn(1, MAX_LIMIT)
        return db.tx {
            // Through an alias: accountShownTo's subqueries read actors too, and would otherwise correlate to themselves.
            val a = Actors.alias("ta")
            val did = a[Actors.did]
            val handle = a[Actors.handle]
            // An unresolvable account's handle is the placeholder handle.invalid, which isn't the athlete's to be found by.
            val hasHandle = handle neq Handle.INVALID.value
            val name = a[Actors.displayName].lowerCase()
            val match = NameMatch(q)
            val byWord: Op<Boolean> = if (q.length >= WORD_MIN) name like match.wordPrefix else Op.FALSE
            val rank =
                Case()
                    .When(hasHandle and (handle eq q), intLiteral(RANK_EXACT))
                    .When(hasHandle and (handle like match.prefix), intLiteral(RANK_HANDLE_PREFIX))
                    .When(name like match.prefix, intLiteral(RANK_NAME_PREFIX))
                    .Else(intLiteral(RANK_NAME_WORD))
            val rows =
                a.select(did)
                    .where {
                        ((hasHandle and (handle like match.prefix)) or (name like match.prefix) or byWord) and accountShownTo(null, did)
                    }
                    .orderBy(rank to SortOrder.ASC, handle to SortOrder.ASC, did to SortOrder.ASC)
                    // Over-read a little: a reserved name or handle label is filtered after the query.
                    .limit(limit * 2)
                    .map { it[did] }
            val profiles = basicProfiles(rows, avatars)
            val found =
                rows
                    .mapNotNull { profiles[it] }
                    .filter { findableBy(q, it.did.value, it.handle.value, it.displayName, it.nameReserved, String::lowercase) }
                    .take(limit)
                    .map { ActorSuggestion(did = it.did, handle = it.handle, displayName = it.displayName, avatar = it.avatar) }
            SearchActorsTypeahead.Output(actors = found)
        }
    }

    private companion object {
        const val MIN_Q = 2
        const val MAX_Q = 64
        const val MAX_LIMIT = 8
        const val WORD_MIN = 3
        const val RANK_EXACT = 0
        const val RANK_HANDLE_PREFIX = 1
        const val RANK_NAME_PREFIX = 2
        const val RANK_NAME_WORD = 3

        /** Lower case (handles are stored lower case), without the `@` people type before a handle. */
        fun normalize(q: String): String = q.trim().removePrefix("@").trim().lowercase()
    }
}
