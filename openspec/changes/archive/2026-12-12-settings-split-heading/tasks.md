# Tasks

## 1. Before starting

- [x] 1.1 Read the shell brief's "Settings split round" (`.impeccable/surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`) and the sketch `.impeccable/mocks/decision/settings-split-heading-details.html`. Merge `main` into the branch, and confirm `android-shell-bar` and `desktop-shell-dock` are archived on it. Verify `DesktopChrome`/`ShellPage` exist.

## 2. Shared pieces

- [x] 2.1 Add `LocalPaneHeader` (`None`, `Compact`, `Hidden`) to `ui/adaptive` and the compact pane header in `AppTopBar`: back when not `LocalIsPaneRoot`, `titleMedium`, actions trailing, and a hairline once scrolled. Add `LocalShowLargeTitle` for desktop. Verify an `AppTopBar` UI test for each mode, and `composeStabilityCheck`.
- [x] 2.2 Add the `PaneEnds` tracker: a nested-scroll connection per pane that reports top and end, counting a fitting pane as at its end, and taking fling leftover only after an earlier gesture ended. Verify unit tests for a short list beside a long page, a fling that ends a pane, and scrolling back up with the other pane scrolled.

## 3. Settings' split

- [x] 3.1 Rework `SettingsListDetailDecoration`:
  - the "Settings" `AppTopBar` above the panes;
  - the list pane `Hidden` and the detail pane `Compact`;
  - on the web, the outer scroll (sky, the panes' `Box` sized to the viewport under the header, the full-width footer) driven by the heading's scroll behaviour and `PaneEnds`;
  - the panes within `WebChromeMaxWidth` and the margins.

  Verify UI tests for each `ui/web-shell` and `ui/settings-layout` scenario: wide Settings, scrolling the page, back up with the list scrolled, short list with long page, page not at its end, a sport's zones, first page, a focused field scrolling only its pane.
- [x] 3.2 On Android tablets and desktop, check that the heading becomes one top bar, and that the desktop toolbar reads "Settings" with no large title over the panes. Verify a desktop UI test, and update `SettingsListDetailPreview` for the new layout.
- [x] 3.3 Record the new wide Settings screenshots (Android tablet, desktop, web) with `:androidApp:updateDebugScreenshotTestDefaultTestSuite` after looking at each. On the web, check a running build in the browser (`:webApp:wasmJsBrowserDevelopmentRun`) at 1440dp and 900dp. Verify the screenshot suite passes. (Checked signed in, in Chrome at 1280 by 1449, the largest window the screen allowed; 1440dp and 900dp are covered by the screenshots and `SettingsSplitHeadingTest`. The check found the wheel stuck once both panes fit, now fixed.)

## 4. Finish

- [x] 4.1 Run the Impeccable finish review (`impeccable-finish-reviewer`) against the brief's round and the sketch, on web, Android tablet and desktop captures, light and dark. Apply its material fixes and record the verdict in the brief. Verify the brief has the round's Finish review.
- [x] 4.2 Update DESIGN.md's "Web shell" (the split under one sky, the footer under both) and the app shells' notes (one bar over a split, the page pane's header), plus the sidecar. Move the change's row in `.impeccable/redesign-status.md` to done. Verify `impeccable context` shows them.
- [x] 4.3 Run `./gradlew check`. Verify it passes.
