# Design

## Context

Athletes' handles are already off the ingestion path. `Indexer.ensureActor` writes a new `actors` row as `handle.invalid` with `handle_check_due_at` null. After the commit, `IdentityChanges.handleDue` wakes `HandleSweep`, which checks named DIDs first and then whatever is due, 200 ms apart, and waits out a `PlcPacing` pause. `Indexer.recheckHandle` stores the verified handle, or `handle.invalid`, or nothing when `Unreachable`, and sets the next due time, pulled in to a pause's end when there is one.

Clubs follow a separate path. `Indexer.repoWrite` hands an `org.atgrp.declaration` with rkey `self` to `clubSightings.sighted(author)`, outside any transaction but on the Jetstream consumer's coroutine. `ClubDiscovery.found` then calls `HandleVerifier.handleFor` (`resolveDid` plus `resolveHandle`) and only afterwards writes the row (`ensureClub`) and announces the club's spaces. `clubs` has no due column, so nothing re-verifies a club. `handleFor` maps `Unreachable` to `handle.invalid`, and `ensureClub` writes that over the stored handle. `clubRow` matches `Clubs.handle eq identifier` with `singleOrNull`.

## Goals / Non-Goals

**Goals:**
- No identity lookup on the Jetstream path, clubs included. A slow or failing resolver can't delay the next event.
- Club handles follow the athlete rules: verified both ways, re-checked on `#identity` and every 24 hours, kept while lookups are unreachable.
- One paced lookup budget for athletes and clubs together.

**Non-Goals:**
- Parallel or batched ingestion of Jetstream events. Serial, idempotent indexing stays; the problem was the lookups inside it.
- Deferring `club.notifyClub`'s inline verification. It is a client request, not ingestion.
- The other network work clubs set off (`ClubJoiner.requestJoin`, space syncs), which is already off the Jetstream path.

## Decisions

**D1. The existing `HandleSweep` checks clubs, rather than a second sweep.** One loop keeps one pace and one PLC-pause wait for every handle lookup the AppView makes. A second sweep would double the request rate to PLC and the handle lookups and could get the AppView rate limited. `dueBatch` reads due athletes and due clubs. Each is a small indexed query ordered nulls-first. A round takes actors first, then clubs, and loops while either query filled its batch. A named DID (`changed`) is checked as an athlete if `actors` has it and as a club if `clubs` has it. Most `#identity` DIDs match neither and are passed over at once, as now.

**D2. `clubs.handle_check_due_at`, nullable BIGINT, null = due now.** This matches `actors`, so the sweep's ordering (`ASC_NULLS_FIRST`) and the meaning of null are the same for both. The migration only adds the column: existing rows are null and get checked once after deploy, which also repairs any club an unreachable lookup left at `handle.invalid`. No index, like `actors`' column (V39): clubs are few. The migration number is the next free one after `add-club-events`' V93. Portable SQL (`ALTER TABLE clubs ADD COLUMN handle_check_due_at BIGINT`).

**D3. `sighted` writes, announces and wakes, and looks nothing up.** `found(club)` becomes one transaction: `ensureClub(club, now)`, a new row as `handle.invalid`, and the club's due time set to null. Then the spaces are announced, then `identityChanges.handleDue(club)` runs after the commit, so the sweep finds the row. A replayed declaration does the same again, which is idempotent and at most makes one more paced check due. `ClubDiscovery` gets the `IdentityChanges` (`indexer.identityChanges`) it already sits beside.

**D4. `Indexer.recheckClubHandle(did)` sits beside `recheckHandle`** and shares `handles.check`, `handleOf`, `nextCheck` (PLC pause included) and the `HANDLE_CHARS` clamp. It also refreshes `search_name` when the handle changes. It returns null when there's no club row. The alternative was a method on `ClubDiscovery`, but the sweep depends only on `Indexer`, and the pause-aware next-check logic lives there.

**D5. `#identity` marks a club due too.** `markHandleDue` updates `clubs` as well as `actors`; each update is a no-op where there is no row. `identityChanges.changed` already wakes the sweep with the DID.

**D6. `notified` keeps its inline check, through `check`.** It stores the handle only on `Verified` or `Invalid` and sets the next due time, so an unreachable lookup no longer overwrites a verified handle. `HandleLookup.handleFor` stays for other callers. `ensureClub`'s `handle` parameter goes, replaced by a `storeClubHandle(club, check, nextDue)` helper in `ClubIndex.kt` that both paths use.

**D7. `clubRow` refuses `handle.invalid`.** It answers null for that identifier before querying, so a lookup can't match (or throw on) the several clubs now waiting at `handle.invalid`. A club stays reachable by DID.

## Risks / Trade-offs

- [A new club shows `handle.invalid` for a few seconds] → The sweep takes it ahead of the backlog. Clubs are opened mostly through `notifyClub` (verified inline) or by DID in links.
- [After deploy every club is due at once, competing with athletes' due checks] → Clubs number far fewer than athletes, and the pace bounds the cost. Named DIDs still go first.
- [The sweep's round now reads two tables] → Both are indexed small reads per batch of 200. A test covers a round finishing with only clubs due.
- [`add-club-events` also edits `ClubIndex.kt`, `ClubDiscovery.kt` and migrations] → Implement after it lands, as the user asked, and take the next free migration number then.

## Migration Plan

Deploy normally. The migration adds a nullable column. The worker's sweep then checks every club once. Rollback: the column is ignored by older code. No Queues-page action is needed.
