# Tasks

Needs `app-shell-foundation` and `athlete-week-summary` merged first.

## 1. Brief

- [x] 1.1 Re-read the surface brief's contract and "iOS round", and the Impeccable native iOS guidance, before editing. Verify: the verdict lines are quoted in the PR description.

## 2. Kotlin for the shell

- [x] 2.1 Add `ShellAccessory.showsFeedPill(tab, recording)` to `:app-host`. Verify: a commonTest covering Feed, Clubs, and recording on Clubs.
- [x] 2.2 Widen `RecordingRecovery` into `RecordingControl`, and add `SessionHost.shownRecording`, `pauseRecording()` and `resumeRecording()`, plus `RecordingPillTexts` (time, distance in units, sport, the screen reader sentence) in the record feature's `-api`. Verify: `SessionHostTest` follows a fake recorder through recording, pause and stop, and a jvmTest checks the texts.
- [x] 2.3 Add `SidebarClubs` (`:core-data-clubs`): my clubs, each first page's unread count (four at once), updated on `markOpened`, the badge left off on failure, loading only when asked. Also add `SessionHost.shownClubs`, `wantsSidebarClubs(_)` and `openClub(did)`. Verify: a jvmTest with `MockEngine` and in-memory Room covering counts, clearing on open, one failing club, and no requests until asked. `SessionHostTest` checks that `openClub` pushes the club on Clubs and selects it.

## 3. The tab bar

- [x] 3.1 Make Search `Tab(role: .search)`, use the avatar tab image for You, and state `tabBarMinimizeBehavior(.never)`. Verify: snapshots of the iPhone tab bar, light and dark.
- [x] 3.2 Build `FeedAccessory.swift`: the dusk pill (time, mini bars, Add as `ShellAddMenu`) and the recording pill (red dot, time, distance, sport, Pause or Resume, tap opens Record) with their accessibility. Apply it with `tabViewBottomAccessory(isEnabled:)` under `#available(iOS 26.1, *)`. Verify: `DesignGallery` entries and snapshots of both pills, light and dark.
- [x] 3.3 Hide `FeedPage`'s bar Add when the pill shows, and keep it before 26.1. Verify: `FeedPage` snapshots with and without, and a Swift test of the availability rule.

## 4. iPad

- [x] 4.1 Make the tabs `.sidebarAdaptable` on iPad, with the destinations as plain tabs (a `TabSection` with no header drew an empty row with a chevron), the Add activity header row and the Your clubs section (logos, names, unread badges; hidden with no clubs), and ask for sidebar clubs while a sidebar shows. Verify: iPad snapshots with badges and with no clubs, light and dark.
- [x] 4.2 Check Settings beside the sidebar. Verify: snapshots at 13-inch landscape (three columns) and 11-inch portrait (the top tab bar in place of the sidebar, so Settings splits; amended from "one column", which the 834-point column can't be).

## 5. Finish

- [x] 5.1 Run the Swift snapshot suites on the iOS 26.0 simulator and commit the new references after looking at them. Verify: the suites pass.
- [x] 5.2 Run the Impeccable finish review on an iPhone and an iPad simulator with iOS 26.1 (the pill, the recording pill, the sidebar), fix what it finds, and record the verdict in the brief. Verify: the verdict line in `app-shells-dusk-dock.md`.
- [x] 5.3 Update DESIGN.md's iOS shell notes and `adaptive-ui.md`'s iOS paragraph (accessory, search tab, sidebar). Verify: every heading DESIGN.md cites exists.
- [x] 5.4 Run `./gradlew check` through gradle-runner, and the iOS build. Verify: both pass.
