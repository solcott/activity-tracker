# Proposal

## Why

Importing a full Garmin export (about 66,000 files, 1,086 distinct activities) on the web took nearly six hours. Reading isn't the cause: saving is, and it slows down as the import goes on. A profile of the optimized web build shows where the time goes.

| 20 activities, optimized web build | Time each |
|---|---|
| Saved on their own | about 0.55 s |
| Combined in pairs | 2.5 s, rising to about 4 s by the sixteenth pair |
| Combined in pairs (another run), tab visible | about 4.6 s |
| The same run once the tab was hidden | 18 to 27 s |

## What Changes

- **Refused writes stop slowing the rest.** Each upload pass now goes through every held write and cleans up the database after most of them. It will skip them.
- **Combine for all leaves exact copies out.** They keep their own choice, Ignore unless the athlete changed it. In this export the 288 exact copies became 864 records where 288 would do. Combine can still be chosen for one exact copy.
- **Combined activities are saved the way single ones are**: the athlete's settings are read once per save, and uploading is left to the background queue instead of being waited for after each group.
- **A save goes on in a hidden browser tab**, though slower than with the tab shown: browsers slow a hidden tab's workers, which no page can change.
- **A long import keeps its pace**: one more index on the queue, so a check made after each queued write no longer scans it.
- **Reading shows that it is moving**: files that aren't activities count in the progress too, and a FIT file of another kind is skipped from its header instead of being decoded in full.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `feed/batch-import`: what Combine for all does with exact copies, what the reading progress counts, and a save's pace in a hidden tab and over a long import.
- `data/outbox`: held writes don't slow the ones that can be sent.

## Impact

- **Client:** `OutboxProcessor`, `ActivityManager.combine`, `BatchSaveRunner`, `BatchSelection`, `BatchReader` and the FIT decoders, shared by every platform. The iOS app gets the same through the shared presenters.
- **Nothing else:** no lexicon, AppView, permission or dependency changes, and no new screen. The client database gains an index (version 22), added when the app is next opened.
- **Depends on** `accept-uploaded-track-type`, which removes most of the held writes. This change makes the remaining ones cheap, whatever refused them.

## Later work (not in this change)

- Decoding files in a web worker: reading took 1.6 s for 620 files, so it isn't worth its complexity.
- Holding a nested archive open across combine groups: re-reading it cost about 3 minutes of the whole import, nearly all of it for exact copies that will no longer be combined.
- Uploading several activities at once.
