# Proposal

## Why

The iOS shell is the system `TabView` with a stack per tab: right for iOS, and plain. The chosen direction (`.impeccable/surfaces/app-shells-dusk-dock.md`, mock `shell-e-final.html`) keeps Apple's tab bar and sidebar and puts the dusk dock's job, the week and Add, in the tab bar's bottom accessory; iPad gains a sidebar with the athlete's clubs.

## What Changes

- **The feed's accessory is the dock.** From iOS 26.1, `tabViewBottomAccessory(isEnabled:)` holds a dusk pill on the Feed tab: this week's time, the seven mini bars and a white Add opening Record, Manual activity and Import a file. The tab bar doesn't minimize on scroll, so the pill never folds inline. While a recording runs it becomes the live recording (time, distance and Pause; a tap opens Record) on every tab. Before 26.1 there's no pill: Add stays in the feed's navigation bar, as today.
- **Search is a search tab** (`Tab(role: .search)`), apart from the others, as the system draws it.
- **You is the athlete's avatar**, from `app-shell-foundation`.
- **iPad: sidebar-adaptable tabs** (`.tabViewStyle(.sidebarAdaptable)`): the sidebar opens with an Add activity row, lists Feed, Search, Clubs and You, then a Your clubs section opening each club's page, each with its unread discussion count; the athlete can collapse it to the top tab bar. The Your week card spans the content's top.
- **Nothing custom fights Liquid Glass**: no backgrounds behind the tab bar or toolbars; dusk shows only in the accessory and the card.
- The Your week card is `app-shell-foundation`'s SwiftUI twin.

## Design round

Settled (2026-12-11, sketch `.impeccable/mocks/decision/ios-shell-dock-details.html`, verdict in the surface brief): no folded inline form (the tab bar doesn't minimize); the recording form with Pause (2B); no pill before 26.1, Add staying in the feed's bar (3B); the accessory on Feed only, and on every tab while recording (4B); unread discussion counts on the sidebar's clubs (5B); an Add activity row atop the iPad sidebar (6B); Settings' split follows the content's width (7A). Tasks open with the brief and end with the finish review, the Swift snapshot references updated and DESIGN.md's iOS shell notes updated.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `ui/ios-native-shell`: the tab bar's accessory, the search tab, the iPad sidebar and its Your clubs section.
- `ui/app-shell`: iOS's form of Add and the week.

## Impact

- **iOS:** `SessionView.swift` (`TabsView`), a new accessory view, the iPad sidebar sections; snapshot tests.
- **Presenter:** the session host exposes the athlete's clubs for the sidebar and the recording state for the accessory (`iosShell`, Swift-exported).
- **Depends on** `app-shell-foundation` and `athlete-week-summary`. Runs alongside `android-shell-bar` and `desktop-shell-dock`.
