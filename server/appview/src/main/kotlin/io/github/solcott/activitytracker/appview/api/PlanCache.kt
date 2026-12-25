package io.github.solcott.activitytracker.appview.api

import org.jetbrains.exposed.v1.core.vendors.PostgreSQLDialect
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction

/**
 * [read], planned for its own parameters on PostgreSQL. Once a prepared statement has run 5 times Postgres may switch it to one generic
 * plan for every parameter, which can be far worse (docs/perf/appview-read-path.md): a segment board's windowed ranking took 1.4 s where a
 * custom plan takes 0.2 s, its list of boards 3 times as long, and the first accounts by handle for one letter 0.4 s in place of 3 ms,
 * since a generic plan can't know that a pattern matches nearly everyone. Forcing custom plans on every statement would replan each of a
 * page's statements, so only these are: `SET LOCAL` lasts to the end of the transaction, and the setting goes back to its default right
 * after. A failed read aborts the transaction, which ends the setting with it, so only a read that succeeds resets it.
 */
internal fun <T> JdbcTransaction.customPlanned(read: () -> T): T = planned("force_custom_plan", read)

/**
 * [read] on the plan PostgreSQL keeps for the statement, once the driver has prepared it: [Listing]'s names every rule for every kind of
 * subject, so planning it takes 115 ms and running it 5 to 30, and its bounded candidates make one plan as good for any athlete
 * (docs/perf/appview-read-path.md). Set back right after, for the transaction's other statements.
 */
internal fun <T> JdbcTransaction.genericPlanned(read: () -> T): T = planned("force_generic_plan", read)

/** [read] with PostgreSQL's `plan_cache_mode` set to [mode], and back to its default after; as it is on any other database. */
private fun <T> JdbcTransaction.planned(mode: String, read: () -> T): T {
    if (db.dialect !is PostgreSQLDialect) return read()
    exec("SET LOCAL plan_cache_mode = $mode")
    return read().also { exec("SET LOCAL plan_cache_mode TO DEFAULT") }
}
