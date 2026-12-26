# Tasks

## 1. Try it first (design D2, Risks)

- [ ] 1.1 On a throwaway branch, turn on `.textSelection(.enabled)` for a comment and an activity's description that hold mentions; verify on iOS 18, 26 and 27 simulators whether a tap on a mention opens it, what a long press on one does, and whether a range can be selected in a `List` on iOS 27, and note the results in design.md. If a tap no longer opens a mention, stop and ask before going on.
- [ ] 1.2 Do the same with `SelectionContainer` on an Android emulator; verify taps and long presses on a mention, and scrolling from a long comment, and note the results in design.md.

## 2. Written text on Android, desktop and web (design D1, D4)

- [ ] 2.1 Rename `PointerSelectable` to `SelectableText`, let it select on every platform and rewrite its comment; verify with a UI test that a long press selects under the Android platform and a mouse drag does under web, and that a mention still opens in both.
- [ ] 2.2 Draw a club event's description so it can be selected, and check every use of `LinkedText` is text read in full; verify with a UI test on the event page.
- [ ] 2.3 Give `PostCard` its own-page flag (selectable text, no card click or "open" label) and set it on the post page, signed in and out; verify with UI tests that the text selects there, that the author, a mention and a quote open, and that a card in the feed still opens and doesn't select.

## 3. Titles and handles on Android, desktop and web (design D5)

- [ ] 3.1 Make the titles of the activity, thread, club, club event and gear pages selectable; verify with UI tests that each selects and is still a heading.
- [ ] 3.2 Make the name on `PlaceSignView` selectable, leaving a route's crag line a link; verify with a UI test for a segment and a route.
- [ ] 3.3 Make the name and handle on an athlete's and an organization's profile selectable; verify with UI tests, including a profile with no display name.
- [ ] 3.4 Run the screenshot suite; verify that no reference changes, or look at each one that does.

## 4. iOS (design D2, D3, D4, D5)

- [ ] 4.1 Add `selectable` to `MentionedText` and turn it on for descriptions, threads, comments, bios, About, event descriptions and trail report notes; verify with Swift tests, and that the trail page's cut or coloured-only notes are unchanged.
- [ ] 4.2 Give `PostCardView` the same own-page flag as 2.3; verify with Swift tests that it has no tap or "open" action on the post page and keeps both in the feed.
- [ ] 4.3 Make the same titles, `PlaceSignView`'s name and the profile's name and handle selectable; verify with Swift tests for the heading trait and unchanged snapshots.

## 5. Guidance

- [ ] 5.1 Add the rule (selectable where read in full, never inside something that opens) to `adaptive-ui.md` and `ios.md`; verify with `scripts/check-agent-sync.sh`.

## 6. Together

- [ ] 6.1 On the local stack, on Android, web, desktop, and iOS 26 and 27: copy part of a comment, a post, a trail's name and a handle, and paste each into a field; verify against each scenario in `ui/text-selection` and note what was run.
- [ ] 6.2 With TalkBack and VoiceOver, read a comment with a mention, an activity's title and a post's page; verify against the screen reader scenarios.
- [ ] 6.3 Run `./gradlew check` and `scripts/ios-test.sh`; verify both pass.
