# Tasks

## 1. Lexicons

- [x] 1.1 Add `lexicons/app/activitytracker/club/notifyInbox.json`: a procedure with input `space` (`space-ref`) and errors `NotInboxAuthority` and `UnsupportedSpace`, described as recording that the caller has an `org.atgrp.inbox`.
- [x] 1.2 Add `lexicons/app/activitytracker/club/getInboxes.json`: a query with params `club` (did) and `actors` (did array, max 25, as getMembers), output `inboxes` (did array), described as manager-only.
- [x] 1.3 Run `generateLexiconModels` and `:core-lexicon:generateLexiconDetektTypes`, then add any overrides. `lintLexicons` and `:core-lexicon:jvmTest` (`LexiconMirrorTest`) must pass.

## 2. AppView storage

- [x] 2.1 Add Flyway migration `V<next>__club_inboxes.sql`: `club_inboxes(did text primary key, announced_at timestamp not null)`, H2-portable.
- [x] 2.2 Add the Exposed table, and delete its row in `deleteActor`.
- [x] 2.3 Test: an account `#account` delete event removes the row; a takedown keeps it.

## 3. AppView routes

- [x] 3.1 Add the `club.notifyInbox` route. Accept only `at:space/{caller}/org.atgrp.inbox/self`: refuse another authority with `NotInboxAuthority`, and another type or key with `UnsupportedSpace`. Upsert `announced_at`. Never call `SpaceSyncer`.
- [x] 3.2 Add the `club.getInboxes` route in `ClubViews`:
  - require a viewer;
  - refuse unless `confirmedRolesOf(club, viewer)` holds one of `ClubRole.MANAGERS`;
  - refuse more than 25 actors;
  - return actors with a row, `served`, and not blocked with the viewer.
- [x] 3.3 Rate limits: `ops/RateLimits.kt` limits every route per client address, with no per-route limits (`notifySpace` has none of its own), so both routes are covered with no change.
- [x] 3.4 Tests:
  - own inbox recorded;
  - someone else's inbox refused, with nothing recorded;
  - wrong type or key refused;
  - repeat announcements are idempotent;
  - a manager gets the subset;
  - a plain member, a non-member and a signed-out caller are refused;
  - a blocked athlete is left out;
  - a taken-down athlete is left out, then included once active.

## 4. Client data

- [x] 4.1 Add `ClubRepository.announceInbox()`: calls `notifyInbox` with the athlete's inbox URI, once per repository after success, with failures swallowed. Call it from `inboxWriters` on `Found` and after `ensureInbox()`.
- [x] 4.2 Add `ClubRepository.inboxesAmong(club, athletes): Set<Did>?`, batched by 25, null on any failure, beside `membersAmong`.
- [x] 4.3 Tests in `ClubRepositoryTest`:
  - reading invites announces the inbox once a session;
  - a failed announcement doesn't fail the read and is retried;
  - the announcement names the athlete's own inbox;
  - `inboxesAmong` batches;
  - `inboxesAmong` returns null on failure.

## 5. Invite people

- [x] 5.1 In `ClubInvitePeoplePresenter`, read `inboxesAmong` with `membersAmong`. Mark listed non-members missing from the set with `ClubInviteAction.NoInbox`. When the read is null, offer Invite as before.
- [x] 5.2 Change `club_invite_no_inbox` to "Needs to open Clubs first", run `generateIosResources`, and update `ClubSamples`, the presenter test and `ClubUiTest`.
- [x] 5.3 Run the Impeccable design round on the row for an athlete who can't receive an invite yet, on Compose and SwiftUI. Apply its result, then update screenshot references and iOS snapshots.

## 6. Docs and privacy

- [x] 6.1 Add the inbox fact to `.agents/rules/privacy-model.md`: who announces it, what's stored, and that only club managers are told, with blocks and account status applied.
- [x] 6.2 Add `club_inboxes` and both routes to the `appview.md` inventory, and note the announcement in `data-and-auth.md` beside `notifySpace`.

## 7. Verify

- [x] 7.1 Run `fastCheck`, then `check` and `:server-appview:test`.
- [x] 7.2 Test on the emulator against the local stack:
  - carol, who has an inbox, reads her Inbox once, then shows Invite;
  - dave shows "Needs to open Clubs first", and no invite is written;
  - a member without a role is refused `getInboxes`.
