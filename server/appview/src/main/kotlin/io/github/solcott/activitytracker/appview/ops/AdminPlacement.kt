package io.github.solcott.activitytracker.appview.ops

import kotlinx.coroutines.Deferred

/**
 * Which machine answers the admin site (dev/appview-roles). Its actions drive the workers (a cursor rewind, a block backfill, a worker
 * restart), so only the process holding the [WorkerLock] may run them. Where several AppViews run with the worker role, the others wait for
 * the lock as hot standbys and hand each admin request to the holder.
 */
fun interface AdminPlacement {
    suspend fun place(): Placement

    sealed interface Placement {
        /** This process serves the request. */
        data object Here : Placement

        /** Fly's proxy replays the request on the machine with this id (`fly-replay: instance=<id>`). */
        data class Replay(val machine: String) : Placement

        /** No process holds the lock (one is taking over): retry shortly. */
        data object Unavailable : Placement
    }

    companion object {
        /** A single AppView, or one off Fly: every request is served here, as the lock is held or being waited for by this process. */
        val HERE = AdminPlacement { Placement.Here }

        /**
         * On Fly ([machine] set), every process with the worker role but one waits for [lock] and hands the admin site to the holder;
         * elsewhere, or without the worker role, [HERE].
         */
        fun of(lock: Deferred<WorkerLock>?, machine: String?, holder: suspend () -> String?): AdminPlacement =
            if (lock != null && machine != null) lockHolder(lock, holder) else HERE

        /**
         * On Fly: served here once this process holds [lock], else replayed to the machine [holder] names (the lock's holder, read from the
         * database), or unavailable while there is none.
         */
        fun lockHolder(lock: Deferred<WorkerLock>, holder: suspend () -> String?) = AdminPlacement {
            if (lock.isCompleted) Placement.Here else holder()?.let(Placement::Replay) ?: Placement.Unavailable
        }
    }
}
