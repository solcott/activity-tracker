# Proposal

## Why

The iOS shell is the system `TabView` with a stack per tab: right for iOS, and plain. The chosen direction (`.impeccable/surfaces/app-shells-dusk-dock.md`, mock `shell-e-final.html`) keeps Apple's tab bar and sidebar and puts the dusk dock's job, the week and Add, in the tab bar's bottom accessory; iPad gains a sidebar with the athlete's clubs.

## What Changes

- **The tab bar's accessory is the dock.** On iOS 26, `tabViewBottomAccessory` holds a dusk pill: this week's time, the seven mini bars and a white Add opening Record, Manual activity and Import a file. While a recording runs it becomes the live recording (time and distance), opening the record screen. It collapses inline with the tab bar on scroll, as the system does. Before iOS 26 (the app supports 18) the same content is a safe-area bar above the tab bar.
- **Search is a search tab** (`Tab(role: .search)`), apart from the others, as the system draws it.
- **You is the athlete's avatar**, from `app-shell-foundation`.
- **iPad: sidebar-adaptable tabs** (`.tabViewStyle(.sidebarAdaptable)`): the sidebar lists Feed, Search, Clubs and You, then a Your clubs section opening each club's page; the athlete can collapse it to the top tab bar. The Your week card spans the content's top.
- **Nothing custom fights Liquid Glass**: no backgrounds behind the tab bar or toolbars; dusk shows only in the accessory and the card.
- The Your week card is `app-shell-foundation`'s SwiftUI twin.

## Design round

The direction is chosen. This change's round settles the iOS details before its specs: the accessory's inline (collapsed) form, its recording form, the pre-26 fallback, the sidebar's club rows (badge, unread) and how the iPad sidebar meets Settings' split (`settings-split-heading`). Sketches under `.impeccable/mocks/decision/ios-shell-dock-*.html`, uncommitted. Tasks open with the brief and end with the finish review, the Swift snapshot references updated and DESIGN.md's iOS shell notes updated.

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
- **Open questions:**
  1. Should the accessory show at all on tabs other than Feed, or only Add there?
  2. On iPad, does Add live in the sidebar's header as well as the accessory?
