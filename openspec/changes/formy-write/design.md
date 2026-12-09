# Design

## Context

See proposal.md for why. Everything a write touches already flows through `ActivityManager` and the outbox. `ActivityLayout.split` turns an activity into its record at its own tier, with every narrower category removed (a hidden start becomes the start of the local day, and a hidden map drops the polyline), plus details and streams in narrower tiers. Outbox operations re-read the PDS on every attempt and are idempotent `putRecord`s. Rkeys are minted by the client before queueing (`data/record-keys`). `formy-read` (archived) provides the generated `FormyActivityRecord`, `FormyValues` (decimal strings, the altitude encoding), `FormySports.toFormy`, `FormyRecords.sanitize` and `FormyMatch` over `FormyWorkout`s, all in `core/lexicon/formy`. Its AppView already indexes every `space.for-my.activity` and hides one whenever our `feed.activity` exists at the same rkey in any tier, so the records this change writes are never shown twice there.

Upstream rules this has to honour: lower rkey wins, and only the `createdWith` app edits a core record. A sidecar is an app's own collection at the same rkey. Deleting deletes the core record whoever wrote it. Never publish untrimmed files or `sources[].id` without opt-in. Day precision means `T12:00:00.000Z` with no offset. A polyline has at most 1000 points, simplified.

## Goals / Non-Goals

**Goals:**
- The for-my record is a pure function of the activity's public layout, so it can never hold more than the public `feed.activity` does.
- Every write path that changes the Public record keeps the for-my record in step through the outbox, and narrowing never leaves a public copy behind.

**Non-Goals:**
- Writing a `subject` strong ref into `feed.activity`. The same rkey already satisfies matcher rule 1. Add it later if upstream readers need it.
- Laps, photos and dive data in the for-my record. Our record has no lap structure that maps cleanly, and photos belong to our sidecar.
- Re-keying an existing activity to an older for-my rkey (lower rkey wins). That would break the activity's URI, likes, comments and efforts.
- Writing for-my records for non-public tiers. Upstream has no Spaces story yet.

## Decisions

**1. Projection from the public layout, not the full record.** `FormyProjection.of(layout.record, categories, source)` (in `:core-data-activity`, beside `ActivityLayout`, since it simplifies with `core/location`'s `TrackMath.simplify`) runs only when `layout.activity == PUBLIC` and reads only `layout.record`. Categories decide day precision and metrics, because `layout.record` already has the narrower fields removed. A hidden start's local-midnight `startedAt` becomes noon UTC on that local date. Units: metres become decimal strings, mm/s becomes m/s with three decimals, and pool cm becomes m. The polyline is decoded, simplified with `TrackMath.simplify` (Ramer–Douglas–Peucker), its tolerance doubling until at most 1000 points remain, and re-encoded. Altitude is sampled from the public-tier streams at the kept points, so it follows the Map category, as the route does. *Alternative:* project from the full record and filter. Rejected because it duplicates the category rules and risks a leak whenever a category is added.

**2. A `syncFormy` operation after each change, held by the activity.** Most activity writes are plain `put`/`delete` outbox rows (`ActivityManager.edit`'s `queueRewrite`, `ActivityRepository.queue`, combines, `delete`); only visibility changes are one operation (`moveActivity`). So every path that can change what rkey R should hold queues a `syncFormy` operation for R after its own rows (publish, edit, trim, combine and split for every rkey they touch, the route sweep's rewrites, gear and category changes). Its hold key is the activity's (`OutboxHold`, with `space.for-my.activity` joining the activity's rkey group), so it runs after them and a refused activity write holds it back. On each attempt it reads the setting and the activity from every place (`ActivityPlaces.read`, straight from the PDS, so it sees the writes queued before it), decides whether R should hold our record and with what content (decision 1), re-reads `space.for-my.activity/R`, and puts or deletes it, skipping one whose `createdWith.clientId` isn't ours. Queuing one per rkey per change is idempotent, so a duplicate just finds nothing to do. *Alternative:* fold the for-my write into each plain row. Rejected: a plain row carries a finished record, while the for-my record depends on the whole layout, which a later row may still change. *Alternative:* one operation for every change. Rejected because it rewrites `ActivityManager` wholesale for little gain: narrowing, the one case where order matters for privacy, is already one operation (decision 3).

**3. Narrowing deletes first, inside `moveActivity`.** For a move from Public to a narrower tier, `ActivityMoves` deletes our for-my record before its write-new-place, then remove-old-place sequence, in the same operation, so no attempt leaves a public copy of an activity being narrowed. A widening to Public leaves the write to the `syncFormy` queued after the move. The activity is never stored in more places publicly than the athlete intends, even mid-failure. That matches the "copies already published can't be recalled" warning `feed/activity-visibility` already shows.

**4. Setting record `app.activitytracker.actor.sharePrefs` (key `self`, in the `self` space)** with `formy: boolean`. It's a new record rather than a field on `activityDefaults`, because it isn't a default for new activities: changing it acts on past ones. The generic name leaves room for future interop targets. Reading it is a cached session flow, like the activity defaults.

**5. Turning on and off is one resumable outbox operation (`formyBackfill`, `formyWithdraw`).** It pages through the athlete's own Public activities (newest first) or their for-my records, writing or deleting in batches with a cursor kept in the payload. If the setting flips again, it cancels the pending opposite operation.

**6. Pre-save dedup reuses the minted-rkey seam.** Before the first enqueue of a new activity (record, manual, import, batch import), the client lists `space.for-my.activity` in the athlete's repo, newest first. It stops one day before the earliest start, the upstream catch-up rule. It runs `FormyMatch` against the draft's projection, which is computed even when the setting is off, and checks twice, as upstream asks (at the start and just before the enqueue). On a unique match with a foreign `createdWith` and no `feed.activity` at that rkey, the draft takes that rkey. A batch import does one listing for the whole span. If the listing fails, the save goes ahead with a fresh rkey. *Why also with the setting off:* the shared rkey is harmless, and it lets `formy-read` and `formy-adopt` see the two as one workout without any re-keying later.

**7. Source hash.** `originalFileSha256` is computed at import from the original file's bytes (decision 10) and kept as a new optional `sha256` on the activity's `feed.activitySource` record, which lives in `self`, so `syncFormy` on any device can read it without fetching the file. Activities imported before this ships have none, and their for-my records carry no source. Activities recorded in the app or entered by hand write `sources` only as `manual` for hand-entered ones, and no source for GPS recordings.

**8. Link template.** The AppView's `/oauth/client-metadata.json` route adds `"space.for-my.activity_url_template": "<public URL>/profile/{did}/activity/{rkey}"`, the path `AppLinkRoutes` already resolves to `ActivityDetailScreen`. It is on the `client_id`'s own origin, which formy-read's own fetcher (and so, presumably, other readers) requires.

**9. The new record needs a grant.** `actor.sharePrefs` joins the athlete space declaration's `collections` and a `GrantStatus` feature (`PrivateActivities`, with the activity defaults). A session signed in before it shipped can't write it: the existing grant check names the feature and offers to sign in again, and the setting stays off until then. *Alternative:* a field on `actor.activityDefaults`, which needs no new grant. Rejected (decision 4): it acts on past activities, not new ones.

**10. Hashing.** `originalFileSha256` uses the `sha256` `core/atproto` already has (cryptography-kotlin), hex-encoded as the lexicon asks: no new library.

**11. As built.** Five choices the implementation made where the plan was open or turned out otherwise:
- *Altitude from the athlete's own track.* The Public streams record holds no position per sample, so altitude is read from the `self` track at the point nearest each kept route point. It is written only when the Map category is Public, so it reveals nothing the route doesn't.
- *Known-off skips queueing.* `FormyMirror.sharing` holds the setting as this session last read or saved it, loaded at session start (`SessionRunner`). While it's known off, no change queues `syncFormy`: turning it off withdrew every record of ours, and turning it on backfills them all. While it's unknown (before the first read), syncs are queued and decide from the stored setting when sent.
- *One bulk operation, not two (replacing decision 5).* `formyBulk` carries only the athlete's choice and, on each attempt, lists the for-my records and the Public activities and writes or deletes what differs, in `applyWrites` batches. Reading what's stored stands in for a cursor: an interrupted run resumes by finding less to do. Queuing one drops an unsent one of either direction.
- *The other app named by host.* The delete confirmation names another app by its client id's host (`treeline.world`), read from the for-my record at the activity's rkey when the page opens, rather than fetching the app's client metadata for its name, which would need the AppView's guarded fetcher.
- *Dedup checked once, when the rkey is chosen.* A single save looks up and re-checks the candidate rkey (another app's record still there, no activity of ours in the repo or any tier) just before it's queued. A batch does both when its plan is made, since the plan fixes its rkeys for resuming, and items in combine groups, zone-less files and items kept from a failed run keep theirs. The listing and each check have a 3 s budget (`FormyMirror.LOOKUP_TIMEOUT`); past it the save goes ahead with fresh rkeys.

## Risks / Trade-offs

- [A leak if a new detail category isn't handled] → The projection reads only `layout.record`. A test runs every `DetailCategory` at each narrower tier and asserts its fields are absent.
- [Upstream schema changes after we've written records] → Additive changes need nothing. A breaking v2 needs a rewrite pass, which can reuse `formyBackfill`.
- [Deleting another app's record surprises an athlete] → The confirmation names it (spec). It's also the upstream convention.
- [A false-positive match takes a wrong rkey] → Only a unique two-way match counts. The worst case is that a different workout shares an rkey with another app's record, and it's never edited. Matcher tests use the upstream examples (an 8-hour hike containing a summit push, a ski day with movingTime only).
- [Backfill writes thousands of records] → Batched `applyWrites` with backoff, the same budget as batch import.

## Migration Plan

Ship with the setting off, so nothing changes for existing athletes. Rolling back the client leaves for-my records that are no longer updated. A later build's `formyWithdraw` or backfill reconciles them.
