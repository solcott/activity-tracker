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

**2. Bring in all is a batch import source.** Add a "shared activities" source to batch import that yields one draft per shared record not yet brought in. It reuses the batch's duplicate search, per-item choices, progress and retry. Shared records that repeat each other (two other apps, one workout) come out of the batch's own in-batch check. Batch save today plans items as file references and re-reads each file when it saves, so a shared item is a new kind of planned item: the record's AT-URI and CID, re-read from the athlete's PDS (record, then its blob when it has one) when the runner reaches it, and `UploadSource` gains a `Shared` variant for the upload queue's label.

**3. The public-copy notice comes from the AppView.** The owner's `activityView.viewer.sharedCore` holds `{name, public: true}` when `formy_activities` has a row at the same (did, rkey) whose client id is set and isn't one of ours (Decision 6). The pickers already read the activity view, so this needs no extra PDS read on open. Offline, the notice falls back to the last view the device cached.

**4. Delete following: AppView tombstones, client confirms.** It runs while the athlete's setting is on: `followDeletes` in `actor.sharePrefs`, on when absent, as a switch in Activity defaults' Other apps card. When the indexer sees a delete of a foreign for-my record whose (did, rkey) has a row in `activities`, it writes `formy_core_deletes(did, rkey, seen_at)`. `feed.getSharedCoreDeletes` (service auth, `iss == did` only) lists them. At session start, `SessionRunner` calls it. For each entry, the client does `com.atproto.repo.getRecord` on `space.for-my.activity/K` and queues the normal delete only on a `RecordNotFound` answer. It then clears the entry by noticing that our activity is gone, which the indexer handles. If the record reappears (the other app re-created it), the indexer drops the tombstone. *Alternative:* the client scans its own activities' rkeys against the PDS. Rejected because it costs one read per activity per session and misses deletes made while signed in on another device. *Alternative:* ask the athlete. Rejected because the upstream convention treats a delete as intent everywhere. The trade-off is in Risks.

**5. "Not yet brought in" means no activity of ours at that rkey, and Bring in all lists from the PDS.** The AppView's shared list also hides records `FormyMatch` paired with one of ours, so it can't feed Bring in all: the athlete would never see the matched ones flagged. Bring in all lists the athlete's `space.for-my.activity` records from their repo (public, paged newest first), keeps the ones another app wrote, and drops rkeys that hold a `feed.activity` of theirs, read once from the repo and each tier space. The batch's duplicate checks then flag the matched ones. Whether to offer it: the own activity list offers it when a loaded page holds a shared activity; Settings asks the PDS for one page when Activity defaults opens.

**6. "Ours" on the AppView is a configured set, and an unknown writer is never followed.** The AppView counts a for-my record as ours when its client id is in `APPVIEW_OWN_CLIENT_IDS`, which defaults to its own hosted client metadata URL plus the native apps' client id. A record with no `createdWith` names no writer: it gets no public-copy notice and no tombstone, so a mirror record of ours written without a client id (localhost mode) can never make the client delete the activity behind it.

**7. Tombstones only on real deletes, and they expire.** Only a Jetstream or reindex delete of the record writes one, never a record that stops decoding or a profile that goes. A tombstone goes when the record is upserted again, when the activity at its rkey goes (`Indexer` deletes, `dropSpace`, `deleteActor`, and the table joins `ACCOUNT_ROWS`), or after 30 days. Deleting an activity here also deletes the other app's record (`feed/formy-mirror`), so a tombstone can briefly name an activity that's already going: the client's delete is then a no-op.

**8. A summary-only draft has a route and no track.** The polyline gives the record's route and map. With no sample times there's no stream, track, GPX or segment track, so a summary-only activity isn't matched to segments and can't be trimmed. A day-precision start becomes local midnight in the record's `utcOffsetMinutes`, else the device's zone, with Start time at Only me.

**9. The attached file is capped before it is read.** The blob is fetched with a 50 MB cap (the lexicon's limit). Over that, or on a reader error, the preview falls back to the summary with a note. The 10 MB rule still decides only whether the original is kept as the source.

**10. Bring in checks the rkey is still free.** Just before queueing, the save re-reads the rkey as `FormyMirror.stillFree` does, so a second device or a stale page can't write over an activity already brought in. After the save, the shared URI is hidden from cached lists until the AppView indexes ours.

**11. The owner's own shared page has no owner tools.** Today a shared activity's page treats its author as owner and offers Edit, Delete, Trim and the rest, and Delete would remove the other app's record. The page builds no `manage` for a shared activity, and its menu holds only Open in the other app.

## UI direction

Operate mode, inside the established world (DESIGN.md "The Trailhead Board"); nothing new in the design system.
- **Bring into the app.** On the owner's shared page, the From card says where the workout came from and that it's read-only here ("Bring it in to choose who sees it, add gear and match segments"), with one filled **Bring into the app** under it and Open in the other app as a text action. Other viewers see the card as today. It opens the import preview (the activity form), with a From card above the form naming the app, and the summary-only note there when there's no file.
- **Bring in all.** On the athlete's own activity list, a tonal info banner leads the list ("12 workouts from other apps aren't in the app yet") with one text button, Bring in. In Settings, a row in Activity defaults' Other apps card, under the share switch, opens the same batch import. The batch import is the existing one: duplicates lead as decision cards, and the main action counts what it will save.
- **Public copy.** In Edit's Who sees it card and under every visibility and category picker's choices, one ink line: "Kimbia keeps this workout public, whatever you choose here." It's never in the error colour and takes no action; More explains that another app wrote it and only that app can remove it.
- **Following deletes.** A switch row in the Other apps card, "Delete here when deleted in another app", with its one-line explanation and More, on by default.
- Each piece gets `:app-fixtures` samples, Android screenshots and iOS snapshots in light and dark.

## Risks / Trade-offs

- [A buggy other app deletes records, and our activities with likes and efforts disappear] → The client confirms with the PDS, so a missed Jetstream event or a lying index can't trigger a delete. A real delete in the athlete's repo is their intent under the convention. Tracked in the open question below.
- [The attached file is large or malformed] → The same 10 MB limit and reader errors as import. On failure, the preview falls back to summary-only with a note.
- [The athlete narrows a brought-in activity and believes it's private] → The notice (Decision 3), plus the existing "copies already published can't be recalled" warning.

## Open Questions

None. Following deletes is a setting, on by default (Decision 4).
