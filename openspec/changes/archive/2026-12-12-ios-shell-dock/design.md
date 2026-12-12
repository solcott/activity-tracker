# Design

## Context

See proposal.md, and the surface brief's "iOS round" for this change's verdict.

**Today:**
- **Tabs:** `SessionView.swift`'s `TabsView` is a `TabView` with a `Tab` per `TopLevelDestination` (Feed, Search, Clubs, You), each a `StackView` whose `NavigationStack` follows its Kotlin `TabStack`. The deployment target is iOS 18.0.
- **The feed's Add:** `FeedPage` puts Add in the navigation bar.
- **Recording:** `ActivityRecorder` (`:core-location`) exposes `state: StateFlow<RecordingState>`, `track`, `sport`, `pause()` and `resume()`. `SessionHost` reaches the recorder only through `RecordingRecovery`.
- **Clubs:** `ClubRepository.myClubs()` lists the athlete's clubs. `ClubDiscussionRepository.unreadCount(club, threads)` counts a club's first page of threads that moved since Discussions was last opened on this device (`ClubDiscussionSeen`), and `markOpened` clears it.
- **From `app-shell-foundation`:** `ShellAddChoices`, `SessionHost.add(kind)`, `ShellAddMenu.swift`, `YourWeekCard.swift`, `ShellColors.swift` and `SessionHost.shownAvatar`. From `athlete-week-summary`: `SessionHost.shownWeek`.
- **Settings' split:** `settingsSplitFits` asks the stack's own size (`TabStack.setSize`), so the iPad sidebar's width is already outside it.

## Goals / Non-Goals

**Goals:**
- The feed's pill and the recording mini player as the tab bar's accessory.
- Search as the system's search tab.
- iPad's sidebar with Add and Your clubs.

**Non-Goals:**
- A folded inline accessory (removed in the round).
- An accessory on tabs other than Feed while nothing records.
- Anything before iOS 26.1 beyond today's layout.
- Live Activities. The Lock Screen's recording is unchanged.

## Decisions

### `tabViewBottomAccessory(isEnabled:)`, from iOS 26.1

The accessory is enabled while `selected == .Feed`, or while a recording runs. Only iOS 26.1's `isEnabled:` overload removes the accessory's capsule. In 26.0 an empty accessory still draws one, so the pill needs 26.1: `if #available(iOS 26.1, *)` applies the modifier, and older versions get none.

`FeedPage` hides its bar's Add under the same availability check. The rule is Kotlin's (`ShellAccessory.showsFeedPill(tab, recording)` in `:app-host`), so the Swift check is only availability plus that answer.

The tab bar keeps the default `tabBarMinimizeBehavior(.never)`, which is stated explicitly, so the accessory never takes its inline placement. The view still reads `\.tabViewBottomAccessoryPlacement` and lays out the full pill for either value, in case the system places it inline (on iPad's top tab bar, say).

- *Alternative: a safeAreaInset pill on every version.* The round chose the system accessory on 26.1 and nothing before it.

### The recording through the host: `SessionHost.shownRecording`

`SessionHost` gains `shownRecording: StateFlow<ShownRecording?>`, built from `ActivityRecorder.state`, `track` (distance) and `sport`. It holds the elapsed time, the distance in metres, the sport token and paused or not, and its time and distance are formatted by Kotlin (`RecordingPillTexts` in the record feature's `-api`, as the record screen's own figures).

It also gains `pauseRecording()` and `resumeRecording()`, which call the recorder. `RecordingRecovery` widens into `RecordingControl`, so the host still names no platform type.

The pill's tap opens `RecordScreen` through `SessionHost.add(Record)`'s path. If Record is already on a stack, it's shown rather than pushed twice (`StackEdit`, as links do).

### Search as `Tab(role: .search)`

`TabsView` builds Feed, Clubs and You as `Tab(value:)`, and Search as `Tab(value: .Search, role: .search)`. Kotlin's tab order is unchanged. On iOS 18, `role: .search` is honoured too: it's in the iOS 18 SDK and draws a search tab at the trailing end.

### iPad: `.sidebarAdaptable` with sections

- The tabs sit in a `TabSection` for the destinations.
- `.tabViewSidebarHeader` holds the Add activity row, a `Menu` from `ShellAddMenu` styled as a sidebar row.
- A second `TabSection("Your clubs")` holds a `Tab` per club, whose selection opens the club on the Clubs stack (`SessionHost.openClub(did)`, which resets nothing and pushes `ClubScreen`) and then selects Clubs.
- `.tabViewStyle(.sidebarAdaptable)` applies on iPad only (`horizontalSizeClass == .regular` and idiom pad). iPhone keeps the plain tab bar.

**The clubs data:** `SessionHost.shownClubs: StateFlow<ShownClubs>` comes from a `SidebarClubs` holder in `:core-data-clubs`. At session start, and when the app returns to the foreground, it loads `myClubs()` and, for each club, `threadsPage(club, null)` and `unreadCount`, with the per-club requests capped at four at once.

It updates a club's count when that club's `discussionSeen` flow changes, after `markOpened`. A failed thread read leaves that club's badge off; it doesn't show 0. It runs only on iPad: `SessionHost.wantsSidebarClubs(true)` is called by the view when it lays out a sidebar.

- *Alternative: a server query returning unread counts.* The AppView doesn't know what was opened on this device (privacy keeps "last opened" local), so the client counts.

### Settings beside the sidebar: no new rule

`StackView` already reports the stack's own size, which on iPad excludes the sidebar. `settingsSplitFits` (700 by 500 points) then decides the split. The change only adds snapshot coverage at 13-inch landscape (split) and 11-inch portrait. Upright, iPadOS hides the sidebar for the top tab bar, so the column is 834 points wide and Settings splits there too; one column needs a column under 700 points (Slide Over, a narrow Split View). This corrects the plan's first guess that the 11-inch portrait would be one column.

## Risks / Trade-offs

- **26.0 shows no pill.** Athletes on 26.0 get the iOS 18 layout. 26.1 shipped in November 2025, so that is a small, shrinking group.
- **The unread badges cost one request per club on iPad launch.** **Mitigation:** cap the parallel requests, run them only when a sidebar shows, and keep the last counts while they reload. A club list over the `MY_CLUBS` cap is already cut there.
- **Snapshot drift around the system accessory and search tab.** iOS 26's glass. **Mitigation:** the existing `\.liveGlass` switch keeps snapshots stable. The accessory is drawn on dusk, not glass, so it compares exactly.

## Migration Plan

iOS only, plus `:app-host` and the clubs and record `-api` additions. Snapshot references are recorded on the iOS 26.0 simulator for the tab bar (Feed, Clubs, recording), the iPad sidebar (with badges, with no clubs, Settings at both widths) and `FeedPage` with and without its bar Add. Note: the references' OS (26.0) is below the pill's 26.1, so the pill's snapshots render the accessory view on its own, and the tab bar's snapshots cover the 26.0 layout. A follow-up moving `Snapshots.recordedOn` to 26.1 would cover the whole tab bar.
