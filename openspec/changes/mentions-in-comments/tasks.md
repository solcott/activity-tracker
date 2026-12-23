# Tasks

## 1. The cursor, proved first (design D7)

- [ ] 1.1 Spike the iOS field: SwiftUI's `TextField(text:selection:)` in the comment composer, multi-line, reporting a UTF-16 cursor and taking one back, with emoji, accents, dictation and a hardware keyboard, on the iOS 18.0 and current simulators. Verify by writing the outcome into design D7: SwiftUI's selection kept, or a `UITextView` behind `TextFieldModel`. Stop and ask if neither holds.
- [ ] 1.2 Add to `:core-textfield` a common way to read the cursor and to replace a range and place the cursor after it (Compose's own state elsewhere, the cursor's offset held by iOS's `TextFieldState` and its saver); verify with `:core-textfield` jvm and `iosSimulatorArm64` tests over emoji and accented text.
- [ ] 1.3 Carry the cursor through `TextFieldModel` and `AppTextField` both ways, leaving fields that don't ask for it as they are; verify with `TextFieldModel` Swift tests for each scenario of `dev/ios-swift-interop`, the existing field tests, and the Swift export stub check. Update `ios.md`.
- [ ] 1.4 Confirm that Compose's output transformation can style a range of a field on Android, desktop and web; verify with a jvm UI test that a styled range keeps the text and the cursor.

## 2. Lexicons (design D1, D2, D4)

- [ ] 2.1 With the lexicon-change skill, add `app.activitytracker.richtext.facet` (`#place`), `facets` (at most 20) on `feed.comment` and `feed.defs#commentView`, and `mentionPolicy` with `actor.defs#mentionPolicy` on `actor.profile`; put `richtext` in the generated namespaces and its place feature's helpers in `app/Mentions.kt`. Verify with `lintLexicons`, `:core-lexicon:jvmTest` (`LexiconMirrorTest`), serialization tests for a comment with both kinds of mention and with none, and `generateLexiconDetektTypes`.
- [ ] 2.2 Add the query `feed.getMentionSuggestions` with its people (`role`, `refusedBy`, `within`) and places (`path`, `segment` or `site`, `onSubject`, `distanceMeters`), its `Nsid` alias, and its method in the `authAthlete` set and `ATHLETE_APPVIEW_METHODS`; verify with the mirror test and `PermissionSetCoverageTest`.

## 3. Storing and serving mentions (design D2, D3)

- [ ] 3.1 Add the migration (`comments.facets`, `actors.mention_policy`, both nullable, the next free version) and index both fields, an unknown policy as `mutuals`; verify with indexer tests over the repo and the `interactions` space, a profile whose field is removed, and a repo reindex.
- [ ] 3.2 Add `api/Mentions.kt` with the whole rule for people and places, batched over a page, the organization default included; verify with tests for every scenario of `graph/mention-policy` and of `feed/mentions`' two "Who sees" requirements, a rule parity test against `effectiveFollow()` and `blocked()`, and signed-out readers.
- [ ] 3.3 Serve `facets` from `commentViews` on activities and posts, never on club threads, dropping malformed ranges and features we don't serve; verify with comment tests for each malformed case, a thread, all three `getComments` modes, and a read-path test that the number of queries doesn't grow with the comments on a page.
- [ ] 3.4 Add mentions and the policy to `privacy-model.md` and the rule to `appview-visibility.md`; verify by reading both against `api/Mentions.kt`.

## 4. The suggestions query (design D4)

- [ ] 4.1 Add `api/MentionSuggestions.kt` for people: the conversation with no text, prefix matches from one character, the ranking, the limits of 4 and 2, `refusedBy`, and accounts left out (the viewer, blocks either way, unverified handles, reserved names); verify with tests for each, over accounts committed through the indexer.
- [ ] 4.2 Add `within`, from follow records and approvals alone and absent for a pair in a block; verify with tests for each audience, a follow waiting for approval, and that a private block changes nothing the viewer can read except by the field's absence.
- [ ] 4.3 Add places: the activity's own as the viewer may see them, matches from two characters through the queries behind `searchPathNames` and `searchSiteNames`, merged and ranked, with distance only from places the viewer is shown on the activity; verify with tests for a hidden map (no `onSubject`, no distance, order by name), a post, a proposed segment and a segment group on no path.
- [ ] 4.4 Add the route with service auth and `NotFound` for a subject the viewer may not see; verify with route tests, check the query plans on Postgres as `docs/perf/appview-read-path.md` describes and note them there, and add what the query returns, and that what's typed isn't logged, to `privacy-model.md`.

## 5. The composer in shared code (design D5, D6)

- [ ] 5.1 Add `MentionText` and its builder from text and facets, the way back from ranges to facets, and the function from a target to its screen, to `:app-common-api`; verify with tests over emoji, accents, trimmed text, overlapping and malformed facets, and each kind of target.
- [ ] 5.2 Add `MentionPickerState`, its rows, events and texts (the reasons, "Rode this", "Commented", "On this ride" and their forms for other sports, the distance from the activity, the line about who won't see it with its plural), with strings in `strings.xml` and the iOS catalog (`generateIosResources`); verify with `SharedTextNamesTest` and text tests.
- [ ] 5.3 Add `mentionSuggestions` to `FeedRepository`, and facets to `ActivityRepository.comment` and `SentComment`; verify with jvm tests that a sent comment's record holds the right bytes at every audience, that a comment without mentions has no field, and that a refused suggestions call is a plain failure.
- [ ] 5.4 Add `rememberMentionComposer` to `:app-common-presenter`: opening, matching, the 200 ms wait, keeping earlier rows, closing on no match or failure, picking, keeping and dropping ranges, the limit of 20, saving and restoring; verify with presenter tests for each scenario of the matching `feed/mentions` requirements.
- [ ] 5.5 Wire it into `CommentsPresenter` and `CommentActions` (send, put back on refusal, the line about who won't see it as the comment answered changes, opening a mention), and leave it out of `ClubThreadPresenter`; verify with `CommentsPresenter` tests, and a club thread test that no list opens.
- [ ] 5.6 Add samples to `:app-fixtures`: the list after @, while typing, with someone who can't be mentioned, the line for one person and for two, and comments with mentions; verify `ContentLoadingConformanceTest` and the fixtures' tests pass.

## 6. Compose (design D5, D6)

- [ ] 6.1 Draw the list above `CommentComposer` as one card over the thread, reusing `PersonRow`'s and `PlaceRow`'s parts, at most about five rows high and then scrolling, with the field staying put; verify with UI tests for order, the dimmed row and the field's position before and after.
- [ ] 6.2 Add the keys on desktop and web (Up, Down, Enter, Tab, Escape, the first row highlighted on opening); verify with UI tests under the desktop platform, one of them that Enter doesn't send while the list is open.
- [ ] 6.3 Draw mentions in the thread as links, in the preview as colour alone and in the field through the output transformation, and the line above the field; verify with UI tests that a link opens its page, that the preview opens Comments, and that the thread's text can still be selected with a pointer.
- [ ] 6.4 Give the list and the mentions their semantics (the count announced, one phrase a row, the reason and unavailable, links in text); verify with semantics tests and with TalkBack on the emulator.
- [ ] 6.5 Add screenshot previews for the new samples, light, dark, large text and wide, and update the references; look at every changed one before keeping it, and verify `testDebugScreenshotTestDefaultTestSuite` passes.

## 7. iOS (design D6, D7)

- [ ] 7.1 Draw the list over the thread above the composer's bar in the system's grouped look, and the line above the field; verify in the simulator on a small and a large iPhone and an iPad that the field doesn't move and that the list clears the keyboard.
- [ ] 7.2 Draw mentions as links in `CommentsSection` through an `OpenURLAction`, and as colour in `CommentsPreviewRows`; verify with Swift tests for the ranges, and in the simulator that each kind opens its page.
- [ ] 7.3 Give both their accessibility (links in the comment, the count announced, a dimmed row's reason); verify with the accessibility label tests and VoiceOver's order in `inspect`.
- [ ] 7.4 Add snapshot tests for the new samples, light and dark; look at each before keeping it, and verify `scripts/ios-test.sh` passes.

## 8. The setting (design D8)

- [ ] 8.1 Add saving `mentionPolicy` to `ProfileRepository`, always written, and `rememberMentionSetting` with the organization default; verify with repository tests (offline, queued, nothing else in the record changed) and Settings presenter tests, one for a profile that can't be read.
- [ ] 8.2 Add the strip to Settings on Compose and iOS after the signed-out switch, with the three choices, the explanation and the note while followers aren't approved, and its entry in the settings search; verify with `SettingsUiTest`, `SettingsIndexConformanceTest`, a search test finding "mention", screenshots and snapshots.

## 9. Integration

- [ ] 9.1 On the local stack with alice, bob and a third account, on Android, web and iOS: mention a person and a trail and open both; switch bob's setting and watch an old mention change; block and check both sides and a signed-out reader; mention someone outside a Followers ride's audience. Verify each against its scenario, and that no one is asked to sign in again.
- [ ] 9.2 Run the atproto-guidelines-review skill and the lexicon-auditor over the change; verify each finding is fixed or answered.
- [ ] 9.3 Run the Impeccable finish review against the comments surface brief, write its verdict into the brief, and add the list, the mention link and the line about who won't see it to DESIGN.md; verify the brief holds the verdict.
- [ ] 9.4 Run `./gradlew check`; verify it passes.

## Workflow follow-up

- Archive with `openspec-archive-change` once merged, before `inbox-mentions-and-replies` writes its specs against these.
