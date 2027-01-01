# Space sync throughput

How many athletes' spaces one AppView worker keeps up with (`sync/SpaceSyncer.kt`, spaces/appview-syncer). Only one worker syncs at a
time, so this is a limit of the whole AppView, not of a machine.

Measured 2026-12-31 on a laptop with `postgres:17-alpine`, against a fake PDS that takes 300 ms over every answer. 300 ms is an
assumption, not a measurement of real PDSes. Every space was unchanged and overdue at once, with one notice arriving last.

| | Polls a second | Requests per poll | Notice indexed after |
|---|---|---|---|
| Before: 4 at once, a pull every poll, longest due first | 6.3 | 2 | 24.0 s (behind all 150 polls) |
| Now: 16 at once, unchanged spaces skipped, notices first | 50.0 | 1 | 0.7 s (ahead of 1,000 polls) |

Both are bounded by waiting for the PDS: 16 / 0.3 s is 53 a second.

**What that carries** (arithmetic from the above, not measured). Before, a poll of every space each 5 minutes allowed about 1,900 spaces,
or 470 athletes with 4 each. Now a space that changed in the last hour takes a poll every 5 minutes, and one quiet for 6 hours or more one
every 30 minutes, every second of which also pulls. With a tenth of spaces active, 40,000 spaces (10,000 athletes) need about 43 requests a
second, which is close to the 53 available. Raise `SPACE_SYNC_PARALLELISM` (16, at most 64) before then.

**Against a real PDS** (the local stack's, `@atproto/pds` 0.7.1, the same day, through a quick tunnel). Three writes and their deletes were
each indexed 0.3 to 0.6 s after the PDS took them. A poll of an unchanged space, or one never written to, was one `authorizeSpaceSync` and
no pull. A space made to look a day quiet was next due in 30 minutes; left until its 10-minute registration had really lapsed (45 s before),
a write to it still sent a notice and was indexed in 1.0 s.

**What to watch.** `appview.space.sync.due` staying above zero means the worker is falling behind. The next limit is likely the PDSes' own:
many athletes on one host share its rate limit for the AppView's address, and a `429` only backs off the space it answered.

To run it again (about 50 s; it drops the schema it's pointed at, so use a throwaway database):

```bash
docker run -d --name appview-loadtest -e POSTGRES_USER=appview -e POSTGRES_PASSWORD=appview -e POSTGRES_DB=appview -p 5440:5432 postgres:17-alpine
LOADTEST_JDBC_URL=jdbc:postgresql://localhost:5440/appview scripts/gradlew-queued.sh :server-appview:spaceSyncLoadTest
```
