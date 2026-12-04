package io.github.solcott.activitytracker.appview.ops

/**
 * What one AppView process does (dev/appview-roles), from `APPVIEW_ROLES`: [API] serves clients, PDSes and space hosts (every XRPC route,
 * `checkAccess` among them, the well-known documents and the image routes), and [WORKER] runs every background worker (Jetstream, the space
 * syncer, the segment matcher and the rest) and the admin site, whose actions drive those workers. Both by default.
 *
 * Any number of API processes may run, so the API survives one restarting. One worker runs at a time: indexing assumes a single writer (the
 * indexer's per-URI locks are in memory), so a worker holds [WorkerLock] while it runs, and a second waits for it.
 */
enum class AppViewRole(val key: String) {
    API("api"),
    WORKER("worker");

    companion object {
        val ALL: Set<AppViewRole> = entries.toSet()

        /**
         * `APPVIEW_ROLES`: comma-separated keys; unset or blank is [ALL]. An unknown key fails start-up rather than run less than asked.
         */
        fun parse(value: String?): Set<AppViewRole> {
            val keys = value.orEmpty().split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
            if (keys.isEmpty()) return ALL
            return keys.mapTo(mutableSetOf()) { key ->
                requireNotNull(entries.firstOrNull { it.key == key }) {
                    "APPVIEW_ROLES: unknown role '$key' (expected ${entries.joinToString(" or ") { it.key }})"
                }
            }
        }
    }
}
