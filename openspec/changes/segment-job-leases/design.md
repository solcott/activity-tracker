# Design

## Context

`SegmentMatcher.runDue` reads up to 20 due rows of `segment_match_jobs` (primary key `(kind, subject_uri)`) oldest first and runs them one by one in the worker. Completion is already a compare-and-set: `dequeue` deletes the row only if `enqueued_at` still equals the value read, so a job re-enqueued mid-run (the indexer's `upsert` resets `enqueued_at`, `attempts`, `last_error`, `first_failed_at`) survives and runs again. A failure updates the row under the same condition. Since one worker holds the worker lock (dev/appview-roles), one runner exists and nothing claims anything. The indexer's in-memory per-URI locks cover record writes, not the matcher's derived tables, and the matcher writes only derived data (efforts, candidate riders, pairs, elevation, fits, board efforts).

## Goals / Non-Goals

**Goals:**
- A claim protocol that is correct for any number of runners, in one process or several, on PostgreSQL and on H2 (tests).
- Parallel runs inside the worker for kinds shown independent, starting with the terrain kinds.
- No change in what the jobs compute, or in retries, dead letters and operator actions.

**Non-Goals:**
- A separate matcher process or role. The claim protocol allows one later, but this change keeps every runner in the worker, so the worker lock still guards the indexer's single-writer assumption.
- Making `track`, `segment`, `candidate`, `group`, `tiers`, `site`, `event` or `quality` parallel. Each touches shared aggregates (a segment's effort elevation median, `refreshBoardEfforts` scopes, candidate `ridden`, pairs) and needs its own audit. They stay in one serial lane.
- Replacing the queue with a library or broker.

## Decisions

**D1. Claim columns on the job row.** Add `claimed_by VARCHAR(64) NULL` and `lease_until BIGINT NULL` to `segment_match_jobs` (next `V<n>`, portable SQL). A runner id is `<FLY_MACHINE_ID or hostname>/<lane>/<n>`. *Alternative:* a separate `segment_job_claims` table. Rejected: it needs a join in every due read and a second row to clean up on every path that deletes a job.

**D2. Claim with a portable conditional UPDATE.** Read candidates as today (due, plus `lease_until IS NULL OR lease_until < now`, in this lane's kinds, oldest first, limited), then claim each with `UPDATE … SET claimed_by = ?, lease_until = ? WHERE kind = ? AND subject_uri = ? AND enqueued_at = ? AND (lease_until IS NULL OR lease_until < ?)`. It counts as claimed only when one row was updated. *Alternative:* PostgreSQL's `FOR UPDATE SKIP LOCKED` in one statement. It's faster under heavy contention, but it's PostgreSQL-only, so H2 tests couldn't exercise it, and at one worker with a handful of lanes contention is negligible. It can be added later behind the dialect check as an optimization with the same semantics.

**D3. Re-enqueue keeps the claim.** `SegmentJobs.enqueue`'s upsert doesn't touch `claimed_by` and `lease_until`. So a held job re-queued mid-run stays unclaimable until its runner releases it. At the end of a run:
- `done`: delete the row if `enqueued_at` is unchanged, as today. Otherwise clear the claim, leaving the newer job due.
- `failed`: as today, but the update also clears the claim. If `enqueued_at` changed, only the claim is cleared.

Every release is conditioned on `claimed_by = me`, so a runner whose lease expired and was taken over can't release the new holder's claim.

**D4. Leases renewed by a heartbeat.** The lease is 5 minutes, and a runner renews it every minute while the job runs, conditioned on `claimed_by = me`. If the renewal finds the claim gone (dropped by an operator, or taken after expiry), the runner cancels the job's coroutine and records nothing. *Alternative:* a lease long enough for the longest job. Rejected: `quality` grows with the number of datasets, and a long lease strands a dead runner's job for that long.

**D5. Lanes.** A lane is a set of kinds and a concurrency.
- The serial lane holds every kind not declared independent, at concurrency 1. Its jobs keep today's order (oldest due first, across those kinds).
- The terrain lane (`elevation`, `path-elevation`) gets `SEGMENT_JOB_PARALLELISM - 1` runners, so the default of 1 means one serial runner and nothing else.

Terrain jobs read tiles and update one segment's or path's `terrain_*` columns, conditioned on the line they sampled, so they don't conflict with each other or with matching. A kind joins a parallel lane only with a test that runs it concurrently against the serial kinds and compares the result with a sequential run (spec: "Only independent kinds run in parallel").

**D6. Operators' actions.**
- `dropRetrying` deletes the row whether or not it's claimed, and the runner's conditional release then finds nothing.
- `retryNow` sets `enqueued_at` to now. On a claimed job, that makes the end-of-run CAS fail, so the job stays and runs once more.
- Bulk requeues insert only unqueued subjects, as today.
- The summary counts `lease_until >= now` per kind.

**D7. Startup.** Claims held by this runner id from a previous life aren't special: they expire. No sweep at startup. A restarted worker waits at most one lease (5 minutes) before re-running a job it was holding when it died.

## Risks / Trade-offs

- **[Lease too short for a stalled DB call]** A runner blocked on the database past 5 minutes without renewing loses its claim and another runner may start the job. → The renewal runs on its own coroutine and dispatcher, separate from the job's. Losing the claim cancels the job. Each job's writes are idempotent replacements (`replaceEfforts`, upserts), so a duplicate partial run converges.
- **[Hidden coupling between kinds]** A kind declared independent could share an aggregate we missed. → Independence is opt-in per kind, gated by a concurrent-vs-sequential equality test, and only the terrain kinds are declared here.
- **[More statements per job]** Each job adds a claim `UPDATE` and a heartbeat per minute. → Negligible next to a job's own reads; measured on the Queues page's throughput during a rematch on the local stack.
- **[Rollback]** The columns are additive. The previous release ignores them, and claims left behind just block their jobs until the leases run out (5 minutes).
