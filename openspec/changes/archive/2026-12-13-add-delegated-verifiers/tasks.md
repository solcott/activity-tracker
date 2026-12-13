# Tasks

## 1. Direction and dependency

- [x] 1.1 Confirm `add-outside-verifications-and-reserved-names` (D2) has merged into this branch's base: `trusted_verifiers`, `verifiedBy` and `verificationPaused`, `VerificationTexts`, the Verified by chip and its sheet, the paused chip, the Trusted verifiers and Reserved names admin pages, and `ReservedNames`. Note D2's Flyway number so this change takes the next free one. Verify: those names resolve in the code, and D2's tasks are all ticked.
- [x] 1.2 Re-read the surface brief (`.impeccable/surfaces/acker-app-profile-organizationheaderui-kt-6f2f5ec2.md`) and the sketch (`.impeccable/mocks/decision/add-delegated-verifiers-details.html`) before editing any UI. Verify: the PR description quotes the brief's FORM picks, including 2B.

## 2. Lexicons

- [x] 2.1 Through the `lexicon-change` skill, add `league` and `team` to `actor.organization#kind` and `club.profile#kind`. Verify: `./gradlew lintLexicons` and `:core-lexicon:jvmTest --tests "*.LexiconMirrorTest"` pass.
- [x] 2.2 Through the `lexicon-change` skill, add the record `app.activitytracker.actor.vouch` (key `any`, the subject's DID; subject, handle, displayName, kind, relation as an open enum, optional mayVouch, createdAt) and add it to `Nsid.indexedCollections`. Verify: the mirror test, and a decode test with a sample record.
- [x] 2.3 Through the `lexicon-change` skill, extend D2's `verifiedBy` and `verificationPaused` items with `source`, `relation` and `via` (the delegate's DID, handle and name), and add `organizationView.vouched` (`count`, `relation`). Verify: the mirror test.
- [x] 2.4 Through the `lexicon-change` skill, add the queries `actor.getVouched`, `actor.getOwnVouches` (scope and per-vouch status) and `actor.searchVouchable`. Verify: the mirror test, and the `lexicon-auditor` agent reports no mismatch.

## 3. AppView: storage and indexing

- [x] 3.1 Write a Flyway migration, H2-portable, with the reverse scripted in its comments:
  - `vouches` and `vouch_may_vouch`;
  - `trusted_verifiers.counts_outside` (default true), `vouch_depth` and the region columns;
  - `trusted_verifier_kinds`;
  - the verifier owner type on `name_reservation_owners`.

  Verify: `:server-appview:test` passes.
- [x] 3.2 Index `actor.vouch` only from organization authors, idempotently (create, update, delete). Queue a reindex of the `actor.vouch` collection when an account first becomes an organization, whether by its `actor.organization` or its club's kind. Verify: indexer tests for an athlete author, redelivery, update, delete and a later declaration.
- [x] 3.3 D2's outside-verification counting honours `counts_outside`. Verify: a test where a vouches-only verifier's Bluesky record doesn't count.

## 4. AppView: counting and views

- [x] 4.1 Add `Boundary.holds(point)`, and a subject location from a club's `homeLocation` or an individual organization's counted linked club. Verify: unit tests for inside, outside and no location.
- [x] 4.2 `Vouches` counts at read time:
  - the subject is an organization, with its handle, name shown and kind matching;
  - a root is trusted, scoped by kind and region, and its domain verifies;
  - a delegate is allowed through a counted root vouch with `mayVouch`, within the root's kinds and region; there is never a second level.

  Verify: a test per scenario in `clubs/delegated-verification`'s counting, scope and delegation requirements.
- [x] 4.3 Serve vouches in `verifiedBy` in the operator's order (a root's own before its delegated ones) and in `verificationPaused` to the subject alone, on profile, organization and club views, and serve `organizationView.vouched`. Verify: view tests, including a Bluesky-first mix and an athlete subject that shows nothing.
- [x] 4.4 Serve the three queries:
  - `getVouched`: organizations only, blocks applied, paged by author;
  - `getOwnVouches`: the caller or a club it administers, with statuses and scope;
  - `searchVouchable`: organizations only, with the reason one is out of scope, rate-limited.

  Verify: route tests for each, including a club league and a caller with no scope.
- [x] 4.5 Extend `ReservedNames` ownership with listed verifiers, comparing the vouch to the name as written in the record. Verify: a test where a withheld name becomes owned through a vouch, and one through a delegate.
- [x] 4.6 Update `privacy-model.md` and `.agents/rules/appview.md` for `vouches`, the scope columns and the three queries. Verify: `scripts/check-agent-sync.sh` passes.

## 5. Admin site

- [x] 5.1 Trusted verifiers:
  - what each row counts, its vouch kinds, its region (the land manager boundary picker) and its delegation, each set as an audited action;
  - the unverified-domain warning;
  - a verifier's page listing its vouches, its delegates and their vouches, each with status.

  Verify: `AdminSiteTest` cases for each action and its audit row.
- [x] 5.2 Show vouches in three places:
  - the account page: vouches about the account and vouches it wrote;
  - the application review: counted vouches as evidence;
  - Reserved names: a Verifier owner type and the accounts that own a reservation through it.

  Verify: admin tests for each.

## 6. Client data and presenters

- [x] 6.1 `VouchRepository` (in the `:core-data-*` module beside `OrganizationRepository`):
  - write and revoke through the outbox (a new `OutboxOperation` kind);
  - write through the club sign-in for a club league;
  - read `getOwnVouches`, `searchVouchable` and `getVouched`.

  Verify: repository tests with `MockEngine`, including a revoke and a club write.

  Done in `:core-data-clubs` (it needs `GroupSessions`). A vouch is one idempotent put or delete keyed by the subject, so the outbox's plain `put`/`delete` rows carry it and no operation kind was needed.
- [x] 6.2 Words in `VerificationTexts`, `OrganizationTexts` and `ProfileTexts`:
  - the vouch chip and its sheet lines;
  - the League and Team kinds and their help;
  - the tab names by relation;
  - the scope line, the search's out-of-scope reasons, the confirm sheet and the stale-row flags.

  Verify: text tests and `SharedTextNamesTest`.
- [x] 6.3 The profile, organization and club presenters carry the vouch sources in the chip's state and sheet, with Open verifier navigation, and the members tab (`ProfileTab.Members`) from `organizationView.vouched` with `getVouched` paging. Verify: presenter tests.
- [x] 6.4 Scaffold `VerifiedOrganizationsScreen` in `feature/settings/{api,presenter,ui}` with the `new-screen` skill, and add its URL in `:app-links` and samples in `:app-fixtures`. The presenter carries:
  - the scope line;
  - search 500 ms after typing stops (single flight, latest wins);
  - rows with Revoke confirmation and Verify again;
  - the confirm sheet (relation default, delegation only for a root with depth 1).

  The row in Organization settings and in Manage club shows only with a scope. Verify: presenter tests with a gated fake, including a failed search showing nothing, and `checkModuleBoundaries`.

  The 500 ms wait is a `debounce` parameter of the shared `rememberSearchPaging`, so the page keeps the app's other searches' rules.

## 7. UI

- [x] 7.1 Compose:
  - the vouch chip and sheet in the profile, organization and club headers;
  - the members tab;
  - Verified organizations, its confirm sheet and its stale rows;
  - the League and Team kinds in Organization settings and Edit club.

  Verify: UI tests, `ContentLoadingConformanceTest`, and updated screenshot references (`:androidApp:testDebugScreenshotTestDefaultTestSuite`).
- [x] 7.2 SwiftUI: the same in `OrganizationHeader`, `ProfilePage`, `ClubPage`, `OrganizationSettingsView`, `ClubSettingsView` and a new `VerifiedOrganizationsView`. Verify: the Swift tests and snapshots in `ios.md`, and that `generateIosResources` leaves no diff.

## 8. Integration and finish

- [x] 8.1 End to end on the local stack:
  1. An operator trusts a local `nica.test` (a league with a verifying handle) for League and Team with one level.
  2. It vouches for `league.test` with May verify teams.
  3. `league.test` vouches for a team club: the team shows "Verified by League · NICA", and the league shows a Teams tab.
  4. The team renames itself: the league's list flags it and the team sees it paused.
  5. Verify again restores it.

  Verify: by following that flow.
- [x] 8.2 Run the Impeccable finish review (`impeccable-finish-reviewer`) against the brief and the sketch on a phone, a wide window and iOS. Then:
  - apply its material fixes;
  - record the verdict in the brief;
  - update DESIGN.md's badge rule for vouches, and the sidecar;
  - move the change's row in `.impeccable/redesign-status.md` to done.

  Verify: the verdict line in the brief, and `impeccable context` shows the DESIGN.md change.
- [x] 8.3 Run `./gradlew check` and `openspec validate add-delegated-verifiers --strict`. Verify: both pass.

## Workflow follow-up

- Archive the change with `openspec-archive-change` once it has been implemented and reviewed, after D2 is archived, so `identity/outside-verifications` and `identity/reserved-names` exist in the main specs.
