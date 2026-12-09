# Tasks

## 1. Schema and configuration

- [ ] 1.1 Add migration `V<next>__segment_job_claims.sql`: `claimed_by VARCHAR(64) NULL`, `lease_until BIGINT NULL` on `segment_match_jobs`, plus an index on `(lease_until)` if the due read's plan needs one (check with EXPLAIN on the load-test seed)
- [ ] 1.2 Add the columns to `SegmentMatchJobs` in `db/Tables.kt`, and `SEGMENT_JOB_PARALLELISM` (default 1, at least 1) to `AppViewConfig.fromEnv` with a config test

## 2. Claims in the matcher

- [ ] 2.1 Claim before running (D2): the due read leaves out live leases, and each candidate is claimed with the conditional `UPDATE`; only claimed jobs run
- [ ] 2.2 Release at the end (D3): `done` and `failed` clear the claim conditioned on `claimed_by`, and a re-enqueued job stays due
- [ ] 2.3 Keep the claim through enqueue: the `SegmentJobs.enqueue` upsert leaves `claimed_by`/`lease_until` alone; a test enqueues mid-run and sees exactly one more run, never two at once
- [ ] 2.4 Heartbeat (D4): renew every minute on its own coroutine, and cancel the job and record nothing when the claim is gone; tests with a fake clock for expiry, takeover and drop-while-running
- [ ] 2.5 Two runners against one H2 database (two matcher instances in a test): every job runs exactly once and the results equal a single runner's

## 3. Lanes

- [ ] 3.1 Lanes (D5): a serial lane over every kind not declared independent, and a terrain lane for `elevation` and `path-elevation` with `SEGMENT_JOB_PARALLELISM - 1` runners; the default runs exactly as today
- [ ] 3.2 Independence test for the terrain kinds: run them concurrently with `track` and `segment` jobs on a shared fixture and compare every derived table with a sequential run
- [ ] 3.3 Wire the lanes into `WorkerSupervisor` under the existing `segment-matcher` worker name, so status, restarts and metrics stay one worker

## 4. Operators

- [ ] 4.1 `SegmentQueue.summary` counts running jobs per kind; the Queues page shows the column; update `AdminTilesTest`/queue page tests and `AdminPrivacyTest` probes if the page changes
- [ ] 4.2 Check `retryNow`, `dropRetrying`, `requeue` and the bulk requeues against claimed jobs (D6), with a test each

## 5. Verify and document

- [ ] 5.1 `:server-appview:test`, detekt and ktfmt pass
- [ ] 5.2 On the local stack, run a rematch of every track with `SEGMENT_JOB_PARALLELISM=4` and terrain tiles set: the queue drains, the Queues page shows running jobs, and segments' efforts and elevation equal a run with parallelism 1
- [ ] 5.3 Update `.agents/rules/appview.md` (the segment queue paragraph), `docs/runbooks/appview-production.md` (the setting), and AGENTS.md if a command changes
