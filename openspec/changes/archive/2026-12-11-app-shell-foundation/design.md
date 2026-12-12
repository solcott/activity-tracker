# Design

## Context

See proposal.md for why, and `.impeccable/surfaces/app-shells-dusk-dock.md` for the chosen direction and this change's round ("Shared pieces round"; sketch `app-shell-foundation-pieces.html`).

**Today's code:**
- **Compose shell:** `composeApp`'s `nav/AppShell.kt` draws Material's `NavigationBar` under 600dp, `NavigationRail` in between, and a 240dp `Sidebar` on pointer platforms from 840dp. On the web it draws `WebHeader`. Each destination is a `PlatformIcon` and label. You is a person icon.
- **Feed (Compose):** `FeedUi.kt` puts `AddActivityMenu` in the bar's actions (an `AppMenu` of `FeedTexts.addChoices`) unless `LocalWebChrome` is set. On Android with `canRecord` it shows a Record `ExtendedFloatingActionButton`. `FeedEvent.Record`, `AddManual` and `Import` navigate from `FeedPresenter`.
- **Web header:** `WebHeader` already has its own Add activity, which navigates on the current tab's stack (`navigator.goTo(ManualActivityScreen)`). This is the precedent for a shell action.
- **iOS:** `SessionView.swift` is a `TabView` of `Tab`s, one per `TopLevelDestination`, and `FeedPage` puts Add in the bar.
- **Colours:** `webChromeColors()` (`ui/adaptive/WebChrome.kt`) holds the sky, dusk and ranges for the web. `AppColors.swift` holds the iOS catalog colours.
- **The athlete's week:** `athlete-week-summary` adds `AthleteWeek` (`SessionScope`) and `SessionHost.shownWeek`.

## Goals / Non-Goals

**Goals:**
- Build each shared piece once, in Compose and in SwiftUI.
- Let the three platform changes place them without redesigning them.

**Non-Goals:**
- Rebuilding any platform's navigation. That is `android-shell-bar`, `ios-shell-dock` and `desktop-shell-dock`.
- The web shell, which keeps its header and sky and doesn't show the card.
- A card on Clubs or You.

## Decisions

### Phasing: Add moves when a shell places it

The foundation builds `ShellAdd`: the choices, their navigation and the three presentations. Each platform change places it in its shell. Until then, the feed keeps its own Add.

The feed hides its Add, and Android's Record button, when `LocalShellAdd` is provided, the way it already does for `LocalWebChrome`. The web header provides it too, so that rule replaces the web-specific one. On iOS, `ios-shell-dock` removes `FeedPage`'s Add when the accessory lands.

- *Alternative: move Add in this change for every platform.* The Add would then need a temporary home in each shell, to be moved again a week later.

### Add's choices are shared state: `ShellAddChoices` in `:app-host`

The rule for which choices appear moves from `FeedTexts.addChoices` to a shell-level `ShellAddChoices` (`:app-host`, beside `TopLevelDestination`):
- Record when `ActivityRecorder.isSupported`, then Manual activity, then Import a file.
- Labels stay `AppText`s, reusing the `feed_record`, `feed_add_manual` and `feed_import` strings.

A choice opens its screen with `goTo` on the current tab's stack. In Compose that is the shell's navigator; on iOS it is `SessionHost.add(kind)`, which pushes on the selected `TabStack`. `FeedTexts.addChoices` delegates to the shared rule until the feed's Add is gone. This keeps one rule for Compose and Swift (dev/shared-display-text).

### Presentations, per the round (5A, 5C, 5E)

- **Android phone:** `ShellAddFab` (`ui/adaptive`) wraps Material 3 Expressive's `FloatingActionButtonMenu`, with a `ToggleFloatingActionButton` showing Add and close, and `FloatingActionButtonMenuItem`s over a scrim. It needs `ExperimentalMaterial3ExpressiveApi`, which the Compose Multiplatform material3 in the catalog already ships. On tablets the rail's Add opens the same menu anchored to the rail (placed by `android-shell-bar`).
- **iOS:** `ShellAddMenu.swift` (`Design/`) is a SwiftUI `Menu` whose label the accessory supplies, with the three `Button`s and their `AppIcon`s.
- **Desktop:** `ShellAddSplitButton` (`ui/adaptive`) is a pill split in two. The main part runs Manual activity, and the arrow opens an `AppMenu` of Manual activity and Import a file. The shortcuts (⌘N/Ctrl+N, ⌘O/Ctrl+O) are registered by `desktop-shell-dock` in the `MenuBar`. This change exposes the actions it binds.

### Colours: `ShellColors` beside `WebChromeColors`

`ShellColors` (`ui/adaptive`, `@Immutable`) holds `dusk`, `duskAttached`, `hairline`, `selected`, `onDusk`, `onDuskMuted`, `barPast`, `barToday` and `barEmpty`, with light and dark values from the brief. A `@ReadOnlyComposable shellColors()` reads `isSystemInDarkTheme` through `AppTheme`'s dark flag.

`webChromeColors()` takes its dusk and ranges from the same constants, so the web and the apps can't drift.

On iOS, `ShellColors.swift` uses catalog colours (`ShellDusk`, `ShellDuskAttached`, `ShellBarPast`) with light and dark appearances. `generateIosResources` doesn't produce these, so they're added to `Assets.xcassets` by hand, and a Swift test checks them against values exported from Kotlin (`ShellPalette` in `:core-model`), so the two stay equal.

### `YourWeekCard`: one model, two renderers

The layout rules live in Kotlin as `YourWeekTexts` (`:app-common-api`, `app.week`):
- the kicker and dates (`DateText`);
- the three figures (`StatText` in the athlete's units);
- the bar fractions (time over the longer of this week's and last week's longest day);
- which days are past, today or future;
- the folded state (`thisWeekTotals.activities == 0`);
- the screen reader sentence.

`YourWeekCard` (`:app-common-ui`, Compose) and `YourWeekCard.swift` (`Design/`) only lay that out:
- compact under 600dp, figures over bars;
- wide, figures beside bars;
- folded, a 56dp row with Add.

The card reads `WeekSummary` (from `athlete-week-summary`), so it can't sit in `:ui-designsystem`, which has no app types. It goes in `:app-common-ui`, and its Swift twin in `Screens/`, beside `ActivityCardView`.

### The card in the feed

`FeedState` gains `week: WeekSummary?`, which `FeedPresenter` collects from `AthleteWeek` for the athlete's own scopes. It is null for other feeds and while unknown. The Compose feed puts the card as the list's first item, inside the same scroll as the day headings, and the native `FeedPage` puts it in a section of its own. The folded card's Add sends `FeedEvent.Add(kind)`. On phones it opens the same `ShellAdd` menu: the Compose UI raises the shell's menu through `LocalShellAdd`, and iOS uses `ShellAddMenu` inline.

### The avatar as You

`SessionRunner` exposes `ownAvatar: StateFlow<String?>`, from `ProfileRepository.ownProfile()` at session start and updated after profile saves (`savedDetails`). `SessionHost.shownAvatar` wraps it for Swift.

Compose's `DestinationIcon` draws You as `YouAvatar` (`:app-common-ui`), a Coil `AsyncImage` cropped to a circle that falls back to `AppIcon.Person`. Selected, it gets a 2dp ring in `ShellColors.onDusk`, or in `selected` on light grounds. iOS's `Tab` label uses an `Avatar` image rendered at tab-bar size. Since `Tab` labels take only template images, the avatar is pre-rendered round with its ring into a `UIImage` with `.alwaysOriginal` rendering, a known SwiftUI pattern for profile tabs.

## Risks / Trade-offs

- **The Expressive FAB menu is experimental.** **Mitigation:** it's wrapped in `ShellAddFab`, so an API change touches one file. If it's missing from the multiplatform artifact, fall back to a hand-built column of `AppButton` pills with the same motion, and say so in the commit.
- **The iOS tab bar's image limits.** Custom tab images are templated by default, and a pre-rendered image must be redrawn for each appearance and size. **Mitigation:** render it in `SessionView` from the environment's colour scheme and the display scale. Snapshot it in light and dark.
- **A folded card changes the feed's height on the first save.** This was accepted in the round (1C). The card animates open with `StripMotion`, so the jump reads as the week starting.
- **The card on a filtered feed shows the whole week.** It describes the athlete, not the filter. The spec says so.

## Migration Plan

No data migration. The screenshot references for the feed (every platform look and size) change with the card, so update them in the same change after looking at them. iOS snapshots are recorded for `YourWeekCard` (full, folded, light and dark) and for `FeedPage`.

