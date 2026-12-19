# Design

## Context

- **Where the inbox is made today.** `ClubRepository` makes the inbox in one place: `inboxWriters`, which lists the inbox's writers whenever the athlete's club invites are read (the Inbox, and the Clubs tab's invite row). It calls `ensureInbox()` when `listWriters` answers `NotFound`. "Opening Clubs" in the specs means this read.
- **How the AppView hears about spaces.** `space.notifySpace` is how an athlete tells the AppView about their own spaces. Its route (`announced` in `api/Routes.kt`) requires the caller to be the space's authority and the space to be syncable, then hands it to the `SpaceSyncer`, which joins and syncs it. An inbox must never be joined or synced.
- **What Invite people reads.** For the athletes it lists, Invite people asks only who is already a member (`membersAmong`, batched `club.getMembers` with `actors`, at most `GetMembers.MAX_ACTORS` each).
- **How manager checks work.** The AppView gates manager-only club data with `confirmedRolesOf(club, viewer)` against `ClubRole.MANAGERS` (owner, admin, moderator), as `getMembers(banned = true)` does.
- **Account status.** A deleted account's rows go through `deleteActor`. A taken-down, suspended or deactivated account is kept but not served (`actors.status`, `served`), so the inbox fact follows the same rule.
- **The existing "no inbox" UI.** It survives from the removed pre-check: `ClubInvitePeoplePresenter`'s `noInbox`, `ClubInviteAction.NoInbox`, and the string `club_invite_no_inbox` ("No inbox"). Today only a host's `SpaceNotFound` on the write reaches it.

## Goals / Non-Goals

**Goals:**
- Invite people knows, before writing, which listed athletes can receive an invite.
- The AppView learns this only from each athlete about themselves, never by reading a space.
- Only a club's managers are told, about athletes not in a block with them.

**Non-Goals:**
- Detecting an inbox a PDS lost after it was announced.
- Inboxes that other Atmosphere Groups apps make without calling our AppView.
- Changing the club host's write behaviour.

## Decisions

### 1. A new `club.notifyInbox` procedure, not a wider `notifySpace`

The new procedure is `app.activitytracker.club.notifyInbox`.
- **Input:** `space`, which must be exactly `at:space/{caller}/org.atgrp.inbox/self`.
- **Errors:**
  - `NotInboxAuthority` when the space's authority isn't the caller;
  - `UnsupportedSpace` for any other type or key.
- **Answer:** `{}`. It upserts the caller's row and touches nothing else.

`notifySpace` means "join and sync this space". Widening it would put an inbox one branch away from the syncer. A separate procedure keeps the inbox path unable to reach `SpaceSyncer` at all. It also lets the procedure live in the `club` namespace, which is generated, so the lexicon needs no hand-written Kotlin. Taking the space rather than no input makes "someone else's inbox" refusable and testable, as the spec asks.

*Alternative:* an empty input recording the caller. Rejected: it can't express, or refuse, a misnamed space, and it would hide a client bug that sends the wrong URI.

### 2. One row per athlete in `club_inboxes`

Migration `V133__club_inboxes.sql` (V132 is the `RouteNameKeyRekey` Java migration) adds `club_inboxes(did text primary key, announced_at timestamp not null)`. The schema is H2-portable.
- **Account deletion:** `deleteActor` deletes the row. The table has no origin or collection, so it goes in `deleteActor` beside the other per-actor tables, not in `HELD_ROWS`.
- **Serving:** reads join `actors` and keep only `served` accounts, so a taken-down account isn't told while it's down, and is told again once active.
- **Repeat announcements:** each one only moves `announced_at`. Nothing reads that column yet; it is kept so an operator can tell stale facts from fresh ones.

### 3. A manager-only query, `club.getInboxes`

The new query `app.activitytracker.club.getInboxes`:
- **Params:** `club`, and `actors[]` (at most 25, as `getMembers`).
- **Output:** `{ inboxes: [did] }`, the subset of `actors` that are served, not in a block with the viewer, and have a row.
- **Refusals:**
  - no viewer: `AuthException`;
  - a viewer who isn't a confirmed manager of `club` (`confirmedRolesOf` ∩ `ClubRole.MANAGERS` empty): `notAllowed`, refused whole.

The query never reveals anything per athlete to a non-manager. A list of present DIDs, rather than a boolean per actor, means "no row", "blocked" and "not served" all look the same: absence.

*Alternative:* add `hasInbox` to `getMembers`. Rejected: `getMembers` lists members, while invite candidates are non-members, and its audience rules (listed members to non-members) are wider than this fact allows.

*Alternative:* add it to the actor search results. Rejected: search has no club context to check a role against.

### 4. The client announces after the inbox is known to exist

In `inboxWriters`, a `Found` answer or a successful `ensureInbox()` (created or `AlreadyExists`) triggers `announceInbox()`. It runs once per `ClubRepository` (session scoped), through a single-flight flag that is set only on success, so a failure retries on the next read in the same session. Failures are swallowed (`ClubRepository` has no logger), so Clubs never waits on or fails because of it. It is a plain service-auth call, not an outbox write: it writes nothing to a repo or space, so `NoDirectPdsWrites` doesn't apply.

### 5. Invite people reads `inboxesAmong` beside `membersAmong`

`ClubRepository.inboxesAmong(club, athletes): Set<Did>?` batches `getInboxes` by 25. It returns null on any failure, so the presenter offers Invite as before (spec: "AppView can't answer").

The presenter marks a listed non-member who is absent from the set with the existing `ClubInviteAction.NoInbox`. That action now covers both causes:
- known before the write, from the AppView;
- reported on the write, by the host.

The string `club_invite_no_inbox` changes to "Needs to open Clubs first", with the iOS String Catalog regenerated. The row shows no Invite button for it.

The design round settles the row's look and whether "Invite anyway" is offered. The specs say not, so adding it means changing them first.

### 6. Rate limits and privacy catalogue

`notifyInbox` gets the same limit as `notifySpace`, and `getInboxes` the authenticated query limit (`ops/RateLimits.kt`). `privacy-model.md` gains the fact in the clubs paragraph, and the `appview.md` inventory gains the table.

## Risks / Trade-offs

- **Anyone can become a club manager.** Any signed-in athlete can create a club and own it, so in practice any athlete can learn whether others have opened Clubs, 25 at a time.
  - *Mitigation:* the fact is low-sensitivity: it says the person uses this app's clubs, and having an `actor.profile` already says they use the app. Rate limits bound probing, and blocks hide it.
  - *If the round decides this is too wide:* answer only for athletes the caller follows or has searched for. That's the open question below.
- **Stale facts.** An inbox deleted after it was announced still reads as present. The invite then looks sent and never arrives, as it does today; the host's `SpaceNotFound` mapping still catches hosts that report it.
- **Rollout gap.** Until existing athletes read their invites once after updating, they show "Needs to open Clubs first". Most athletes with an inbox read their Inbox often, so the gap should be short. There is no backfill: no record the AppView holds proves an inbox exists (joining by request needs none, and the AppView keeps no invites).
- **Two meanings of NoInbox.** One UI state covers "AppView says none" and "host refused". That is acceptable because the advice to the inviter is the same.

## Migration Plan

1. Ship the AppView first: the migration, `notifyInbox` and `getInboxes`. Old clients don't call them, and nothing changes for them.
2. Ship clients: they announce on the next invite read and use `getInboxes` in Invite people. An AppView without `getInboxes` (older deployments) fails the call, which reads as "can't answer", so Invite is offered as today.

Rollback: clients treat a failing `getInboxes` as "can't answer", so removing the routes restores today's behaviour.

## Resolved Questions

- **Should `getInboxes` answer only for athletes connected to the caller?** No: it answers for any listed athlete. The fact is low-sensitivity, and invite-by-handle and search both need it for strangers. Rate limits and blocks bound it.
