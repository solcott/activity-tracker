# dev/segment-job-claims Specification

## Purpose

How the AppView's segment matcher claims queued jobs before running them, so a job never runs twice at once, a runner that dies doesn't strand its jobs, and independent jobs can run in parallel.

## Requirements

### Requirement: A job is claimed before it runs
A runner SHALL run a due segment job only after claiming it: the claim records the runner and a lease expiry, and SHALL succeed for one runner only while no live lease is held on that job. A job whose lease has expired SHALL be claimable again.

#### Scenario: Two runners reach the same job
- **WHEN** two runners try to claim the same due job at the same moment
- **THEN** exactly one claims and runs it, and the other moves on to other jobs

#### Scenario: A runner dies mid-job
- **WHEN** the process running a job stops before finishing it
- **THEN** the job becomes claimable once its lease expires and runs again from the start

### Requirement: A job re-queued while running waits for its run
A job enqueued again while a runner holds it SHALL NOT be claimed by another runner until that run ends. When the run ends, the job SHALL stay queued, due as enqueued, and released for the next claim, so it runs exactly once more.

#### Scenario: A track changes while it's being matched
- **WHEN** a segment track is written again while its `track` job runs
- **THEN** no second run of that job starts meanwhile, and one more run starts after the first ends

### Requirement: Long runs keep their claim
A runner SHALL renew its lease while a job runs, so a job running longer than one lease is never claimed by another runner while its runner is alive.

#### Scenario: A quality job over every dataset
- **WHEN** a `quality` job runs for longer than a lease
- **THEN** its lease is renewed and no other runner starts it

### Requirement: Only independent kinds run in parallel
The matcher SHALL run at most the configured number of jobs at once (default one), and SHALL run in parallel only jobs of kinds declared independent of every other kind running. A kind SHALL be declared independent only with a test that runs it beside the others and shows results identical to running them in sequence.

#### Scenario: Default configuration
- **WHEN** the parallelism setting is unset
- **THEN** jobs run one at a time, as before this change

#### Scenario: Terrain sampling beside track matching
- **WHEN** parallelism is 4 and both `elevation` and `track` jobs are due
- **THEN** `elevation` jobs run beside the serial `track` jobs, and no two `track` jobs run at once

### Requirement: Retries and dead letters are unchanged by claims
A claimed job that fails SHALL be released with its backoff, error and attempt count exactly as an unclaimed run records them today, and one that gives up SHALL move to the dead letters as today. An operator's retry, requeue or drop of a job SHALL take effect whether or not it is claimed, and a drop SHALL make its running attempt's outcome change nothing.

#### Scenario: Dropping a running job
- **WHEN** an operator drops a retrying job while a runner holds it
- **THEN** the job leaves the queue, and the run's end neither re-queues it nor records it as failed
