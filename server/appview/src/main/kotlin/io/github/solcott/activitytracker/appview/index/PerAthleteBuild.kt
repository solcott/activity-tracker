package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.ops.drainBatches
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.notInSubQuery
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select

/**
 * Runs [build] once for each athlete with an activity whose DID isn't in [built], the column of the table that lists those done, and adds
 * it there: one athlete per transaction, so a restart resumes with the athletes left. Returns how many athletes it did.
 */
internal suspend fun buildPerAthlete(db: Database, built: Column<String>, build: JdbcTransaction.(author: String) -> Unit): Int =
    // Until a batch finds no athlete left: each one built leaves the selection.
    drainBatches(1) {
        val authors = db.tx {
            Activities.select(Activities.authorDid)
                .where { Activities.authorDid notInSubQuery built.table.select(built) }
                .withDistinct()
                .limit(ATHLETES_AT_ONCE)
                .map { it[Activities.authorDid] }
        }
        for (author in authors) {
            db.tx {
                build(author)
                built.table.insertIgnore { it[built] = author }
            }
        }
        authors.size
    }

private const val ATHLETES_AT_ONCE = 200
