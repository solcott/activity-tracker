# Design

## Context

See proposal.md for why. What the profile and the code show:

- **Held writes.** `OutboxProcessor.run` lists the whole queue, walks every row, and calls `deleteUnreferencedBlobs` after each row with a shared blob, including rows it only held. With 386 to 546 held rows, 28 s of saving ran about 2,700 of those deletes. Each is a transaction and is followed by Room's check for changed tables. SQLite time per combined pair doubled between the first pair and the sixteenth, while network time stayed the same.
- **Combining.** `ActivityManager.combine` publishes the members and builds the combined activity, draining the outbox inline each time. Outside `withReadOnce` and `withTrainingReadOnce`, each publish reads the privacy zones, profile and training again: 343 reads for about 16 pairs, against 7 for 20 activities saved singly. `publishBatch(drain = false)` already does both for single activities.
- **Exact copies.** `BatchSelection.withShownAction` sets Combine wherever `canCombine` holds. Ticking one row already avoids it (`selectedAction`). `feed/import-duplicates` lets the athlete choose Combine for an exact copy, and an exact copy is judged by start, length, distance and device, not by its bytes.
- **Hidden tab.** With the tab hidden, 24 of 61 seconds went on waits of about a second between the end of one database transaction and the next listing of the queue. Browsers run a hidden tab's timers at most once a second, so a timer is involved, but the profile doesn't show whose. The user's import went from 5 to 8 s a group to 40 to 67 s; the test reproduced a jump of the same kind, not that size.
- **Reading.** `BatchReader` emits progress only after a file it could read, so thousands of other files pass in silence. Every FIT file is fully decoded before its type is known.

## Goals / Non-Goals

**Goals:**
- Time per activity that doesn't grow with the length of the import.
- One way to queue a batch, for single and combined activities.

**Non-Goals:**
- Changing the order of writes, hold keys, rate-limit pacing or resuming.
- Changing what an exact copy is.

## Decisions

### D1. A run leaves held rows out before it starts

The run selects the rows it may send, leaving out those behind a rejected write, and still counts them as not applied. Rows behind a write refused during the run are skipped as today. Unreferenced blobs are deleted once at the end of a run, and only if it sent or dropped a write with a shared blob.

*Alternative: move held rows to a table of their own.* A migration and a second place to look, for what a filter does.

### D2. Combining takes the batch path

`combine` gets the same `drain` choice as `publishBatch`, and `BatchSaveRunner` runs all its groups inside one read of the privacy zones and training, without draining. The pacer sends the writes, as it does for single activities. Combining from an activity's page keeps draining at once.

A group combined into an activity already logged reads that activity from the PDS, so it still needs its queued writes sent first. It drains only when that activity has some queued.

*Alternative: draft every group in one pass over the archive.* It would hold drafts in memory until each group is complete, to save re-reading that costs little once exact copies are left out.

### D3. Combine for all skips exact copies

`withShownAction` leaves an exact copy's action as it is when the action is Combine. Ignore and Import anyway for all still apply to them, and the choice on a single row stays.

*Alternative: take Combine away from exact copies.* It contradicts `feed/import-duplicates`, and two files can match on start, length, distance and device while holding different sensor data.

### D4. Find the timer before removing it

The first task traces which `setTimeout` a save waits on in a hidden tab, by recording the callers. The fix then depends on the owner: replace our own timed wait with a signal, or run the wait where the browser doesn't slow it. If it belongs to a library and can't be avoided, the choice goes back to the user.

### D5. The FIT type comes from the header message

A FIT file's first message (`file_id`) names its type. Files of any other type are skipped as "not an activity" without a full decode. A file whose first message can't be read takes the full path, so nothing importable is lost.

`BatchReader` counts every archive member it has passed and emits progress for skipped ones too, at most a few times a second.

**What the trace showed.** With every `setTimeout` on the page recorded, a save with its tab hidden waited on none, also with Chrome's once-a-minute limit set to start after 10 seconds. The only timer that fired late was the week summary's debounce of the queue, which no save waits for. The slowdown is spread evenly: Chrome gives a hidden tab less processor time. The same calculation in a worker took 2.8 times as long hidden as shown (770 to 800 ms against 280), a message to the worker and back about 6 to 8 times as long, and the page's own thread about the same. No page can change that, so what's left to do is less work, and fewer trips to the database worker, for each activity.

### D6. The live query for one kind of operation gets an index

`OutboxDao.operations` runs again after every change to the queue, once per observer. Without an index on the operation it reads every row the account has queued, blobs' overflow pages included, so each activity costs more the longer the queue is. An index on `(did, operation)` finds the rows, in id order, without reading the others. Migration 21 → 22 adds it.

*Alternative: watch the queue less often.* The overlays it feeds would lag behind what the athlete just did.

## Measurements

Optimized web build, local stack, one machine. Each set is 20 Garmin activities of 100 to 500 KB among 600 other files; a pair is one of them and a second recording whose distance differs, so it isn't an exact copy. Seconds from one activity or pair saved to the next.

| | First five, average | Last five, average | Database statements each |
|---|---|---|---|
| Before: 20 single activities | 0.28 (the first left out) | 0.33 | 108 |
| Before: 20 combined pairs | 4.5 | 4.9 | 636 |
| Before: pairs, tab hidden | 7.8 | 9.3 | 637 |
| After: 20 single activities | 0.27 (the first left out) | 0.31 | 111 |
| After: 20 combined pairs | 0.78 (the first left out) | 0.95 | 327 |
| After: pairs, tab hidden | 3.3 | 3.4 | 328 |

Hidden, a pair still takes about four times as long as shown: 51 of 61 seconds went on waiting for the database worker, whose every statement took about four times as long. The plan first asked for a hidden pace within a quarter of the shown one; the requirement now asks only that the save goes on without waiting on timers.

**The full Garmin export**, on the web into a new account with Combine for all: about 100 s to read 266 MB (1,374 activities, 65,397 other files), and 6 min 10 s to save 1,086 activities, 288 exact copies left out. Each took 0.29 s among the first hundred and 0.40 s around the thousandth. Part of that drift was `OutboxDao.operations`, a live query that runs again after every change to the queue and had no index on the operation: with the queue still long it took 23 ms to find no rows, against 1 to 3 ms in the runs of 20.

**With the index (D6)** that query takes 2 to 3 ms throughout, and the same import saved in 6 min 0 s: 0.29 s each among the first hundred and 0.39 s around the thousandth. What's left isn't the queue. The 20 single activities of the runs above, saved behind a queue of about 740 activities, took 0.32 s each against 0.30 s behind an empty one. The save goes in date order, so the rest of the drift comes with the later files, whose streams are two to three times as big as the first ones'; size alone doesn't account for all of it.

The uploads finished within 20 minutes of the save. The PDS then held 1,088 activity records, the 1,086 and the two pairs' combined ones, with 1,087 streams records and every blob they name; the one activity without streams comes from a file with no recorded points.

## Risks / Trade-offs

- **[Queued but unsent members when the combined activity is built]** → The build already uses the drafts' own data. A test combines with the network down.
- **[Settings change during a save]** → Same as for single activities today: the save uses what it read at its start, and a zone change trims published activities afterwards.
- **[Privacy zones can't be read]** → Unchanged: `withReadOnce` keeps the existing marking of activities to trim again.
- **[The hidden-tab cause is in a library]** → D4 stops and asks. The other decisions stand without it.
- **[Times vary between machines]** → The tasks compare runs on the same machine and look at growth, not only totals.

## Migration Plan

Client only. A save started before the update resumes under the new code, since its stored plan doesn't change.
