# Proposal

## Why

The Android, iOS and desktop shells are correct but plain, and desktop only partly reads as a desktop app. Two decision rounds (2026-12-11, `.impeccable/surfaces/app-shells-dusk-dock.md`) chose **E · Floating dusk dock**: navigation is a dusk dock with the violet Add beside it (iOS's tab-bar accessory, desktop's inset sidebar panel), the page stays light and the feed opens on a Your week card; Android phones take F's attached dusk bar with the week along its top edge, and Android tablets D's attached dusk rail. Three platform changes build that shell. The pieces they share, the colours, the Your week card, Add as the shell's own action and the athlete's avatar as You, belong in one change first, so the platforms draw the same things the same way.

## What Changes

- **Shell colours.** The web chrome's palette becomes the shells' palette for every platform: dusk `#2B2140` for navigation grounds and the card, violet for the selected destination's pill and for Add, the near range `#B9A8FF`/`#9C86F0` for past days' bars, white for today. Dark mode: dusk `#2A2140` with a 14–16% `#CABEFF` hairline on Night Ground, the attached rail on `#1E1830` (mocked in `shell-e-dark.html`). Compose (`ShellColors`, from `WebChromeColors`) and SwiftUI (`ShellColors.swift`) define the same values.
- **The Your week card.** A shared component (Compose and a SwiftUI twin): "Your week" and the dates, Time, Distance and Activities, then seven day bars with today white and labelled days. Compact on phones (numbers above the bars), wide on tablets and desktop (numbers left, bars right). It reads `athlete-week-summary`; with no activities this week it folds to one line, "Nothing yet this week", with Add. Bars are drawn from time, full height being the longest day of this week or last. It's a card, not chrome: it scrolls with the page.
- **Add belongs to the shell.** The feed's own Add menu (`AddActivityMenu` in `FeedUi.kt`) moves into the shell: Record (phones with GPS), Manual activity and Import a file, from the Add beside the bar, rail, accessory or toolbar, as Material 3 Expressive's FAB menu on Android phones, the system menu on iOS and a split button on desktop. This change builds it; each platform change places it, and the feed stops drawing its own once its shell offers one.
- **You is the athlete's avatar** in every shell's navigation, falling back to the person icon with no photo; selected, it sits in the destinations' pill inside a 2px ring.
- **DESIGN.md**: a new "App shells" section; Navigation rewritten for the dock, the rail and the desktop panel; dusk recorded as navigation's ground on Android and desktop.

## Design round

The direction is chosen (the surface brief's contract). This change's round settles only the shared pieces before its specs are written: the card's empty and one-activity states, its dark step, the avatar's ring when selected, and how Add's three choices read on each platform. Sketches go under `.impeccable/mocks/decision/app-shell-foundation-*.html`, uncommitted. Tasks open with the brief and close with the finish review of the card and DESIGN.md's update.

## Capabilities

### New Capabilities
- `ui/app-shell`: the shell around the signed-in screens on Android, iOS and desktop: its colours, the Your week card, Add as the shell's action, the avatar as You.

### Modified Capabilities
- `feed/feed-cards`: the athlete's own feed opens with the Your week card on Android, iOS and desktop.

## Impact

- **UI:** `:ui-designsystem` (`ShellColors`, `ShellAddFab`, `ShellAddSplitButton`), `:app-common-ui` (`YourWeekCard`, `YouAvatar`), `composeApp` (`AppShell`'s avatar), `FeedUi.kt`; iOS `Design/` (`ShellColors.swift`, `ShellAddMenu.swift`), `Screens/YourWeekCard.swift`, `SessionView.swift`'s You image.
- **Presenter:** the session host exposes the week and the avatar URL; Add's choices come from the record capability (`ActivityRecorder.isSupported`).
- **Depends on** `athlete-week-summary`; `web-shell` archived first so `ui/web-shell` exists to share colours with.
- **Order:** second; `android-shell-bar`, `ios-shell-dock` and `desktop-shell-dock` follow it and can run side by side.
- **Settled in the round (2026-12-11):** empty week folds to one line (1C); bars scaled to the longest day of this week or last (2B); dark card dusk #2A2140 with a hairline (3A); You's photo in the pill with a ring (4B); Add as Android's FAB menu, iOS's system menu and desktop's split button (5A, 5C, 5E). Only the feed gets the card; the web keeps its week for the side column and the sky.
