# Design

## Context

See proposal.md for why. `formy-read` indexes shared records into `formy_activities` and leaves out any whose (did, rkey) also has a row in `activities`. `formy-write` lets a new activity take another app's rkey on a unique match, and never edits a for-my record another app wrote. The import pipeline (`feed/batch-import`, `feed/import-duplicates`, `feed/activity-source-file`) already turns files into drafts, finds duplicates and stores the original file. Outbox rkeys are chosen by the client before queueing.

## Goals / Non-Goals

**Goals:**
- Bringing something in reuses the import preview and batch import, not a new editor.
- The athlete's choice of rkey matches the other app's, so both apps and the matcher see one workout.

**Non-Goals:**
- Bringing in other athletes' shared activities, for example to log a group ride.
- Two-way sync of edits. Once brought in, our activity and the other app's record evolve separately, and only a delete propagates.
- Reading other apps' sidecars, such as Treeline's photos.

## Decisions

**1. Draft from the shared record.** `FormyDraft.from(record, blob?)`: when `sources[].file` is present, fetch the blob from the athlete's PDS (it's public), run it through `ActivityFileReader`, then lay the record's title and description over it. The blob becomes the activity's source as in `feed/activity-source-file`. Otherwise build a summary-only draft. Distance, times, elevation and speeds come from the decimal strings, the route from the polyline, sport from the `formy-read` mapping table, and a day-precision start becomes our hidden-start shape (local midnight, Start time category at Only me). The draft carries `rkey = K`, the seam `formy-write` added for dedup.

**2. Bring in all is a batch import source.** Add a "shared activities" source to batch import that yields one draft per shared record not yet brought in. It reuses the batch's duplicate search, per-item choices, progress and retry. Shared records that repeat each other (two other apps, one workout) come out of the batch's own in-batch check.

**3. The public-copy notice comes from the AppView.** The owner's `activityView.viewer.sharedCore` holds `{name, public: true}` when `formy_activities` has a row at the same (did, rkey) whose `createdWith` isn't our client. The pickers already read the activity view, so this needs no extra PDS read on open. Offline, the notice falls back to the last view the device cached.

**4. Delete following: AppView tombstones, client confirms.** When the indexer sees a delete of a foreign for-my record whose (did, rkey) has a row in `activities`, it writes `formy_core_deletes(did, rkey, seen_at)`. `feed.getSharedCoreDeletes` (service auth, `iss == did` only) lists them. At session start, `SessionRunner` calls it. For each entry, the client does `com.atproto.repo.getRecord` on `space.for-my.activity/K` and queues the normal delete only on a `RecordNotFound` answer. It then clears the entry by noticing that our activity is gone, which the indexer handles. If the record reappears (the other app re-created it), the indexer drops the tombstone. *Alternative:* the client scans its own activities' rkeys against the PDS. Rejected because it costs one read per activity per session and misses deletes made while signed in on another device. *Alternative:* ask the athlete. Rejected because the upstream convention treats a delete as intent everywhere. The trade-off is in Risks.

**5. "Not yet brought in" means no `activities` row at that (did, rkey).** It's the same test as `formy-read`'s suppression, so the shared list and the Bring in all list never disagree.

## Risks / Trade-offs

- [A buggy other app deletes records, and our activities with likes and efforts disappear] → The client confirms with the PDS, so a missed Jetstream event or a lying index can't trigger a delete. A real delete in the athlete's repo is their intent under the convention. Tracked in the open question below.
- [The attached file is large or malformed] → The same 10 MB limit and reader errors as import. On failure, the preview falls back to summary-only with a note.
- [The athlete narrows a brought-in activity and believes it's private] → The notice (Decision 3), plus the existing "copies already published can't be recalled" warning.

## Open Questions

- Should following deletes be a setting, on by default? It can be added later without changing the deletion mechanism.
