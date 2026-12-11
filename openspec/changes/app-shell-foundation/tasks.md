# Tasks

Needs `athlete-week-summary` (`AthleteWeek`, `WeekSummary`, `SessionHost.shownWeek`) merged first.

## 1. Brief and colours

- [ ] 1.1 Re-read the surface brief's direction contract and "Shared pieces round" before any UI edit, and the Impeccable craft floor. Verify: the brief's verdict lines are quoted in the PR description.
- [ ] 1.2 Add `ShellPalette` (`:core-model`, the hex values light and dark), `ShellColors` and `shellColors()` (`ui/adaptive`), and point `webChromeColors()`'s dusk and ranges at the same constants. Verify: a `:ui-designsystem:jvmTest` asserts the light and dark values, and `WebChromeTest` still passes.
- [ ] 1.3 Add the iOS catalog colours (`ShellDusk`, `ShellDuskAttached`, `ShellBarPast`, `ShellHairline`) and `ShellColors.swift`. Verify: a Swift Testing test compares them with `ShellPalette`'s exported values.

## 2. Add as the shell's action

- [ ] 2.1 Move the choice rule into `ShellAddChoices` (`:app-host`): Record when the recorder is supported, then Manual activity, then Import a file, as `AppText`s. Make `FeedTexts.addChoices` delegate to it. Verify: a jvmTest for both capabilities, and `FeedTextsTest` unchanged.
- [ ] 2.2 Add `SessionHost.add(kind)`, which pushes the choice's screen on the selected tab's stack. Verify: `SessionHostTest`, where Add from Clubs pushes the manual form on Clubs' stack.
- [ ] 2.3 Add `LocalShellAdd` and make the feed hide its Add and Android's Record button while it's provided, replacing the `LocalWebChrome` check. The web header provides it. Verify: `FeedUiTest` with and without it, and `WebShellTest` still passes.
- [ ] 2.4 Build `ShellAddFab` (Expressive `FloatingActionButtonMenu`, toggle and items over a scrim; Back closes it) and `ShellAddSplitButton` (main part runs Manual activity, arrow opens the menu) in `ui/adaptive`. Verify: UI tests open, choose and close each, plus `@PreviewComponentVariants` screenshots.
- [ ] 2.5 Build `ShellAddMenu.swift` (a system `Menu` with the three choices from `ShellAddChoices`). Verify: an entry in `DesignGallery` and a light and dark snapshot.

## 3. The Your week card

- [ ] 3.1 Add `YourWeekTexts` (`:app-common-api`, `app.week`): the kicker and dates, the three figures in units, the bar fractions (longest day of this week or last), past, today and future days, the folded state and the screen reader sentence. Verify: a jvmTest covering the spec's one-run, new-best-day, Monday-folded and screen reader scenarios.
- [ ] 3.2 Build `YourWeekCard` (`:app-common-ui`): compact under 600dp, wide beside, folded row with Add, the open animation on `StripMotion`, and one merged semantics node. Verify: a UI test per state, and `ComponentPreview` screenshots, light and dark.
- [ ] 3.3 Build `YourWeekCard.swift` (`Screens/`) from the same texts. Verify: a `DesignGallery` entry and snapshots of full, folded and wide, light and dark.
- [ ] 3.4 Add `week` to `FeedState`, collected from `AthleteWeek` in `FeedPresenter` for the athlete's own scopes only, plus `FeedEvent.Add(kind)`. Add samples to `FeedSamples`. Verify: a `FeedPresenterTest` where the own feed carries the week, a club feed doesn't, and Add from the folded card opens the form.
- [ ] 3.5 Make the card the first item of the Compose feed and of native `FeedPage`. Verify: `FeedUiTest` finds it before the first day heading, and the feed's screenshot references and iOS `FeedPage` snapshots are updated after looking at them.

## 4. You as the avatar

- [ ] 4.1 Add `ownAvatar` to `SessionRunner` (own profile at start, updated after saves) and `SessionHost.shownAvatar`. Verify: `SessionHostTest`, where saving a new photo updates it.
- [ ] 4.2 Build `YouAvatar` (`:app-common-ui`, round photo with a person-icon fallback, 2dp ring when selected) and use it for You in `AppShell`'s bar, rail and sidebar. Verify: `AppShellTest`, where You is named "You" and the fallback shows with no photo, plus screenshots.
- [ ] 4.3 Draw You's tab image in `SessionView.swift` from the avatar, round and ringed when selected, redrawn per appearance. Verify: snapshots of the tab bar, light and dark, with and without a photo.

## 5. Finish

- [ ] 5.1 Run the Impeccable finish review of the card, Add's three presentations and the avatar against the brief, fix what it finds, and record its verdict in the surface brief. Verify: the verdict line in `app-shells-dusk-dock.md`.
- [ ] 5.2 Update DESIGN.md: a new "App shells" section (palette, Your week card, Add, You), and the Navigation section's note that the platform changes fill in the rest. Verify: every heading DESIGN.md cites exists.
- [ ] 5.3 Run `./gradlew check` through gradle-runner, and the iOS snapshot suites on the iOS 26.0 simulator. Verify: both pass.
