# Tasks

## 1. Lexicons (design D3, D4)

- [x] 1.1 With the lexicon-change skill, add the `notification` namespace to the generated ones: the `seen` record, `listNotifications` with its item, its open `reason` and its open union of subjects, and `getUnreadCount`; verify with the mirror test, `LexiconGuidelinesTest`, `LexiconReuseTest` and `lintLexicons`.
- [x] 1.2 Add the `seen` collection to `space/athlete.json` with its description and to `AppCollections`, its `GrantFeature` so Account names what is missing, and the record and both methods to `authAthlete` and `ATHLETE_APPVIEW_METHODS`; verify with `PermissionSetCoverageTest`, `ScopeBreadthTest` and the scope tests.

## 2. Storing items (design D1, D4, D10)

- [x] 2.1 Add the migration (`inbox_items`, `inbox_seen`) and write an athlete's rows with each comment on activities, posts and club threads; verify with indexer tests over the repo, the `interactions` space and a discussion space: a mention, a reply, a comment on their own, all three at once, the writer left out, a reply before its parent, a late comment's place, and a comment written again keeping its place.
- [x] 2.2 Drop rows with the comment, the account they are for, the space and the thread, through one function for every place that deletes comments; verify with `AccountDeletionTest`, the space deletion tests and a repo reindex that leaves places as they were.
- [x] 2.3 Index `notification.seen` through a `SELF_PREFS` entry, from `self` only; verify with tests for a put, a delete, the wrong space, the repo and the wrong rkey.
- [x] 2.4 Add the backfill at start-up, in batches and safe to stop and start again; verify with a test over comments indexed before the table, and time it over a copy of 100,000 comments on the local Postgres.

## 3. Serving them (design D2, D3)

- [x] 3.1 Add `api/Inbox.kt` with the one condition for list and count, and the reason; verify with tests for every scenario of `graph/inbox-updates` from "What reaches the Inbox" to "Newest first", a parity test against `getComments` (a comment is listed exactly when the viewer can read it there) and one against `MentionRule`.
- [x] 3.2 Serve what an item is on: the title or type and whose, the post, the discussion and its club, at the detail the viewer may see; verify with tests for an untitled activity, a post, a discussion, and an unknown account.
- [x] 3.3 Add both routes with service auth, paging, `seenAt` against the record, the 30 days and the cap of 100; verify with route tests, a paging test with unreadable rows between readable ones, and a test that count and list agree over a mixed set.
- [x] 3.4 Check the plans on Postgres for an athlete with 50,000 rows, most of them unreadable, as `docs/perf/appview-read-path.md` describes, and note them there; verify that both answer in under 100 ms and that the number of queries doesn't grow with the page.
- [x] 3.5 Add the items, the seen time, and that `seenAt` isn't logged to `privacy-model.md`, `appview.md` and `appview-visibility.md`, and to the privacy page's draft; verify by reading them against `api/Inbox.kt`.

## 4. The client's data (design D4, D5, D6)

- [x] 4.1 Add `:core-data-inbox` (settings, `DomainLayersTest`, `CLAUDE.md`'s layer list) with `InboxRepository`: pages, the count, and the device's `seenAt` in Room with its migration; verify with jvm tests, one a failed list and one an account signed out and in again.
- [x] 4.2 Write the record through the outbox with its own merge (the later time wins, nothing sent when it already does), hidden from Uploads; verify with tests for an old change arriving late, two devices at once, offline, no record yet, and a session without the grant that sends nothing. Tell a refused permission for either query apart from a failure; verify with `FakeAthletePds` signed in with an older set.
- [x] 4.3 Add `InboxCount` with waiting and new, move the profile's four counts into it, and change it at once on an answer or on seen; verify with tests for each part failing alone and for the numbers in the `people-inbox` scenarios.
- [x] 4.4 Run it from `SessionRunner`, on return to the foreground and every 5 minutes, with `App` telling the host about the foreground on Android, desktop and web; verify with virtual-time tests that it stops in the background and reads at once on return.

## 5. Opening at one comment (design D8)

- [x] 5.1 Give `CommentsScreen` and `ClubThreadScreen` their optional comment and its link both ways, in `:app-links` with samples and Android's manifest prefixes; verify with `LinkRoundTripTest`, `LinkCoverageTest` and `ManifestLinksTest`.
- [x] 5.2 Load up to the comment in both presenters, land once, and say when it isn't there; verify with presenter tests for the first page, the third page, a reply past the first ones, a deleted one, a failed page on the way and Retry, and coming back.
- [x] 5.3 Scroll, highlight and move the accessibility focus in Compose and in SwiftUI, with reduced motion; verify with UI tests, a Swift test for the row's index, and both on a device with a 150-comment ride, noting how long it takes to open. *Opening comment 150 of 150 on the local stack: about 0.7 s on the Pixel 10 Pro emulator, about 2 s on the iPhone 17 simulator, over half of it the system list laying out its rows, behind the page's spinner.*

## 6. The Inbox page (design D7)

- [x] 6.1 Extend `InboxState` and `InboxPresenter` with the list, the lead's two numbers, the folded sections, seen, and the one sign-in-again notice; verify with presenter tests for every scenario of "Opening the Inbox makes items seen", "A session from before this list" and "The Inbox leads with what's waiting".
- [x] 6.2 Add `InboxTexts` (reasons, an unknown one, where, the lead, the screen reader's sentence, the empty line) with strings in `strings.xml` and the iOS catalog, and drop the bar's subtitle; verify with contract tests and `SharedTextNamesTest` or the feature's own.
- [x] 6.3 Draw the lead, the rows, the order and Show all in Compose, with the new dot from the clubs' list moved to `:ui-designsystem`; verify with UI tests for order, semantics, large text and the row opening its comment, and `ContentLoadingConformanceTest`.
- [ ] 6.4 Draw the same natively on iOS; verify with Swift tests for labels and in the simulator on an iPhone and an iPad. *Done but for the live iPad: checked in the simulator on an iPhone, and at iPad size in snapshots only, since the iPad simulator wasn't allowed.*
- [x] 6.5 Add samples (waiting and new, only new, nothing, first load, failed list, older sign-in, eight requests, each kind of subject), screenshots and snapshots, light and dark; look at each before keeping it, and verify both suites pass. *Both suites pass; each picture looked at.*

## 7. The profile's entry and the mark on You (design D6, D9)

- [x] 7.1 Take the profile's entry from `InboxCount`, shown also when anything has been listed, and remove its own reads; verify with presenter tests for each scenario of "One Inbox entry" and "When the Inbox entry shows".
- [x] 7.2 Mark You on Android's bar and rail, the web's header (its menu in a narrow window), and desktop's two panels, with its spoken count; verify with shell UI tests, screenshots, and `BrandSchemeContrastTest` with the dot's pair added.
- [x] 7.3 Badge the You tab and the iPad's sidebar row on iOS; verify with shell snapshots and VoiceOver's text in `inspect`. *Shell snapshots for the phone's tabs and the iPad's sidebar; VoiceOver's text read on an iPhone.*

## 8. Integration

- [x] 8.1 On the local stack with alice, bob and a third account, on Android, web and iOS: a comment, a reply and a mention each reach the Inbox and open in place; one on a ride the athlete can't see doesn't, and does once they are let in; a mute, a delete and a hide each remove one; reading on one device clears the other; a session from before the change, of each kind, still answers its requests and asks once. Verify each against its scenario, and note what was run. *Run Dec 23, 2026 against this branch's AppView. **Server, over HTTP:** 21 scenarios with alice, mia, dana and noa: a comment, a reply and a mention each reach the right athlete and no one else; a mention on a Followers ride doesn't reach someone who doesn't follow, does once they do and goes when they unfollow; mute, unmute, hide and delete; the count equal to the list; seen on one device clearing another; 401 signed out. **Android** (noa): the dot, the profile's number, paging, each kind opened in place, a reply inside its thread, hide, delete, mute and unmute. **Web** (mia): the mark, the rows, a reply at its own address, and Back. **iPhone** (alice): the badge, the rows as one label each, pull to refresh, and opening in place. **Older sign-ins** (dana, on Android, each older permission set published in turn): the kind that may not read still answered a follow request, with one notice and no failure; the kind that may read but not save listed them and kept new on that phone. The iPad was checked by snapshots only, not in a running app.*
- [x] 8.2 Run the atproto-guidelines-review skill and the lexicon-auditor over the change; verify each finding is fixed or answered.
- [x] 8.3 Run the Impeccable finish review against the Inbox brief, write its verdict into the brief, and add the list row, the lead's two numbers and the mark on You to DESIGN.md; verify the brief holds the verdict. *Verdict: fix first; its six fixes are made and listed in the brief, and `design-full.md` and `design.json` describe the row, the lead, the landing and the mark.*
- [x] 8.4 Run `./gradlew check` and `scripts/ios-test.sh`; verify both pass. *Both pass (December 24, 2026): `check` in 5 min 52 s, 759 Swift tests in 6 min 49 s.*

## Workflow follow-up

- Publish the updated permission set with the AppView's deploy, before the clients' release.
- Archive with `openspec-archive-change` once merged, before `mentions-in-posts-and-reports` or `mentions-in-clubs` writes its specs against these.
