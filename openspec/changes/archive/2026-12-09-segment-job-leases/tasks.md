# Tasks

## 1. Schema and configuration

- [x] 1.1 Add migration `V<next>__segment_job_claims.sql`: `claimed_by VARCHAR(64) NULL`, `lease_until BIGINT NULL` on `segment_match_jobs`, plus an index on `(lease_until)` if the due read's plan needs one (check with EXPLAIN on the load-test seed) — none added: the due read still seeks `segment_match_jobs_enqueued_idx` and filters the lease on those rows; the load-test seed was removed before this ran, so no EXPLAIN
- [x] 1.2 Add the columns to `SegmentMatchJobs` in `db/Tables.kt`, and `SEGMENT_JOB_PARALLELISM` (default 1, at least 1) to `AppViewConfig.fromEnv` with a config test

## 2. Claims in the matcher

- [x] 2.1 Claim before running (D2): the due read leaves out live leases, and each candidate is claimed with the conditional `UPDATE`; only claimed jobs run
- [x] 2.2 Release at the end (D3): `done` and `failed` clear the claim conditioned on `claimed_by`, and a re-enqueued job stays due
- [x] 2.3 Keep the claim through enqueue: the `SegmentJobs.enqueue` upsert leaves `claimed_by`/`lease_until` alone; a test enqueues mid-run and sees exactly one more run, never two at once
- [x] 2.4 Heartbeat (D4): renew every minute on its own coroutine, and cancel the job and record nothing when the claim is gone; tests with a fake clock for expiry, takeover and drop-while-running
- [x] 2.5 Two runners against one H2 database (two matcher instances in a test): every job runs exactly once and the results equal a single runner's

## 3. Lanes

- [x] 3.1 Lanes (D5): a serial lane over every kind not declared independent, and a terrain lane for `elevation` and `path-elevation` with `SEGMENT_JOB_PARALLELISM - 1` runners; the default runs exactly as today
- [x] 3.2 Independence test for the terrain kinds: run them concurrently with `track` and `segment` jobs on a shared fixture and compare every derived table with a sequential run
- [x] 3.3 Wire the lanes into `WorkerSupervisor` under the existing `segment-matcher` worker name, so status, restarts and metrics stay one worker

## 4. Operators

- [x] 4.1 `SegmentQueue.summary` counts running jobs per kind; the Queues page shows the column; update `AdminTilesTest`/queue page tests and `AdminPrivacyTest` probes if the page changes
- [x] 4.2 Check `retryNow`, `dropRetrying`, `requeue` and the bulk requeues against claimed jobs (D6), with a test each

## 5. Verify and document

- [x] 5.1 `:server-appview:test`, detekt and ktfmt pass
- [x] 5.2 On the local stack, run a rematch of every track with `SEGMENT_JOB_PARALLELISM=4` and terrain tiles set: the queue drains, the Queues page shows running jobs, and segments' efforts and elevation equal a run with parallelism 1 — done 2026-12-09 on the local stack, whose one held track gave the serial lane a single `track` job; the load was 9,036 Utah segments (Draper to Lehi) with their terrain cleared, re-queued by the startup backfill: parallelism 4 drained them in 28 s, with up to 2 jobs seen claimed at once on one-second samples (`terrain/0`, `terrain/2`), parallelism 1 in 37 s; both gave byte-identical gain, loss, maximum grade and profile for every segment, equal to the values before; no failures, errors or claims left. The running counts were read with the Queues page's own query, not through a signed-in page
- [x] 5.3 Update `.agents/rules/appview.md` (the segment queue paragraph), `docs/runbooks/appview-production.md` (the setting), and AGENTS.md if a command changes
