# Design

## Context

See proposal.md for why. The state this design builds on:

- **The outbox is a flat list of record writes.** `OutboxEntity` rows (`operation` put or delete, `collection`, `rkey`, `space`, `recordJson`, inline or shared blob, `bulk`, `rejectedAt`) are drained by `OutboxProcessor.run` under `OutboxPacing`, in `sendOrder`. "Same record" is the `rkey` alone: a rejected row holds every later row with its rkey, and cancelling and the upload log are per rkey too. There is no multi-row concept, and no write is conditional.
- **Direct writers** go through `writeOwn`/`deleteOwn` (`activity/Places.kt`), `writeSelfRecord` (`activity/SelfRecords.kt`) and `AthleteSpaces`. The visibility move is `ActivityManager.setVisibility` → `drainBeforeMoving` → `ActivityPlaces.read` → `ActivityZonesStore.move` → `ActivityPlaces.save`. That save runs two phases: phase 1 writes each place's union of old and new shares, narrowest first; phase 2 writes the target shares, widest first, and prunes. Every step is idempotent, and re-running the whole save from a fresh read finishes an interrupted one. `repairOnce` relies on exactly that.
- **Spaces `putRecord` has no `swapRecord`** in the alpha we speak (`com.atproto.space.putRecord`: space, repo, collection, rkey, validate, record). The repo's `com.atproto.repo.putRecord` does, but our lexicon mirror leaves it out.
- **Two specs require an immediate save** and stay out of scope: privacy zones and the grouping choice.

## Goals / Non-Goals

**Goals:**
- One journal for every athlete write, so ordering, retry, pacing, rejection, background drain and the upload queue apply to all of them.
- A change that takes several writes either finishes on the device that started it, without the athlete acting, or is listed as refused with Retry and Discard.
- Saves from two devices to the same singleton keep both devices' changes to different fields.
- A test or lint that fails when new code writes to the PDS outside the outbox.

**Non-Goals:**
- Resuming another device's unfinished operation. The journal is per device. The repair sweeps on any device still narrow a record left in two places.
- Cross-device locking or real compare-and-swap in spaces. We merge by field and accept last-writer-wins for the same field.
- Changing what the AppView stores or serves.

## Decisions

### 1. Operations are intents re-planned on every attempt, not frozen step lists

An operation row holds a `kind` and a JSON `payload`: what the athlete wants, such as "activity 3kx… and its recordings at Followers with these category tiers", or "profile: these fields changed from base CID bafy…". Its executor reads the current PDS state, plans the remaining writes, and makes them, on every attempt. Each executor must be idempotent from any starting state: running it again after a crash at any point gives the same end state.

The existing single writes become the trivial kinds `put` and `delete`, whose plan is the one write. `MoveActivity` reuses `ActivityPlaces.read` + `save` unchanged, which already has this property. `SaveProfile` and `SaveSelfRecord` are new executors. Approving the current followers when approval is turned on stays a step of `SaveProfile`'s executor rather than an operation of its own: it must finish before the profile record gets the approve policy, and two rows under different hold keys would not keep that order.

*Alternative: freeze the step list at enqueue.* A step list planned from the state read when the athlete pressed Save goes wrong if anything changes before it runs: another device's edit, or an earlier queued write to the same activity. It would also need its own resume pointer. Re-planning makes "resume" the same as "run again", which is what `repairOnce` already proves for moves, and it removes `drainBeforeMoving`, since ordering now guarantees the activity's earlier writes run first.

*Alternative: keep moves direct and just retry them.* That leaves no journal across a process death, which is the gap this change exists to close.

### 2. Schema: an `operation` table, with the old rows as one-step operations

The `outbox` table keeps its columns for the `put`/`delete` kinds, its `operation` column names an operation's kind, and it gains `payload` (nullable), `holdKey` and `label`. One table, rather than a parent table and step rows, because each operation is a single journal entry under Decision 1. Blob bytes stay in `OutboxBlobEntity`: a `MoveActivity` re-uploads streams the way `writeStreams` does now, and a `SaveProfile` with a new avatar references a shared blob row so the bytes survive a restart.

A Room migration fills `holdKey` for existing rows: the rkey for an activity's records, the collection and rkey for any other. No existing queued work changes meaning.

### 3. Holding is by record, not by rkey

Today `rkey` alone groups writes. That is wrong once singletons are queued: `actor.profile/self`, `actor.activityDefaults/self` and `actor.segmentPrefs/self` share the rkey `self`, so one refused setting would hold back every other. `holdKey` is:
- the activity's rkey for an activity and everything that shares it (details, streams, track, source, devices, zones, segment track), which is today's behaviour;
- the collection and rkey for any other record.

A `MoveActivity` holds the activity's key, and so does a profile operation for `actor.profile` with each tier's `actor.privateDetails`. Cancelling, the upload log and `sendOrder` use `holdKey`.

### 4. Conflicts: swap on the repo, merge by field everywhere

- **`actor.profile`** is written with `swapRecord` set to the CID the editor loaded, which is carried in the payload. On `InvalidSwap`, the executor re-reads the record, applies only the fields this save changed onto the current record (a three-way merge: base, theirs, mine), and writes again with the new CID. `InvalidSwap` is a new failure class, "conflict": it re-plans at once, up to 3 times, then fails as transient.
- **Space singletons** (`actor.privateDetails` per tier, `actor.activityDefaults`, `actor.segmentPrefs`, `actor.clubPrefs`, `actor.leaderboardBrackets`, `gear.autoAssign`) carry only the changed fields. The executor reads the record just before writing and writes it with those fields replaced. The race window shrinks from the length of an edit to one round trip; it isn't closed, and two devices changing the same field means the last write wins.
- **`gear.autoAssign` and `gear.collection`** carry the change itself instead of fields: which item takes which sports (or a link edit), or which collection is saved, deleted, or which collections an item belongs to. The executor applies it to the record as stored when sent. A changed field there is a whole list (`sports`, `items`), so replacing the field would drop another device's entries in it; re-applying the change keeps them, and applying it twice changes nothing. While the records can't be read (offline), the last read this session stands in for showing queued changes.
- `UnitsRepository` stops writing the whole profile: units become a changed field of a `SaveProfile`.

*Alternative: emulate CAS in spaces with a revision field and re-read after write.* That needs a lexicon field on every singleton and still can't stop a concurrent write, only detect it afterwards. Not worth it while Spaces is alpha. Revisit if `space.putRecord` gains `swapRecord`.

### 5. Optimistic state comes from pending operations

Screens show the athlete's change at once from the pending operations of their kind, layered over what the repository last read. This generalises the pattern `LocalLikes` and the local block and mute overlays already use. Each repository that gains an operation kind exposes its overlay: activity visibility in the feed cache and `feed.rewrites`, profile fields, settings values, the follow state and gear items. While a visibility change, profile save or settings change is unsent, the athlete's own view marks it as waiting to upload (spec deltas), so a narrowing that hasn't reached the PDS isn't mistaken for done.

### 6. Rejection, Retry and Discard for operations

A refusal (a client error other than the transient classes and `InvalidSwap`) marks the operation rejected and holds its `holdKey`, as rows are held today. Retry runs it again, re-planning from current state. Discard deletes it and every row it holds. The screen then shows what the PDS holds.

For a move that was partly applied, the PDS may hold the activity in two places. That is safe, because phase 1 only ever adds a narrower copy before anything is removed, and `repairOnce` narrows such a record in a later session. Discard never widens anything that was narrowed.

### 7. Repairs queue operations

`repairOnce` and `ActivityZonesStore.sweepOnce` queue `MoveActivity` (or `put`/`delete`) operations instead of writing directly, and skip any `holdKey` with a pending operation. `RouteTrimmer` and `SegmentTrackSweeper` already queue through the outbox. `RouteTrimmer`'s `actor.routeTrim` marker write stays direct: it is the sweep's own bookkeeping, written only once the outbox is empty, not an athlete change.

### 8. A lint keeps it that way

A detekt rule in `:detekt-rules`, `NoDirectPdsWrites`, flags calls to `putRecord`, `deleteRecord`, `createRecord`, `applyWrites`, `uploadBlob` and the spaces put and delete in `core/data`. It allows them only in the outbox executors and an explicit allowlist: privacy zones, the grouping choice, club-account writes, the club host, `LeaveJob`, `ProfileSetup`, the `RouteTrimmer` marker and `AthleteSpaces.ensure`. The allowlist is the rule's own configuration in `config/detekt/detekt.yml`, so adding an exception is a visible diff.

As built, the executors include the helpers they write through (`writeOwn`, `deleteOwn` and `writeSelfRecord`, which the rule flags too, so a wrapper can't hide a write; `ActivityPlaces`, `ActivityZonesStore` and `AthleteSpaces`, whose writes only operations call), and the allowlist adds photo uploads (`ActivityPhotos`, `GearRepository.upload`), which this change leaves as they were: uploaded before their record is queued.

## Risks / Trade-offs

- **[Turning off a consent setting offline, such as segment matching or Hide from leaderboards, takes effect only once sent]** → The settings row shows it as waiting to upload until it is sent, and the outbox sends the athlete's own writes before any import's. These aren't the specified immediate saves (zones and the grouping choice), but if real athletes rely on them taking effect at once, they can join the allowlist without changing the rest of the design.
- **[An activity from before categories, narrowed offline, can't be asked about its core charts]** → Before the first save that would widen its core charts, Edit asks, which needs the PDS to say where they are. Offline it doesn't ask: the move is queued with `widenCoreCharts = false` and leaves charts it would widen where they are. Nothing is ever wider than chosen, and the athlete can widen them by editing again online.
- **[A device that never comes back leaves its operation unfinished]** → For moves, other devices' `repairOnce` narrows the record. For a profile or settings save, the change is lost, as an unsent like is today. This is accepted, since the journal is per device.
- **[Re-planning reads the PDS on every attempt]** → A move reads at most 12 lists (3 collections × 4 places), as `setVisibility` does today. Settings read one record. Backoff and pacing are unchanged.
- **[Large bulk approval (turning on approval with thousands of followers)]** → `SaveProfile`'s executor plans chunks of 200 `applyWrites`, as today, before writing the policy; a refused chunk holds the whole save, so the policy stays open. It is idempotent because an approval's rkey is the follower's DID, so a re-run rewrites the same records.
- **[Room migration on devices with queued work]** → The migration only adds columns with defaults derived from existing ones. `OutboxDaoTest` gains a migration test from the current schema.
- **[Specs that promised an on-page failure now list it in the upload queue]** → The athlete sees the change at once and, rarely, a refused item later. Local failures (validation, missing `space:` scope, a PDS without Spaces) are still caught before anything is queued and shown on the form.

## Migration Plan

1. Ship the schema migration, `holdKey` holding and the operation kinds, with `put`/`delete` behaving exactly as today. The existing outbox tests must pass unchanged.
2. Move writers over one area at a time: visibility (with zones moves and repairs), profile and units, follows and approvals, gear, invites, settings records. Each area deletes its direct path in the same commit.
3. Turn on `NoDirectPdsWrites` once the last area has moved.

Pre-launch, there's no rollback beyond reverting the change. The migration is additive, so an app downgrade within development drops only the new columns' meaning.

## Open Questions

None open. Settled while planning: `MoveActivity` holds a combined activity's members' keys as well as the primary's, since today's `setVisibility` moves them together. Narrowing that later wouldn't change the specs.
