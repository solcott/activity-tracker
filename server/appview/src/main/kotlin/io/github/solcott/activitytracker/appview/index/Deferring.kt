package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.segments.lockBoardAuthors
import org.jetbrains.exposed.v1.core.Key
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction

/**
 * Runs [block] while what it leaves to rederive gathers in [pending], kept on the transaction under [key], then has [rederive] do it all
 * once. Every athlete it names ([authors]) is held first and at once, in DID order ([lockBoardAuthors]), so two transactions rederiving
 * several never wait on each other. Nested calls with the same [key] join the outermost; when [block] throws, nothing is rederived.
 */
internal fun <P : Any, T> JdbcTransaction.deferring(
    key: Key<P>,
    pending: P,
    authors: (P) -> Collection<String>,
    rederive: (P) -> Unit,
    block: () -> T,
): T {
    if (getUserData(key) != null) return block()
    putUserData(key, pending)
    val result =
        try {
            block()
        } finally {
            removeUserData(key)
        }
    lockBoardAuthors(authors(pending))
    rederive(pending)
    return result
}
