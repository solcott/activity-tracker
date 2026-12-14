package io.github.solcott.activitytracker.data.profile

import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.CheckName

/**
 * Asks the AppView whether a name is reserved for someone else (identity/reserved-names), for the name fields of Create club, Edit club and
 * Edit profile and for Organization settings' notice, through the profile, organization and club repositories. The answer only warns:
 * nothing is refused on it.
 */
class NameChecks(private val clients: SessionClients) {
    /**
     * The reservation's name as written when [name] is reserved for someone other than [subject] (the signed-in account, or a club they
     * manage; null for a club not made yet, which owns nothing), else null. A blank name, and a check that fails, answer null: a warning
     * the app can't give is no warning.
     */
    suspend fun reservedFor(name: String, subject: Did?): String? {
        val trimmed = name.trim().take(CheckName.MAX_NAME_LENGTH)
        if (trimmed.isEmpty()) return null
        val answer = runSuspendCatching {
            clients.appView.query(CheckName.method, CheckName.Params(trimmed, subject = subject))
        }
            .getOrNull()
        return answer?.takeIf { it.reserved }?.let { it.name ?: trimmed }
    }
}
