# Tasks

## 1. The two unknowns on iOS, proved first (design D9, D10)

- [x] 1.1 Spike `CursorTextField` as a description inside the activity form's `Form`: growing with its text, its line kept above a list of four and a half rows and the keyboard, in a strip that folds and in a sheet, on the iOS 18.4 and 26.0 simulators, on an iPhone upright and on its side. Verify by writing the outcome into design D9. Stop and ask if the form jumps or the cursor's line can't be kept in view.
- [x] 1.2 Spike finding where two lines of a `Text` are cut: at every text size, with emoji and accents, and with a mention across the cut. Verify by writing the outcome into design D10. Stop and ask if what is found and what is drawn disagree.

## 2. Lexicons (design D1, D6, D7)

- [x] 2.1 With the lexicon-change skill, add the facets of D1 to the five records and their views (`activityView`, `postView`, `quotedPostView`, `trailReportView`, `siteReportView`, `profileView`), at most 20 each, and `descriptionFacets` to `DetailCategory.CORE_RECORD_FIELDS`; verify with `lintLexicons`, `:core-lexicon:jvmTest` (`LexiconMirrorTest`), and serialization tests for each record with both kinds of mention and with none.
- [x] 2.2 Make `subject` optional on `feed.getMentionSuggestions` and add `mentioned` and the role `partner`; verify with the mirror test, and that a request as today's clients send it reads and answers the same.
- [x] 2.3 Add `text`, `reportSubject` and `profileSubject` to `notification.listNotifications#item`, make `comment` optional, and add `ClientFeatures.TEXT_MENTIONS`; verify with the mirror test and by decoding a page of comments with the client's class from before this change.
- [x] 2.4 Add the function that trims and cuts a text with its facets (D2) to `app/Mentions.kt`, and put `publishedDescription` over it; verify with common tests over blanks before the text, emoji, a cut inside a mention, a cut right after one, and a text of blanks.

## 3. Storing and serving the texts' mentions (design D2, D3, D4)

- [x] 3.1 Add the migration (the next free version, `V142` today) with the facet columns, and index posts, both kinds of report and bios through the shared trimming; verify with indexer tests from the repo and a tier space, a rewrite that drops the mentions, a deleted profile, a waiting copy that takes over, and a repo reindex.
- [x] 3.2 Trim a stored description with its facets in `ActivityIndex`; verify with a 1,200-emoji description whose mention sits across the cut.
- [x] 3.3 Serve `descriptionFacets` on `activityView` and take the stored ones out of `record` for everyone but its author, through one function for `hydrate`, members and import cards; verify with a test over every query that serves an activity's record, for the author, a follower, someone the mentioned person blocks, and signed out.
- [x] 3.4 Serve the facets of posts, quoted posts, reports, the newest note of each kind of conditions, and profiles; verify with tests for a refused mention, a block, a signed-out reader and a place taken down in each, and a read-path test that the number of queries doesn't grow with the texts on a page.
- [x] 3.5 Update `privacy-model.md`, `appview-visibility.md` and the privacy page's draft: which texts hold mentions, and that the stored ones go to the author alone; verify by reading them against the code.

## 4. Suggestions (design D7)

- [x] 4.1 Answer without a subject: matches as today with `within` against the caller, no roles, no `onSubject`, no distance, and nothing when `q` is empty too; verify with tests for each, and that today's answers with a subject don't change.
- [x] 4.2 Add `mentioned`: those accounts alone with their `within`, leaving out any not shown to the caller; verify with tests for each audience, a block either way, more than 20, and an account that is gone.
- [x] 4.3 Suggest the people on the caller's own activity as `partner`, before its commenters; verify with tests for a matched pair, an accepted invite, a partner who doesn't admit the caller, and someone else's activity, where nobody has the role.

## 5. The Inbox on the server (design D5, D6)

- [x] 5.1 Add `text_kind` to `inbox_items` and write rows for each text with its places: kept on a rewrite, the time of the edit for a name added later, the 7-day rule for a text first held; verify with tests for every scenario of "A mention in a text is announced once", and one for a repo reindex.
- [x] 5.2 Keep rows while any copy of the record is held, give a combined activity's its members' places, and delete them with the last copy, the space and either account; verify with tests for a move each way, a combine and a split, and `AccountDeletionTest`.
- [x] 5.3 Judge texts beside comments in `api/Inbox.kt` and merge the two by place; verify with tests for every scenario of "A mention in a text is listed to who may read it", a parity test for each kind of text against the query its own page uses, and a paging test over both kinds with unreadable rows between.
- [x] 5.4 Serve `text` and its subject, and list and count texts only for a client that sends `text-mentions`; verify with route tests with and without the header, where list and count agree in both.
- [x] 5.5 Check the plans on Postgres for an athlete with 50,000 rows of both kinds, as `docs/perf/appview-read-path.md` describes, and note them there; verify that list and count answer in under 100 ms and that an Inbox of comments alone costs what it did.
- [x] 5.6 Add the texts' rows and rules to the Inbox's part of `privacy-model.md` and to `appview.md`; verify by reading them against `index/InboxIndex.kt` and `api/Inbox.kt`.

## 6. The client's data (design D3, D8, D13)

- [x] 6.1 Carry facets through `ActivityDraft`, `ActivityEdit`, `ActivityManager.edit`, `ActivityCombiner` and `keptFrom`, always with the description; verify with jvm tests for a new activity at each visibility, two offline edits, an edit of the photos alone, a combine, a rebuild, and a visibility change.
- [x] 6.2 Lay a rewritten activity's own mentions over its view, and drop the overlay when the AppView serves the record; verify with a `LocalRewrites` test in which a mention is refused, so the served field and the record differ.
- [x] 6.3 Save the bio and its facets as a pair in `ProfileRepository`, over the served profile and in the queued one; verify with tests for a bio changed on two devices, a save of the name alone, and an overlay that goes once the text matches.
- [x] 6.4 Carry facets through `PostShare`, `QuotePosts`, `TrailReports` and `SiteReports`, their local overlays included; verify with jvm tests for the bytes in each record, a post moved to another audience, and a report whose photo is removed.
- [x] 6.5 Test that `FormyProjection`'s record and a Bluesky post's card hold the words alone (D13).
- [x] 6.6 Add the calls without a subject and with `mentioned`, falling back to no subject when the activity isn't known yet, to `FeedRepository`, and the new item to `InboxRepository`; verify with jvm tests, one of them a permission set from before this change that is refused nothing.

## 7. Shared presenters and words (design D7, D8, D11, D12)

- [x] 7.1 Fill `MentionComposer` from saved text, and look up who is mentioned in it; verify with presenter tests for each scenario of "Editing a saved text keeps its mentions", a failed lookup, and a restored screen.
- [x] 7.2 Wire it into `DetailsForm` for Edit, manual entry, import and Record's finish; verify with presenter tests for each, among them that an unsaved activity's calls hold no subject and no position, and that nothing in a file's notes becomes a mention.
- [x] 7.3 Wire it into Edit profile, the name proposal's post, the quote sheet and both report sheets, and leave it out of onboarding's bio; verify with presenter tests for each.
- [x] 7.4 Add the words: "Rode with you" in each sport's own verb, the line under the audience choices for one and for several, and the Inbox's places, in `strings.xml` and the iOS catalog (`generateIosResources`); verify with text tests and `SharedTextNamesTest`.
- [x] 7.5 Work out both lines about who won't see it as the audience and the text change; verify with presenter tests for each scenario of `feed/activity-visibility`'s new requirement, a quote, a bio, a report, and a block, which shows nothing.
- [x] 7.6 Add `MentionText.around` for the Inbox's words; verify with tests for a name at the start, in the middle and at the end, one long word before it, emoji, and two mentions of the same person.
- [x] 7.7 Give the Inbox its new rows and where each opens, and `TrailReportsScreen` and `SiteReportsScreen` their optional report with its link; verify with presenter tests for each kind, for a report on the third page and one that is gone, and with `LinkRoundTripTest`, `LinkCoverageTest` and `ManifestLinksTest`.
- [x] 7.8 Add samples to `:app-fixtures`: a form with the list open, both lines, a card, post, bio, report and quote with mentions, and the Inbox's new rows; verify `ContentLoadingConformanceTest` and the fixtures' tests pass.
- [x] 7.9 Build the list of a crag's or spot's reports and its photo viewer (D12) over the trail reports page, in Compose and SwiftUI, opened from the Conditions card, the Inbox and its link; verify with presenter tests for each scenario of `sites/crags`' new requirement, screenshots and snapshots of a crag's and a spot's, and in the app.
  - Run: on the iOS app as alice with a test surf spot: from the card, a link and the Inbox, and a photo. Not run live: a crag, and Android, desktop and web signed in, seen in tests and screenshots only.

## 8. Compose (design D9, D10, D11)

- [x] 8.1 Host the list at the foot of a page's and a sheet's content over the save bar, and keep the cursor's line above it; verify with UI tests that nothing in the form changes size, that the save bar comes back, and that a short window shows at least one whole row.
- [x] 8.2 Hang the list from the field on desktop and web, above it when there is no room below, with the comments' keys; verify with UI tests under the desktop platform, one of them that Enter makes a new line once the list is closed.
- [x] 8.3 Color the mentions in every one of these fields, and add the two lines about who won't see it; verify with UI tests on Edit, the quote sheet and Edit profile.
- [x] 8.4 Draw links in the activity page, the post card and page, the bio and an open report, and colour alone in the feed card, the quoted post and the Conditions card, plain where the cut runs through; verify with UI tests that a link opens its page and that the rest of each still does what it did.
- [x] 8.5 Give the lists, links and rows their semantics; verify with semantics tests and with TalkBack on the emulator.
- [x] 8.6 Add screenshot previews for the new samples, light, dark, large text and wide, and update the references; look at every changed one before keeping it, and verify `testDebugScreenshotTestDefaultTestSuite` passes.

## 9. iOS (design D9, D10, D11)

- [ ] 9.1 Use `CursorTextField` and `mentionList` in the activity form, Edit profile, and the post, quote and report sheets, with the two lines; verify in the simulator on a small and a large iPhone, on its side, and on an iPad.
  - Run: on an iPhone 17 (26.x) upright and on its side. Not run live: a small iPhone and an iPad, seen only in the snapshots (375 by 330, 430 by 932 and 1180 by 820). Left for `mentions-in-clubs`, which tries its own forms and these on both.
- [x] 9.2 Draw links and colour as in 8.4, and the Inbox's new rows; verify with Swift tests for the ranges and the cut, and in the simulator that each kind opens its page.
- [x] 9.3 Give them their accessibility; verify with the accessibility label tests and VoiceOver's order in `inspect`.
- [x] 9.4 Add snapshot tests for the new samples, light and dark; look at each before keeping it, and verify `scripts/ios-test.sh` passes.

## 10. Integration

- [x] 10.1 On the local stack with alice, bob and a third account, on Android, web and iOS: mention a person and a trail in each of the texts and open both; edit around a mention offline; narrow a ride with someone in it and read both lines; check each mention's Inbox row and where it opens; add a name to an old ride; read each signed out; and run a client from before this change against the new AppView. Verify each against its scenario, that nobody is asked to sign in again, and note what was run.
  - Run: the API end to end with alice, bob and carol, signed out and as a client without `text-mentions`; the web app; the iOS app as alice, with each kind's Inbox row and the page it opens; the Android form with the samples, by TalkBack too. The Android app signed in as alice: a description, a quote, the bio and a trail report, both lines, the Inbox rows and where they open, a ride saved offline and a save the connection stopped. That run found the two faults of D8 and D9, fixed and run again. Not run live on Android: a crag's or spot's report, whose sheet is the trail report's.
- [x] 10.2 Run the atproto-guidelines-review skill and the lexicon-auditor over the change; verify each finding is fixed or answered.
- [x] 10.3 Run the Impeccable finish review against the surface brief, write its verdict into the brief, correct the brief's line about a pick at the limit (D8), and add the list in a form, coloured mentions in cut text and the line under the audience choices to DESIGN.md; verify the brief holds the verdict.
- [x] 10.4 Run `./gradlew check` and `scripts/ios-test.sh`; verify both pass.

## Workflow follow-up

- Deploy the AppView before the clients' release. No permission set changes.
- Archive with `openspec-archive-change` once merged, before `mentions-in-clubs` writes its specs against these.
