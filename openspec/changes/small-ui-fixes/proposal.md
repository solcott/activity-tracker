# Proposal

## Why

The 2026-12-08 UI critique left a few one-off inconsistencies that fit none of its other changes. These are the minor observations that still hold after checking them against the code and DESIGN.md.

Three were dropped once checked:
- **Event cards' "Your time …" line:** `ClubEventTexts.ownTime` already shows it only when the viewer's zone differs from the event's.
- **Threshold history's bar icon:** it has an accessible name.
- **Edit collection's faint arrows:** they are the first item's Up and the last item's Down, correctly unavailable.

## What Changes

**Invite to club's search** uses the shared `SearchField`, as Add people, Find athletes and Settings do: the search icon, the placeholder and the clear button. Today it is a plain `AppTextField` with only a placeholder (`ClubInvitePeopleUi`). The iOS view is checked to match.

**All data's laps table** says when it holds more columns than fit:
- an edge fade, as the view row uses for a cut pill, or a frozen first column that lets the rest scroll;
- the same on iOS.

**The iOS feed's scope** shows once. Today the bar's title menu ("Following ▾") and the filter bar's leading chip ("Following") show together whenever the title is inline. Planning decides which one holds the scope and when, keeping the large-title case, which has no title menu.

**Edit collection's reordering** matches across platforms:
- iOS drags rows in edit mode.
- Android, desktop and web tap Up and Down arrows on every row.

Planning decides whether Compose gains drag to reorder (keeping the buttons as accessibility actions) or the difference stays as each platform's convention. DESIGN.md records the answer.

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `clubs/club-invites`: Invite people's search field.
- `feed/activity-stats`: the laps table's overflow.
- `feed/feed-filter`: where the iOS feed shows its scope.
- `gear/gear-collections`: how a collection's items are reordered.

## Impact

- **Compose:** `ClubInvitePeopleUi`, `ActivityDataUi` and `EditGearCollectionUi`.
- **iOS:** the club invite view, `ActivityDataView`, `FeedPage` with `FeedFilterBar`, and `EditGearCollectionView`.
- **Also:** fixtures, screenshot references and snapshots.

The four items are independent and small. This change can run alongside the other critique changes. It touches All data's table but not its section jumps, which `trailhead-activity-page` owns.
