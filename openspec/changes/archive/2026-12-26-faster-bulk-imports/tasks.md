# Tasks

`accept-uploaded-track-type` lands first.

## 1. Try it first (design D4)

- [x] 1.1 In an optimized web build, record which code sets each timer while a batch saves with its tab hidden; verify by naming the timer the save waits on, and note it with the chosen fix in design.md. If it belongs to a library and can't be avoided, stop and ask.
- [x] 1.2 With `accept-uploaded-track-type` in place, time saving 20 single activities, 20 combined pairs, and 20 pairs with the tab hidden; verify by noting time per activity, first against last, in design.md as the baseline.

## 2. Held writes (design D1)

- [x] 2.1 Leave held rows out of a run before it starts and delete unreferenced blobs once per run; verify with tests that a run over 3,000 held rows makes no database write, that a like is sent past them, and that the existing order, hold and rejection tests pass.
- [x] 2.2 Update `data-and-auth.md`; verify with `scripts/check-agent-sync.sh`.

## 3. Combining in a batch (design D2, D3)

- [x] 3.1 Let `ActivityManager.combine` queue without draining, and save all of a batch's groups inside one read of the privacy zones and training; verify with tests that 20 groups read each setting once, that groups queue with the network down, and that a stopped save resumes under the same record keys.
- [x] 3.2 Send a logged activity's own queued writes before combining into it, and only then; verify with tests with and without such writes.
- [x] 3.3 Leave exact copies out of Combine for all; verify with presenter tests for each scenario in `specs/feed/batch-import`, and that the save action's counts follow.

## 4. Reading (design D5)

- [x] 4.1 Skip a FIT file of another kind from its `file_id` on every decoder; verify with fixtures for an activity, a wellness file, a file with a damaged first message, and that an activity's result is unchanged.
- [x] 4.2 Count skipped files in the reading progress; verify with a test that an archive of only other files still reports rising numbers, and that cancelling during them works.

## 5. Hidden tab (design D4)

- [x] 5.1 Trace showed no timer to remove (1.1): require that a hidden save goes on, not that it keeps its pace; verify that a save hidden for over a minute, with the old build under Chrome's once-a-minute timer limit and with the new one, keeps queuing and waits on no timer.

## 5b. Long queues (design D6)

- [x] 5.2 Index the queue by account and operation, with a migration; verify with a query plan test and a migration test that keeps queued rows.
- [x] 5.3 Repeat the full import, and save the same 20 activities behind an empty queue and a long one; verify that they take about as long, and note it in design.md.

## 6. Together

- [x] 6.1 Repeat 1.2; verify that combined pairs no longer slow down from first to last, and note the numbers beside the baseline.
- [x] 6.2 Import the full Garmin export on the web into a new local test account, using Combine for all; verify that the PDS holds one record per distinct activity plus the two real pairs' combined ones, that tracks and streams exist, and note the total time.
- [x] 6.3 Run `./gradlew check` and `scripts/ios-test.sh`; verify both pass.
