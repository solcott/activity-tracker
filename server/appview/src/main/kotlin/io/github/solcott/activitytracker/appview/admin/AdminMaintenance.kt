package io.github.solcott.activitytracker.appview.admin

import io.github.solcott.activitytracker.appview.ops.RoundGuard
import io.github.solcott.activitytracker.appview.ops.WorkerHandle
import io.github.solcott.activitytracker.appview.segments.pruneCourseGrants
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.delay
import org.jetbrains.exposed.v1.jdbc.Database
import org.slf4j.LoggerFactory

/**
 * The admin site's upkeep (admin/admin-site): prunes expired sessions, audit entries past [AdminAudit.RETENTION] and rejected and revoked
 * course grants 30 days after their window. A supervised loop (`WorkerNames.ADMIN_MAINTENANCE`) in the worker, which alone mounts the admin
 * site.
 */
class AdminMaintenance(private val db: Database, private val clock: Clock = Clock.System) {
    private val log = LoggerFactory.getLogger(AdminMaintenance::class.java)
    private val sessions = AdminSessionStore(db, clock)
    private val audit = AdminAudit(db, clock)

    /** Prunes both now and every [interval]; each prune is its own step, so one failing doesn't skip the other. */
    suspend fun run(worker: WorkerHandle = WorkerHandle.None, interval: Duration = 24.hours): Nothing {
        val guard = RoundGuard(worker, log)
        while (true) {
            guard.round {
                guard("Pruning admin sessions") { sessions.prune() }
                guard("Pruning the admin audit log") { audit.prune() }
                // Rejected and revoked course grants, 30 days after their window (segments/trail-updates).
                guard("Pruning course grants") { pruneCourseGrants(db, clock.now().toEpochMilliseconds()) }
            }
            delay(interval)
        }
    }
}
