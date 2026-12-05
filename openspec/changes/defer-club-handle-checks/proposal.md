# Proposal

## Why

Architecture review item P1-7 says Jetstream ingestion is serial and makes network calls inline, so one slow identity lookup holds up indexing for everyone. For athletes this is already fixed: since 7f588bee a new account's `actors` row is written as `handle.invalid`, due now, and `HandleSweep` verifies it in the background. One inline lookup is left. When Jetstream carries an `org.atgrp.declaration`, `Indexer.repoWrite` calls `ClubDiscovery.sighted`, and `found` runs `HandleVerifier.handleFor(club)` on the consumer's coroutine: a DID document fetch and up to three handle lookups before the next event is read. Every Atmosphere group on the network publishes a declaration, so a burst of new groups, or the PLC directory being slow or pausing after a 429, stalls all indexing. Club handles also have two gaps of their own. They are never checked again after discovery, not on `#identity` and not after 24 hours. And an unreachable lookup overwrites a club's verified handle with `handle.invalid`.

## What Changes

- A club sighted on Jetstream gets its `clubs` row and its spaces announced at once, with no lookup. A new row is stored as `handle.invalid` with its handle check due now. An existing row keeps its handle and is made due.
- `clubs` gets a `handle_check_due_at` column (a new Flyway migration, nullable BIGINT, null = due now). Existing rows are due now, so the sweep checks every known club once after deploy.
- `HandleSweep` checks clubs as well as athletes: a club named by a sighting or an `#identity` event goes ahead of the backlog, at the same pace and through the same PLC-pause wait. Each check stores the verified handle or `handle.invalid`, and keeps the stored handle when the lookups can't be reached. It runs again a day later, or an hour later after an unreachable check. It also refreshes the club's search text.
- A Jetstream `#identity` event makes a known club's check due, as it already does for an athlete's.
- `club.notifyClub` still verifies the club's handle inline. That is an API request from the club's own athlete, not ingestion. It now uses `check`, so an unreachable lookup keeps the stored handle, and it records when the next check is due.
- Club lookups by handle (`clubRow`) find no club for `handle.invalid`. More clubs now sit at `handle.invalid` for a while, and today `singleOrNull` would throw once two do.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `identity/handle-verification`: a new requirement that club handles are checked off the indexing path; "Unreachable lookups keep the last verified handle" and "Lookups by handle match only verified handles" now cover clubs (groups the AppView syncs) as well as athletes. A new club shows `handle.invalid` until its background check verifies it.

## Impact

- `server/appview`: `sync/ClubDiscovery.kt` (`sighted` no longer looks anything up; `notified` uses `check`), `index/ClubIndex.kt` (`ensureClub`, a club handle update helper), `index/HandleSweep.kt` (club checks and due batch), `index/Indexer.kt` (`#identity` marks a club due; a `recheckClubHandle`), `api/ClubViews.kt` (`clubRow`), `db/ClubTables.kt`, and a new migration whose number is the next free one once `add-club-events` (planned as V93) has landed.
- Served behaviour: a club seen first on Jetstream shows `handle.invalid` for a few seconds, until the sweep checks it. A club whose handle changes now shows the new one after its `#identity` event, not never.
- No lexicon, client or iOS change. Admin pages are untouched. The account page reads `actors` only.
- Ops: after deploy, the sweep re-verifies every known club once, 200 ms apart, ahead of the athlete backlog only for clubs a sighting or `#identity` event names.
