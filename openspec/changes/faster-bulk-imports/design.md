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

## Risks / Trade-offs

- **[Queued but unsent members when the combined activity is built]** → The build already uses the drafts' own data. A test combines with the network down.
- **[Settings change during a save]** → Same as for single activities today: the save uses what it read at its start, and a zone change trims published activities afterwards.
- **[Privacy zones can't be read]** → Unchanged: `withReadOnce` keeps the existing marking of activities to trim again.
- **[The hidden-tab cause is in a library]** → D4 stops and asks. The other decisions stand without it.
- **[Times vary between machines]** → The tasks compare runs on the same machine and look at growth, not only totals.

## Migration Plan

Client only. A save started before the update resumes under the new code, since its stored plan doesn't change.
