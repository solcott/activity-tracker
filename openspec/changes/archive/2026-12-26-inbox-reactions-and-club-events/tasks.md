# Tasks

Groups 1 to 4 are the people items and can ship by themselves. Groups 5 to 7 are the club updates.

## 1. People items: lexicon and storage (design D1, D3, D4, D9, D11)

- [x] 1.1 With the lexicon-change skill, add `people` and the new reasons to `listNotifications#item`, say in `getUnreadCount` that likes and reposts are left out, reword the seen record's description, and add the `inbox-reactions` token to `ClientFeatures`; verify with the mirror test, `LexiconGuidelinesTest`, `LexiconReuseTest`, `lintLexicons`, and `PermissionSetCoverageTest` unchanged.
- [x] 1.2 Add the migration (the new kinds, `subject_uri`, `quotes`) and write rows for likes, reposts, quotes and joins with their records; verify with indexer tests for each kind of liked thing, from the repo, the `interactions` space and a discussion space, a quote that also mentions, an activity's own athlete left out, and each row going with its record, account and space.
- [x] 1.3 Write rows for follows and approvals, one for each pair and kept when the record goes; verify with tests for following again, approving again, approvals written as approval is turned on, a repo read as a whole, and both accounts' deletion.
- [x] 1.4 Backfill likes, reposts, quotes, follows and joins at start-up, in one transaction and safe to stop; verify with a test over records indexed before it, and time it on the local Postgres with 100,000 likes.
- [x] 1.5 Add what is stored, and that a pair's first follow outlives an unfollow, to `privacy-model.md`, `appview.md` and `appview-visibility.md`; verify by reading them against the index code.

## 2. People items: serving (design D2, D4, D9, D10)

- [x] 2.1 List grouped likes and reposts by their latest admitted one, with up to 3 accounts and the count; verify with tests for every scenario of `graph/inbox-reactions` about grouping, places, mutes, blocks and audiences, and a parity test that the count equals the subject's own like count less muted givers.
- [x] 2.2 List quotes, follows, approvals and joins; verify with tests for both follow policies, a policy that changes, a quote the athlete may not see, a copy kept to Only me, and that nothing of the copy is served.
- [x] 2.3 Leave likes and reposts out of the count, and the new kinds out for an app without the token; verify with route tests that such an app's list, count and `any` are what they were, that list and count agree over a mixed set, and that a quote with a mention still reaches it as the mention.
- [x] 2.4 Measure on Postgres with 50,000 likes, 3,000 of them on one ride, and note the plans in `docs/perf/appview-read-path.md`; verify both queries answer in under 100 ms, or apply the limit in design's Risks and note it.

## 3. People items: the Inbox page (brief, `graph/people-inbox`)

- [x] 3.1 Send the token, list each group once across pages, and open each kind; verify with repository tests for a row that moves between pages and presenter tests for each kind's destination and for seeing a list where only a like is new.
- [x] 3.2 Rename the section Latest and add the words to `InboxTexts`, `strings.xml` and the iOS catalog: each reason, one and several people, what was liked, the empty line and the spoken sentence; verify with contract tests, including counts of 1, 2 and 100 and an account with no name.
- [x] 3.3 Draw the rows in Compose; verify with UI tests for semantics, large text and a long name, `ContentLoadingConformanceTest`, and screenshots of each kind, light and dark, each looked at.
- [x] 3.4 Draw them natively on iOS; verify with Swift tests for labels, snapshots, and the simulator on an iPhone.
- [x] 3.5 Show the profile's entry while anything is listed, with no number for likes alone; verify with presenter tests for the changed `graph/people-inbox` scenarios and a shell test that likes alone don't mark You.

## 4. People items: together

- [x] 4.1 On the local stack with alice, bob and a third account, on Android, web and iOS: a like, a second like, one taken back, a repost, a quote, a follow, following again, an approval and a joined invite; verify each against its scenario and note what was run.
  - Run on 2026-12-25 with three new accounts (`ina1`, `inb1`, `inc1`) in place of alice and bob: the first signed in on an Android emulator, Chrome and an iPhone simulator at once, the others acting through their PDS. The invite was sent from the Android app and accepted by writing the copy. Each scenario showed as specified on all three, except that two likes in one row were seen on web alone (two reposts in one row on all three), and that the joined row and a repost go when taken back was checked on the server alone.
- [x] 4.2 Run the atproto-guidelines-review skill and the lexicon-auditor; verify each finding is fixed or answered.

## 5. Club updates: storage (design D6, D7)

- [x] 5.1 Add the migration (`inbox_event_updates`, `club_rsvps.waiting`) and write rows when an event is cancelled or its time changes; verify with indexer tests for each answer, a first index, a second move, a move and then a cancellation, another edit, an event already over, and an event dropped and read again.
- [x] 5.2 Work the waitlist out again after every change that can move it, and write a row for whoever got a place; verify with tests for an answer changed or deleted, a cap raised, removed or lowered, details deleted, a member leaving, removed, banned or deleted, a member's own change, and that `waiting` matches the event page after each.
- [x] 5.3 Fill `waiting` at start-up for upcoming events with a cap, writing no rows; verify with a test.
- [x] 5.4 Drop rows with the event, its space, the membership, the club and the account, and add the table and the column to `privacy-model.md` and `appview.md`; verify with `AccountDeletionTest` and the club space tests.

## 6. Club updates: serving (design D5, D6, D8, D9)

- [x] 6.1 With the lexicon-change skill, add `clubs` to the first page, `waitingClubs` to the count, and the `inbox-clubs` token; verify with the mirror test, `lintLexicons`, and route tests that an app without the token sees no change.
- [x] 6.2 Serve event updates, a series as one, and approved clubs, and count them; verify with tests for every scenario of `clubs/club-updates`, among them an answer changed since, an event un-cancelled, its end passing, a club taken down, a membership confirmed elsewhere, and list and count agreeing.

## 7. Club updates: the Inbox page

- [x] 7.1 Extend `InboxState`, `InboxPresenter` and `InboxCount` with Your clubs, its waiting cards and its place in the seen time; verify with presenter tests for the order, the lead, a failure shown once, a card gone at once after Open, and a seen time later than Latest's newest item.
- [x] 7.2 Add the words, with days and times in the event's zone as the event page has them; verify with contract tests for each change, a series of 2 and of 5, and another time zone.
- [x] 7.3 Draw the section in Compose: the card with Open, the rows with the club's square picture and the event's status badge, and folding past three; verify with UI tests, screenshots, light and dark, and `ContentLoadingConformanceTest`.
- [x] 7.4 Draw it natively on iOS; verify with Swift tests, snapshots, and the simulator on an iPhone and an iPad.
  - Checked on an iPad simulator (iOS 26.0) on 2026-12-26 against the local stack, upright and on its side, light and dark: the card, the three kinds of row, the series as one, the fold, a cancelled event opened and left again, and the card and its count gone at once after Open.

## 8. Integration

- [x] 8.1 On the local stack with a club of three members and a cap of 1: cancel, move, "this and following", a place opening, and an approved request, on Android, web and iOS; verify each against its scenario and note what was run.
  - Run on 2026-12-25 with `ina1` as the member, `inb1` and `inc1` (the founder) acting through their PDS (`ClubUpdatesLiveTest`): each change was served to the member and to nobody else. Signed in as `ina1`, the Android emulator, Chrome and an iPhone simulator each showed the card, the rows, the badges and the fold, opened a changed event and came back, and dropped the card and its count at once after Open. On Android and the web the opened club's feed failed until Retry, since the page asks for it before the AppView has read the confirmation; that was so before this change. Fixed since (`ClubLoad.kt`): the page confirms, then waits for the AppView to count the member before it reads what only members may. Checked again on the web with a newly approved club.
- [x] 8.2 Run the atproto-guidelines-review skill over the club updates; verify each finding is fixed or answered.
  - No findings.
- [x] 8.3 Run the Impeccable finish review against the Inbox brief, write its verdict into the brief, and add the grouped row and Your clubs to DESIGN.md; verify the brief holds the verdict.
- [x] 8.4 Run `./gradlew check` and `scripts/ios-test.sh`; verify both pass.

## Workflow follow-up

- Deploy the AppView before the clients' release.
- Archive with `openspec-archive-change` once merged.
