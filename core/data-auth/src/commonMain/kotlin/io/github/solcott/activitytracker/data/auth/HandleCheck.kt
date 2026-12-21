package io.github.solcott.activitytracker.data.auth

import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.atproto.identity.HandleNotFoundException
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.lexicon.Handle

/**
 * Whether a typed handle has an account, asked when typing pauses (auth/handle-typeahead, design D6). Only a lookup that answered that the
 * handle has none is [Missing]: a device that couldn't ask is never told so.
 */
@Inject
class HandleCheck(private val identity: IdentityResolver) {
    enum class Result {
        Found,
        Missing,
        Unknown,
    }

    suspend fun check(typed: String): Result = runSuspendCatching {
        identity.resolveHandle(Handle(normalize(typed)))
    }
        .fold(onSuccess = { Result.Found }, onFailure = { if (it is HandleNotFoundException) Result.Missing else Result.Unknown })

    companion object {
        /** Text worth checking: a dot, no spaces, and not a DID. */
        fun looksLikeHandle(typed: String): Boolean {
            val text = normalize(typed)
            return '.' in text && text.none { it.isWhitespace() } && !text.startsWith("did:") && !text.endsWith('.')
        }

        private fun normalize(typed: String): String = typed.trim().removePrefix("@").lowercase()
    }
}
