package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ActorSuggestion
import io.github.solcott.activitytracker.lexicon.app.SearchActorsTypeahead
import io.ktor.http.HttpStatusCode
import org.jetbrains.exposed.v1.core.Case
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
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
            val did = Actors.did
            val handle = Actors.handle
            val match = ActorPrefixMatch(q)
            val rows =
                Actors.select(did)
                    .where { match.found and accountShownTo(null, did) }
                    .orderBy(match.rank to SortOrder.ASC, handle to SortOrder.ASC, did to SortOrder.ASC)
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

        /** Lower case (handles are stored lower case), without the `@` people type before a handle. */
        fun normalize(q: String): String = q.trim().removePrefix("@").trim().lowercase()
    }
}

/**
 * The accounts an already lower-cased [q] finds by prefix alone, so the `varchar_pattern_ops` indexes serve even one character ([found]),
 * and how well each matches ([rank], lower is better): the exact handle, then handle prefixes, then display-name prefixes, then, from
 * [WORD_MIN] characters, a word of the name. Sign-in's suggestions and mentions' share it.
 */
internal class ActorPrefixMatch(q: String) {
    // An unresolvable account's handle is the placeholder handle.invalid, which isn't the athlete's to be found by.
    private val hasHandle = Actors.handle neq Handle.INVALID.value
    private val name = Actors.displayName.lowerCase()
    private val match = NameMatch(q)
    private val byWord: Op<Boolean> = if (q.length >= WORD_MIN) name like match.wordPrefix else Op.FALSE

    /** Found by the handle's start, which also says where in the handles' order to look: at [q] and after. */
    val byHandle: Op<Boolean> = hasHandle and (Actors.handle greaterEq q) and (Actors.handle like match.prefix)

    val found: Op<Boolean> = (hasHandle and (Actors.handle like match.prefix)) or (name like match.prefix) or byWord

    val rank: Expression<Int> =
        Case()
            .When(hasHandle and (Actors.handle eq q), intLiteral(RANK_EXACT))
            .When(hasHandle and (Actors.handle like match.prefix), intLiteral(RANK_HANDLE_PREFIX))
            .When(name like match.prefix, intLiteral(RANK_NAME_PREFIX))
            .Else(intLiteral(RANK_NAME_WORD))

    private companion object {
        const val WORD_MIN = 3
        const val RANK_EXACT = 0
        const val RANK_HANDLE_PREFIX = 1
        const val RANK_NAME_PREFIX = 2
        const val RANK_NAME_WORD = 3
    }
}
