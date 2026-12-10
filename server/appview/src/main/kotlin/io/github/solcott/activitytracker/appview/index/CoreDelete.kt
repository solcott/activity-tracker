package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.FormyCoreDeletes
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import kotlin.time.Duration.Companion.days
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.upsert

// Tombstones (feed/formy-adoption): another app's shared record deleted at an rkey holding one of the athlete's activities, listed to that
// athlete alone by `feed.getSharedCoreDeletes` until their client confirms the delete and follows it, the activity goes, or they expire.

/** A tombstone: the rkey [author]'s deleted shared record and their activity shared, and when the delete was seen. */
internal class CoreDelete(val rkey: String, val seenAt: Long)

/** Keeps a tombstone for [author]'s [rkey], seen [now], dropping every one past [CORE_DELETE_TTL] on the way. */
internal fun JdbcTransaction.keepCoreDelete(author: Did, rkey: String, now: Long) {
    FormyCoreDeletes.deleteWhere { seenAt less now - CORE_DELETE_TTL.inWholeMilliseconds }
    FormyCoreDeletes.upsert {
        it[FormyCoreDeletes.authorDid] = author.value
        it[FormyCoreDeletes.rkey] = rkey
        it[seenAt] = now
    }
}

/** After a delete of [author]'s activity [uri]: once no copy of it is indexed, the tombstone at its rkey has nothing left to delete. */
internal fun JdbcTransaction.ownActivityGone(author: Did, uri: AtUri) {
    val rkey = uri.rkey ?: return
    if (!Activities.select(Activities.uri).where { Activities.uri eq uri.value }.empty()) return
    FormyCoreDeletes.deleteWhere { (authorDid eq author.value) and (FormyCoreDeletes.rkey eq rkey) }
}

/** [viewer]'s tombstones seen within [CORE_DELETE_TTL] of [now], oldest first. */
internal fun JdbcTransaction.formyCoreDeletesOf(viewer: Did, now: Long): List<CoreDelete> =
    FormyCoreDeletes.select(FormyCoreDeletes.rkey, FormyCoreDeletes.seenAt)
        .where {
            (FormyCoreDeletes.authorDid eq viewer.value) and (FormyCoreDeletes.seenAt greaterEq now - CORE_DELETE_TTL.inWholeMilliseconds)
        }
        .orderBy(FormyCoreDeletes.seenAt)
        .map { CoreDelete(it[FormyCoreDeletes.rkey], it[FormyCoreDeletes.seenAt]) }

/** How long a tombstone is listed: long enough for an athlete to open the app on some device. */
internal val CORE_DELETE_TTL = 30.days
