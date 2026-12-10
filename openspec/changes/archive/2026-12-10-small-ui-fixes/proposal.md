# Proposal

## Why

The 2026-12-08 UI critique left a few one-off inconsistencies that fit none of its other changes. These are the minor observations that still hold after checking them against the code and DESIGN.md.

Three were dropped once checked:
- **Event cards' "Your time …" line:** `ClubEventTexts.ownTime` already shows it only when the viewer's zone differs from the event's.
- **Threshold history's bar icon:** it has an accessible name.
- **Edit collection's faint arrows:** they are the first item's Up and the last item's Down, correctly unavailable.

## What Changes

**Invite to club's search** uses the shared `SearchField`, as Add people, Find athletes and Settings do: the search icon, the placeholder and the clear button. Today it is a plain `AppTextField` with only a placeholder (`ClubInvitePeopleUi`). iOS has the same gap: a form text row, where Add people, Find athletes and Settings use the system search field in the bar, which it adopts.

**Tables wider than their space keep their first column in place.** All data's laps table, like every structure table, already scrolls sideways under an edge fade when its columns don't fit (a typical ride's 7 columns need 464dp). Once scrolled, the lap number goes off the edge with the rest, so a row's numbers no longer say which lap they belong to. The first column (Lap, Leg, Length, Set) now stays put while the other columns scroll under it, on Compose and iOS.

**The iOS feed's scope** shows once. Today the bar's title menu ("Following ▾") and the filter bar's leading chip ("Following") show together whenever the title is inline. The chip becomes the only place to pick the scope, and the title menu goes. The chip sits beside the filters it narrows alongside, and the large title, which can't hold a menu, stays.

**Edit collection's reordering** matches across platforms. iOS drags rows in edit mode; Android, desktop and web only tap Up and Down arrows on each row. Compose gains drag to reorder by a handle on each row, using the Reorderable library (`sh.calvin.reorderable`, Apache-2.0, every Compose target including wasmJs). Up and Down stay as accessibility actions, so the order can still be changed without dragging.

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `clubs/club-invites`: Invite people's search field.
- `feed/activity-page-layout`: a wide table's first column stays in place.
- `feed/feed-filter`: where the iOS feed shows its scope.
- `gear/gear-collections`: how a collection's items are reordered.

## Impact

- **Compose:** `ClubInvitePeopleUi`, the shared table frame (`LapTableUi`) and `EditGearCollectionUi`.
- **Dependencies:** `sh.calvin.reorderable:reorderable` in `gradle/libs.versions.toml`, used by `:feature-gear-ui`, and `kotlinWasmUpgradeYarnLock` if the lock changes.
- **iOS:** the club invite view, `LapTableView`, `FeedPage` with `FeedFilterBar`, and `EditGearCollectionView`.
- **Also:** fixtures, screenshot references and snapshots.

The four items are independent and small. This change can run alongside the other critique changes. It touches All data's table but not its section jumps, which `trailhead-activity-page` owns.
