# Proposal

## Why

The segment matcher reads due jobs from `segment_match_jobs` with a plain `SELECT … ORDER BY enqueued_at LIMIT 20` and runs them one at a time, so nothing stops two runners from taking the same job. Today the worker lock guarantees a single runner, so that's safe, but it also caps the matcher at one job at a time on one machine. That cap matters when a big run lands at once: an operator's rematch of every held track, elevation recomputes over a region, a segment import's candidates. Terrain sampling (`elevation`, `path-elevation`) mostly waits on tile reads, and it now waits serially behind every track job. Claiming jobs with a lease is the groundwork for running more than one job at once, first inside the worker and later, if it's ever needed, in a separate process.

Not urgent: nothing is wrong today. It's worth doing before the first large import region lands in production, or when the Queues page shows a backlog that takes hours to drain.

## What Changes

- A segment job is claimed before it runs: the claim records who holds it and until when (a lease), and a job that's held can't be claimed again until its lease runs out. A runner that dies leaves its jobs claimable once their leases expire.
- A job enqueued again while it runs (today's `enqueued_at` check) is never run by a second runner at the same time. It waits for the first run to finish, then runs once more.
- Long jobs renew their lease while they run, so a slow `quality` or `segment` job isn't taken over mid-run.
- The matcher may run jobs of kinds declared independent in parallel, up to a configured limit (`SEGMENT_JOB_PARALLELISM`, default 1, so behavior is unchanged until it's raised). It starts with the terrain kinds. Other kinds stay serial until each is shown safe to run beside the rest.
- The admin Queues page shows how many jobs are running (claimed) per kind, next to the due and retrying counts.
- A Flyway migration adds the claim columns. Nothing else in the job lifecycle changes: retries, backoff, dead letters, and the operators' retry, requeue and drop actions work as today.

## Capabilities

### New Capabilities
- `dev/segment-job-claims`: how segment jobs are claimed, leased, released and run in parallel, so no job ever runs twice at once and a dead runner's jobs are picked up again.

### Modified Capabilities
- `admin/job-queues`: the queue summary also counts running jobs per kind.

## Impact

- `server/appview`: `segments/SegmentMatcher.kt` (claim, renew, release, parallel lanes), `segments/SegmentJobs.kt` (enqueue keeps a held claim), `segments/SegmentQueue.kt` (running count; retry and drop act on held jobs as today), `db/Tables.kt` and a new migration, `AppViewConfig` (`SEGMENT_JOB_PARALLELISM`), `admin/JobQueuesPage.kt`.
- No lexicon, client or API change. H2 tests keep working: the claim is a portable conditional `UPDATE`, not a PostgreSQL-only `SKIP LOCKED`.
