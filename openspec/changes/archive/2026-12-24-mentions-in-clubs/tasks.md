# Tasks

## 1. Lexicons (design D2, D5, D8)

- [x] 1.1 With the lexicon-change skill, add `descriptionFacets` (at most 20) and `descriptionSha256` to `club.profile`, `descriptionFacets` to `clubView`, and a limit and a new description to `club.thread`'s `facets`; verify with `lintLexicons`, `:core-lexicon:jvmTest` (`LexiconMirrorTest`) and serialization tests with both kinds of mention, and that a profile without the fields reads as before.
- [x] 1.2 Let `feed.getMentionSuggestions` take a thread as `subject`, and add `club`, `clubText`, `notMember` and the four roles; verify with the mirror test, and that a request as today's clients send it reads and answers the same.
- [x] 1.3 Add `clubSubject` to `notification.listNotifications#item` and `ClientFeatures.CLUB_MENTIONS`; verify with the mirror test and by decoding a page of today's items with the client's class from before this change.

## 2. The rule, and what is served (design D1, D2, D3, D4)

- [x] 2.1 Give `WrittenText` its club and `MentionRule` the clubmates' reason; verify with tests for every scenario of "Clubmates may mention each other in their club" and "A club may mention its members", a lone membership and a lone confirmation, and that texts outside clubs are judged as before.
- [x] 2.2 Serve mentions in threads, in the list's cut text and in comments on threads through `servedMentions`; verify with tests for a cut inside a mention, a thread taken down, a block, a member who left, and a read-path test that the number of queries doesn't grow with the threads on a page.
- [x] 2.3 Add `V143` (the next free version today) with the profile's two columns, when the profile was made, and `inbox_items.club_did`, and index the two fields; verify with indexer tests for the records arriving in either order, an about rewritten by another app and put back, a deleted profile and a dropped space, and with the migration tests.
- [x] 2.4 Serve `clubView.descriptionFacets` by reader (D3); verify with a test that goes through every kind of reader (member, signed-in and signed-out non-member, blocked) against every kind of account (Public, organization, listed, unlisted, not a member, left, banned) in Public, Unlisted and Private clubs with the members shown and not, and that the answers for an unlisted member and for someone who left are equal byte for byte.
- [x] 2.5 Update `privacy-model.md`, `appview-visibility.md` and the privacy page's draft: which club texts hold mentions, who is served them, and what a club's record at its host can tell; verify by reading them against the code.

## 3. Suggestions (design D5, D6)

- [x] 3.1 Answer for a comment on a thread and for a new thread: members by what's typed, then two outsiders with `notMember`, then places, and with nothing typed the conversation or those who run the club; verify with tests for every scenario of the three requirements about clubs' lists, a caller who may not read the discussions, a role the app doesn't know, and that `within` and `refusedBy` are absent.
- [x] 3.2 Answer for a description, with a club and for Create club; verify with tests for a member, a Public account, an organization, someone who is neither, a caller who is only a member, and that a listed and an unlisted member give the same answer.
- [x] 3.3 Check the plans on Postgres for a club of 5,000 members among 100,000 accounts and note them in `docs/perf/appview-read-path.md`; verify that a letter answers in under 100 ms.

## 4. The Inbox on the server (design D7, D8)

- [x] 4.1 Write `club_did` with every row of a club's text, and rows for threads; verify with tests for a thread, a rewrite, a deleted thread, a dropped space, `AccountDeletionTest`, and rows from before `V143`.
- [x] 4.2 Write rows for a club's description from either record; verify with tests for both orders, an edit of another word, a name added and taken out, a new photo, a club first held now, and a save whose second half never arrives.
- [x] 4.3 Admit and judge them in `api/Inbox.kt`: clubmates and the club as writers, mentions in comments on threads, threads and descriptions; verify with tests for every scenario of "Mentions in a club reach only those who may read them" and "A club's mention is the club's", and a parity test against the thread's and the club's own queries.
- [x] 4.4 Serve the two new items and list and count them only for a client that sends `club-mentions`; verify with route tests for no feature, `text-mentions` alone and both, where list and count agree in each.
- [x] 4.5 Run the Inbox of the AppView from before this change against a `V143` database that holds the new kinds; verify that list and count answer, without them.
- [x] 4.6 Check the plans on Postgres for an athlete with 50,000 rows and 20 clubs, and a thread page of 50 comments with mentions; verify that list and count answer in under 100 ms and note them in `docs/perf/appview-read-path.md`.
- [x] 4.7 Add the rows and rules to the Inbox's part of `privacy-model.md` and to `appview.md`; verify by reading them against the code.

## 5. The client's data (design D2, D9)

- [x] 5.1 Carry facets through `ClubDiscussionRepository.postThread` with `publishedText`, into the record and the pending view; verify with jvm tests for blanks before the text, a thread posted offline and sent later, and a refused post.
- [x] 5.2 Fill and save a description with its mentions: the hash in the profile, facets dropped when it doesn't match, both kept by the profile's other writes; verify with `ClubRepository` tests for each scenario of "A club's description takes mentions" that is about saving, a change of visibility, and a description another app rewrote.
- [x] 5.3 Write the about again when a creation that failed partway is retried; verify with tests for a description edited in between, one that was never taken, and one longer than what the host takes at creation.
- [x] 5.4 Add the suggestion calls for a thread, a new thread and a description to the repositories; verify that what is typed is neither logged nor kept.

## 6. Presenters (design D9, D10, D11, D12)

- [x] 6.1 Give New thread, the thread page's comment field, Create club and Edit club their composers, with the rows' words for roles and "Not in …"; verify with presenter tests for each, replacing `aThreadsFieldTakesNoMentions`, for a refused post, and for a restored screen.
- [x] 6.2 Work out the line under the description; verify with tests for each scenario of "The writer is told that anyone can read it", and that nothing is asked of the server for it.
- [x] 6.3 Hand the thread, its row in the list, and About their mentions as state; verify with tests for a cut text and for choosing a person and a place.
- [x] 6.4 Give the Inbox's row its parts, the club as writer and the two subjects, and send `club-mentions`; open a thread, and a club on About with `ClubScreen`'s tab and the `/about` link; verify with presenter, `InboxTexts` and link tests, both ways.
- [x] 6.5 Add the setting's line about clubs; verify with the settings test.

## 7. Compose (Android, desktop, web)

- [x] 7.1 Put the list in the New thread sheet, the thread's comment field and the club forms, with the dimmed row for someone outside the club and the line under the description; verify with UI tests, by keyboard on desktop, and by TalkBack's labels.
- [x] 7.2 Draw links on the thread page, in its comments and on About, colour in the list of threads, and the Inbox's rows with the club's square picture, the title cut first and wrapping at large text; verify with UI tests at 320 dp and at the largest text size.
- [x] 7.3 Add sample states and screenshots, light and dark; look at each before keeping it, and verify the screenshot suite passes.

## 8. iOS

- [x] 8.1 Use `CursorTextField` or `MentionField` and `mentionList` in the thread sheet, the thread page, `CreateClubView` and Edit club, with the line; verify in the simulator upright and on its side.
- [x] 8.2 Draw links, colour and the Inbox's rows as in 7.2, with their accessibility; verify with Swift tests and in the simulator that each opens its page.
- [x] 8.3 Add snapshot tests for the new samples, light and dark; look at each before keeping it, and verify `scripts/ios-test.sh` passes.
- [x] 8.4 Try every form that takes mentions, those of `mentions-in-posts-and-reports` (its 9.1: the activity form, Edit profile, and the post, quote and report sheets) and those of 8.1, live on a small iPhone and on an iPad; verify that the line being written stays in view, a pick lands and the save bar comes back in each. Delete the simulators made for it.
  - Run: each form passed on both an iPhone SE size (375 by 667) and an iPad: a new thread, a thread's reply, the activity form, Edit profile, Create club, Edit club, the trail report, the post's text in Propose a name, and the quote sheet. Threads and replies were posted; the others were cancelled.
  - Not run live: a crag's or water spot's report, which is the trail report's own sheet (`TrailReportSheetView`), and saving Edit club from a phone, since the local group host (0.16.0) refuses the app's return address when signing in as an existing club.

## 9. Integration

- [x] 9.1 On the local stack with a club of alice, bob and a third account who follow nobody, and a fourth outside it, on Android, web and iOS: mention each other in a thread and a comment and open each from the Inbox; mention a member, an organization and a trail in the description; read the club as a non-member, listed and unlisted, and signed out; leave the club and rejoin; ban the writer; edit the description through the group host alone; and run a client from before this change. Verify each against its scenario, that nobody is asked to sign in again, and note what was run.
  - Run so far: the API with alice, bob, carol and dave: what an @ offers in a new thread, a comment and a description, and to whom it refuses to answer; who sees which names in a thread, its comments and the description; the Inbox, and a client from before this change; leaving and rejoining. The iOS app as alice: a club made and its description edited with a member and a trail, and the Inbox row that opens its thread. The ban of bob from the iOS app, against the real group host: bob is out, reads no thread and is told of the ban, the description's link to bob is gone, and a new request of bob's waits marked Banned. The web and Android apps as alice: a thread with a member and a trail, someone outside the club listed dimmed, a comment, carol's mention opened from the Inbox, and a club's description written, saved and read. An organization in the description, saved from the web: a link to a member, to someone outside and signed out, in its Inbox, and plain once it is no organization. The description edited in the group host's own console: every mention in it gone at once, from the page and from dana's Inbox. On Android the club was made there, since the group host (0.16.0) can't send a phone back from signing in as a club that exists: it refuses the app's redirect (`com.scottolcott.appview-dev:/oauth/callback`) as no valid URI. Found and fixed on the way: Android closed when a section shut over a field that was still scrolling into view (`FootCover.kt`, `StaysClearOfBarsTest`).
- [x] 9.2 Run the atproto-guidelines-review skill and the lexicon-auditor over the change; verify each finding is fixed or answered.
- [x] 9.3 Run the Impeccable finish review against the surface brief, write its verdict into the brief, and add the club's list, its Inbox row and the line under the description to DESIGN.md; verify the brief holds the verdict.
- [x] 9.4 Run `./gradlew check` and `scripts/ios-test.sh`; verify both pass.

## Workflow follow-up

- Deploy the AppView before the clients' release. No permission set changes.
- Archive with `openspec-archive-change` once merged.
