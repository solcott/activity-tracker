package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.SpaceSync
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlinx.serialization.SerializationException
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.slf4j.Logger

/**
 * Whether [space] is still synced, locking its `space_sync` row until this transaction ends if so: a write from a space sync indexes
 * nothing once this is false, and `deleteActor` and a drop (which delete the row first) wait for a write that took the lock.
 */
internal fun JdbcTransaction.lockSyncedSpace(space: SpaceUri): Boolean =
    !SpaceSync.selectAll().where { SpaceSync.space eq space.value }.forUpdate().empty()

/**
 * Runs [index] on an untrusted record, skipping it with a debug line naming [what] when it doesn't decode (a [SerializationException]) or
 * breaks a rule (an [IllegalArgumentException]): null then, else what [index] returned.
 */
internal inline fun <T> indexOrSkip(log: Logger, what: () -> String, index: () -> T): T? =
    try {
        index()
    } catch (e: SerializationException) {
        // Before IllegalArgumentException, which SerializationException extends.
        log.debug("Skipping undecodable {}: {}", what(), e.message)
        null
    } catch (e: IllegalArgumentException) {
        log.debug("Skipping invalid {}: {}", what(), e.message)
        null
    }
