# Tasks

## 1. Spike: the reference host and our AppView as a reader

- [x] 1.1 Add a pinned `group-host` service to `docker/compose.yaml` (image digest, `*.clubs.test` handles, the app's client in `PROVISIONING_CLIENTS`), note it in `docker.md` and `scripts/dev.sh`. Verify that `scripts/dev.sh` brings it up and that `describeServer` answers.
- [x] 1.2 Provision a group with a script and grant the AppView's `did:web` an `app` role with read on `meta`, `members` and the club space. Then check that `authorizeSpaceSync` with the AppView's self-signed delegation token returns a credential and that `listRepoOps` reads the space. Record the outcome in design.md D2, and stop to revisit D2's fallback if it fails.
- [x] 1.3 On the provisioned group, write the owner, admin, moderator, member and app roles from design.md D2. Check that the host refuses an admin making an admin or removing an owner, that its last-configurer guard counts owners, whether creating a club space needs the owner's permission set, and what revoking a stepped-down owner's app passwords and group tokens takes. Record the outcome in design.md D2.
- [x] 1.4 Check whether the local relay crawls the group host, so that an `org.atgrp.declaration` reaches Jetstream. Record the outcome in design.md D4.

## 2. Lexicons

- [x] 2.1 Copy the `org.atgrp` lexicons this change uses into `lexicons/org/atgrp/` from the spec at a pinned commit, and mirror them in `core/lexicon` under an `atgrp` package with `Nsid` entries (`lexicon-change` skill). Verify with round-trip serialization tests in `RecordSerializationTest`.
- [x] 2.2 Add the `app.activitytracker.space.club` space type (holding `club.profile`), `app.activitytracker.club.profile` (with `kind` as an open enum) and the `club.getClub`, `getClubs`, `searchClubs`, `getMembers`, `getClubViews` and `notifyClub` lexicons, plus their Kotlin models and `XrpcQuery`/`XrpcProcedure` descriptors. Verify with serialization tests and a clean `lexicon-auditor` report.

## 3. AppView: discovery, sync and storage

- [x] 3.1 Add a Flyway migration for `clubs`, `club_members`, `club_roles` and `club_rules`, written in H2-portable SQL. Verify that `:server-appview:test` migrates on H2.
- [x] 3.2 Add `org.atgrp.declaration` to `indexedCollections` and serve `club.notifyClub`, so both lead to a club sync. Verify with indexer tests for a declaration, a repeated notice and a non-group DID, and that a notice for a club the AppView isn't in yet makes it call `requestJoin` with its own service auth (design D2).
- [x] 3.3 Sync club `meta`, `members` and club spaces through `SpaceSyncer`, indexing only club records, tracking the sync level (full, limited, unavailable) and dropping members after 24 hours of refusals. Verify with sync tests over a fake group host covering grant, refusal, removal and foreign collections, and on the local stack that `listRepoOps` reads a club's spaces with the `app` role (the half of spike 1.2 left open).
- [x] 3.4 Index membership and confirmation pairs, counting a member only when both are present and excluding the `app` member, and serve each member's Owner, Admin or Moderator role. Verify with tests for a lone confirmation, a lone membership, the AppView's own row and role labels.
- [x] 3.5 Serve `getClub`, `getClubs`, `getMembers` (enforcing the members-space policy per viewer, plus blocks) and `searchClubs` (public only, query, sports, distance, paging). Verify with route tests for each scenario in clubs/club-membership and clubs/club-search.
- [x] 3.6 Add club member lists to the privacy statement in CLAUDE.md and `appview.md`. Verify with `rules-check-drift`.

## 4. Client data: scopes, sessions, host calls

- [x] 4.1 Add the participation set, inbox and confirmation scopes to the OAuth request and the hosted client metadata (`AtprotoConfig`). Verify with the OAuth tests and the client metadata test.
- [x] 4.2 Add a group-session store in `SessionScope` for sessions from `provisionGroup` and group OAuth, kept in secret storage, refreshed, and dropped on sign-out or refusal. Verify with `jvmTest` covering sign-out and a refused refresh.
- [x] 4.3 Add a `ClubRepository` over the hand-written XRPC and Spaces client: provision, write about/config/profile/roles/rules, membership and confirmation, `requestJoin`, `cancelJoinRequest`, `leaveGroup`, `listJoinRequests`, `denyJoinRequest`, invites and inbox creation. Verify with `MockEngine` tests for each call and for idempotent retry of a half-finished create, and on the local stack that an admin's group token writes the club profile in the club space (spike 1.3 left this open).

## 5. Shared UI pieces and the Clubs tab

- [x] 5.1 Run `impeccable shape`/`craft` for the club screens against the merged DESIGN.md, and record the surface brief in `.impeccable/surfaces/`. Verify that the brief exists and matches design.md D9.
- [x] 5.2 Add the club row and the header mosaic (cover plus home-area map) to `ui/adaptive` / `:app-common-ui` and `iosApp/iosApp/Design`, with design-gallery entries. Verify with screenshot tests in light and dark.
- [x] 5.3 Scaffold `feature/club/{api,presenter,ui}` with the `new-screen` skill, add `TopLevelDestination.Clubs` and the routes `/club/{id}` and `/clubs/invites` in `AppLinkRoutes`. Verify with `checkModuleBoundaries`, `checkSwiftExportSources` and the deep-link tests.

## 6. Screens

- [x] 6.1 Clubs tab (invites row, My clubs, search entry, near you, Create, empty state). Verify with presenter tests, `:app-fixtures` samples, a screenshot test and `ContentLoadingConformanceTest`.
- [x] 6.2 Club page with the state-dependent main action, About, Rules, Members, limited and unavailable states, and the wide side pane. Verify with presenter tests for each membership state and screenshot tests at Compact and Expanded.
- [x] 6.3a Place search (design D10): the `app.activitytracker.place.searchPlaces` lexicon, the AppView route with per-athlete limits and a day's cache behind `PlaceSearch` (a Photon adapter; Geoapify once it confirms storage), Photon as the `places` compose profile with `docker/scripts/fetch-photon.sh`, and the client read. Verify with AppView tests against a fake Photon and a repository test.
- [x] 6.3 Create club as summary strips, with the error-opens-strip behaviour and retry-safe create. Verify with presenter tests (disabled without name or sport, failure keeps input).
- [x] 6.4 Club search with the sport and Near me chips. Verify with presenter tests and a screenshot test.
- [x] 6.5 Invites list with accept and decline, and revocation by admins. Verify with presenter tests against a fake repository.
- [x] 6.6 Club settings in the settings split (profile, access, join requests, members & roles within `canAssign`, rules, the app-access switch with its warning), gated by role: owners also get admin and owner management, the one-owner note and Delete club, and moderators get only requests and members. Built as one page, not the split, and Delete club moved to 6.10 (design D9 notes). Verify with presenter tests for the owner, admin and moderator views.
- [x] 6.7 Hand over the club: a member picker, a confirm sheet (stay admin or leave), the owner written before the caller's is removed, and the caller's group session dropped afterwards. Verify with presenter and repository tests for success, a failed promotion (caller stays owner), the last-owner refusal and the three-owner cap.
- [x] 6.9 Sign in as the club for owners, admins and moderators who didn't create it (group OAuth through the club's host, design D6), from Manage club and Invite people when this device has no session as the club. Verify with a presenter test that the sign-in starts, and on the local stack that a second admin's session writes as the club. Built (`ClubSignIns`, `ClubSignIn`, "Sign in as the club" on both pages, Compose and SwiftUI), with `ClubSignInsTest` (the host's grant becomes the account's session as the club; a grant for another DID and a refusal in the browser are refused) and a presenter test that the sign-in starts. On the local stack (2026-12-01, `ClubSignInLiveTest`), bob.test, the second admin of a club alice.test founded, signed in as it through the host's console and the session wrote a rule as the club. The console has to run for this (`docker/scripts/group-host-console.sh`), at a public https hostname in device mode, since members' PDSes fetch its client metadata.
- [x] 6.10 Delete club for owners, behind a confirm step naming the club, once the host offers a way to delete a group (Open Questions). Verify against the host on the local stack. Built on group-host's own `org.atgrp.internal.deleteGroup` with the owner's service auth (design notes). Repository and presenter tests cover the call, the refusal and what the device forgets; `docker/scripts/clubs-host-smoke.py` checks the host deletes for the founder, refuses anyone else and tombstones the DID.
- [x] 6.8 SwiftUI screens for 6.1–6.7 from `iosApp/iosApp/Design`, with strings from `generateIosResources`. Verify with the iOS build and snapshot tests on the iOS 26 simulator.

## 7. Integration

- [x] 7.1 On the local stack, with two accounts, run create, discover, search, request and approve, invite and accept, change roles, leave, then turn app access off and check the 24-hour drop (accelerated). Verify by following the `local-stack` smoke test steps. Done 2026-12-02 with alice.test on desktop and bob.test on the iOS simulator, against this branch's AppView on a copy of the database (`SPACE_NOT_FOUND_GRACE=10m`): create, discover, search, request and approve, make moderator, leave, invite and accept all passed, and with app access off the AppView dropped the members and showed the club `limited` once the grace ran out. Fixed on the way: `requestJoin`'s membership ref is a space URI (`SpaceRecordRef`); owners read their inbox's writers with a space credential, so the inbox gets made; an invitee's inbox is looked for before inviting, since the host answers 200 without one; the iOS Member menu's Invite people and Manage club; pull to refresh on the iOS club pages; the club page's own join or leave shown at once. The web app can't reach the host (no CORS; Open Questions), and club handles show `handle.invalid` locally (nothing asks the host to resolve `.clubs.test`).
- [ ] 7.2 Run `./gradlew check`, and the iOS build with tests, through the `gradle-runner` agent. Verify that both pass.
