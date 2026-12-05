# Tasks

## 1. Lexicons

- [x] 1.1 Add optional `membersShown: boolean` to `club/profile.json` and `ClubProfileRecord`, and optional `listedClubs` (club DIDs, max 500) to `actor/clubPrefs.json` and `ClubPrefsRecord`, with descriptions saying who reads each and that `listedClubs` is used only to list the athlete to non-members (`lexicon-change` skill); verify with `:core-lexicon:jvmTest` serialization round-trips.
- [x] 1.2 Reword the descriptions of `club.getMembers`, `club.getClubFeed`, `club.getClubStats`, `club.getClubLeaderboard` and `clubView.memberListVisibility` to the new audiences (members; listed members to non-members of a club that shows members; stats members only); verify by running the `lexicon-auditor` agent over these NSIDs with no mismatches.

## 2. AppView

- [x] 2.1 Add the next Flyway migration: `clubs.members_shown` (default false), `club_prefs_listed (did, club_did)` keyed on both with a `club_did` index, and drop `clubs.members_public`; verify `:server-appview:test` migrates H2 and the restore drill's schema check passes.
- [x] 2.2 Index `membersShown` from the club profile and `listedClubs` from `self` (replaced whole, deleted with the record, untrusted DIDs filtered as `hiddenClubs` are), and stop indexing the members policy's `publicRead`; verify with indexer tests for set, replace, delete and a replayed op.
- [x] 2.3 Replace `readsMembers` with `isConfirmedMember` and `showsListed` plus a `listedMembers` condition (design D3) across `getMembers`, `getClubFeed`, `getClubStats`, `getClubLeaderboard` and `clubView` (rules members-only, `memberListVisibility` from `members_shown`); verify with `ClubViewsTest`, `ClubStatsTest` and club feed tests covering: non-member sees only listed rows; unlisted member's Public activity absent from a non-member's feed; Private club lists no one; block; stats refused to non-members; leaving ends listing; switch off hides all and on restores prior choices.
- [x] 2.4 Update `ClubFixture` and existing tests that set `membersPublic` to the new profile and prefs fields; verify `:server-appview:test` passes.

## 3. Client data

- [x] 3.1 `ClubDraft.membersShown` written in the profile at creation; `ClubRepository.saveMembersShown(club, shown)` rewriting the profile; `saveVisibility(PRIVATE)` writing the profile without `membersShown`; verify with `ClubSettingsRepositoryTest` cases asserting the profile body and that the `members` space is never updated.
- [x] 3.2 `ClubPrefsRepository`: read and save a club's listing (`listedClubs`), keeping the other choices; a per-account, per-club "asked" mark in `key_value`; verify with `ClubPrefsRepositoryTest` (save, keep other fields, asked mark survives a reread, nothing written on Not now).

## 4. Screens

- [x] 4.1 Create club and Manage club: "Show members to anyone" for Public and Unlisted, with its one-line explanation, hidden for Private (`offersMembersShown` getter in each state), saved at once in Manage club with the earlier value restored on failure; verify presenter tests (offered, hidden for Private, save, failed save) and `ClubUiTest`.
- [x] 4.2 The ask-once sheet after joining, an approved request seen on open, accepting an invite and creating a club with members shown (design D5), Show me / Not now; verify presenter tests for each entry point and that a second visit doesn't ask.
- [x] 4.3 The Member menu's and Settings → Clubs' "Show me to non-members" switch, offered only for clubs that show members, sharing one saved value; verify `ClubPresenterTest` and `ClubsSettingsPresenterTest`, including the dimmed/absent cases.
- [x] 4.4 Club page for a signed-in non-member of a club that shows members: About opens first, Feed offered, no Stats, Members section listing the served rows under the full count; verify presenter and UI tests and the `ContentLoadingConformanceTest`.
- [x] 4.5 Strings in `strings.xml`, `generateIosResources`, fixtures in `:app-fixtures` for each new state; verify `SharedTextNamesTest` / feature names tests and `checkIosResources`.
- [x] 4.6 Native iOS: Create club and Manage club rows, the ask sheet, the Member menu item, the Clubs settings switch and the non-member club page; verify the iOS build and `ClubSnapshotTests` / settings snapshots re-recorded on an iOS 26.0 simulator and inspected.
- [x] 4.7 Android screenshot references updated for the changed club screens and inspected; verify `:androidApp:testDebugScreenshotTestDefaultTestSuite` passes.

## 5. Integration

- [x] 5.1 On the local stack (`local-stack` skill): create a Public club with members shown, have a second account join and opt in and a third join and decline, and check as a fourth signed-in account that `getMembers` lists only the second, `getClubFeed` holds only the second's visible activities, and `getClubStats` is refused; then make the club Private and check no member rows reach the fourth.
  - 2026-12-04: `LocalStackClubListingSmoke` (core-data jvmTest, gated on `build/local-stack-smoke.properties`) passed against this branch's AppView on a scratch database: an outsider's `getMembers` and `getClubFeed` held only the listed member, a member's held everyone, `getClubStats` was refused, and once Private the outsider saw no members and no feed. The first run found that the group host refuses the club reading its own records with `com.atproto.space.getRecord` ("missing space credential"), which broke `saveVisibility`, `saveMembersShown` and the about edits; `getAsClub` now reads them with the host's `org.atgrp.internal.listSpaceRecords` as the athlete.
- [x] 5.2 Update `CLAUDE.md`'s AppView paragraph (what it stores privately and how a club's members, feed and stats are served) and run `./gradlew check`.
