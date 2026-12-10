# Design

## Context

There are four unrelated fixes, each on Compose and SwiftUI. See proposal.md for why. The current state of each:

- **Invite people:**
  - **Compose:** `ClubInvitePeopleUi` draws the query as a plain `AppTextField` with a placeholder.
  - **Shared search field:** `SearchField` (`app/common/ui/.../ui/SearchField.kt`) adds the search icon, the clear button, single line and the Search IME action. Add people, Find athletes, Settings and Club discover use it.
  - **iOS:** `ClubInvitePeopleView` puts the query in an `AppTextField` row of its list's first section, next to the message. The other searching screens use `.searchable(text: query.binding, placement: .navigationBarDrawer(displayMode: .always), prompt:)`.
  - An empty query lists the organizer's follows (`ClubInvitePeoplePresenter`).
- **Tables:**
  - **Compose:** `TableFrame` (`app/common/ui/.../detail/LapTableUi.kt`) lays out every structure table, on the activity page and on All data, for laps, legs, lengths and sets. When the columns need more than the card's width (first column 32dp, others at least 64dp, 8dp gaps), the whole table scrolls sideways under `edgeFades`, its first column included.
  - **iOS:** `LapTableView` (`iosApp/iosApp/Screens/ActivityPageCards.swift`) tries tighter grids and stacked headers in a `ViewThatFits`, and falls back to a horizontal `ScrollView` with `.sidewaysEdgeFades()`, which also scrolls the first column away.
- **iOS feed scope:** `FeedPage.swift` sets both `.toolbarTitleMenu { scopeMenu }` and a `scopeChip` passed as `FeedFilterBar`'s `leading`. The main spec "The native feed picks its scope from a chip and its title" asks for both.
- **Edit collection:**
  - **Compose:** `EditGearCollectionUi` draws its members in a plain `Column` inside the form (not a lazy list). Each `MemberRow` has Up, Down and Remove icon buttons.
  - **iOS:** `EditGearCollectionView` uses `.onMove` in an always-active edit mode, with Move up, Move down and Remove as accessibility actions.
  - **Library:** the repo has no reorder library.

## Goals / Non-Goals

**Goals:**
- One search-field look on every searching screen, Invite people included.
- A scrolled table still names its rows.
- The iOS feed offers its scope in one place.
- Collection items drag to reorder on every platform.

**Non-Goals:**
- **Tables:** stacked headers on Compose, or changing which columns a table has.
- **Compose feed:** it keeps its title menu.
- **Other lists:** no drag reordering anywhere but Edit collection.
- **Persistence:** collections keep the same `Move(from, to)` event and save-bar change count.

## Decisions

### Invite people uses the shared search field
**Compose:**
- `SearchField(state.query, placeholder = club_invite_search_hint)` replaces the `AppTextField`. It stays in the "fields" item above the message field.
- It gets no autofocus, because the follows list is the useful first view.

**iOS:**
- Move the query to `.searchable(text: query.binding, placement: .navigationBarDrawer(displayMode: .always), prompt: Text(.clubInviteSearchHint))` on the list, as on Add people.
- The message field stays alone in the first section.
- Only while `canInvite`: the signed-out view has nothing to search.

**Alternative:** keep the iOS form row and only restyle it. Rejected: every other iOS search is the system field.

### Tables freeze their first column
**Compose:**
- A table whose first column is a wide name (a ski day with lift names, about 192dp) still scrolls whole: freezing it would leave the rest little room on a phone.
- `TableFrame` splits each row into two parts when it scrolls: the first cells at their fixed width in a column that doesn't scroll, and the remaining cells in a horizontally scrolled column of width `needed - first - gap`.
- Each row stays one `Row`: its first cell at its fixed width, then a part holding the other cells that scrolls with one `ScrollState` shared by every row, so the rows move together and each row's height stays its tallest cell's. Two separate columns would let a two-line header in one misalign the rows.
- `edgeFades` applies only to each row's scrolling part, so its leading fade starts at the frozen column's edge.
- `TableCells` keeps its signature for the fitting case.

**iOS:**
- A table whose first column is a wide name (a ski day with lift names, about 192dp) scrolls whole on both platforms, as today: freezing it would leave the rest little room on a phone.
- In the `ScrollView` fallback, the first column is drawn outside the scroll view, beside a `ScrollView(.horizontal)` that holds the rest. Both are `Grid`s with the same rows.
- Rows align because every cell is one line at that width (`lineLimit(1)`). Headers are one line too, in the same font in both parts, so the heights match.
- `.sidewaysEdgeFades()` stays on the scrolling part.

**Alternative:** a frozen column only on All data. Rejected: the activity page's table cards scroll the same way, and the rule should hold wherever a table scrolls.

### The iOS feed's scope lives only in the chip
- Remove `.toolbarTitleMenu { scopeMenu }` and `scopeMenu` from `FeedPage`. The title keeps naming the scope through `.pageTitle(Text(FeedTexts.title(state)))`.
- The chip stays as `FeedFilterBar`'s leading item, scrolling with the list. Once scrolled down, changing scope means going back to the top, with a status-bar tap or by scrolling.
- The main spec's requirement is modified to say so, and DESIGN.md's feed entry, if it mentions the title menu, is updated.

**Alternative:** pin the filter bar under the navigation bar. Rejected: it changes the feed's layout beyond this fix.

### Compose drags with Reorderable
**Library:**
- Add `sh.calvin.reorderable:reorderable:3.1.0` (Apache-2.0, released April 2026). klibs.io lists Android, JVM, wasmJs, JS and iOS targets.
- It goes in `gradle/libs.versions.toml` and `:feature-gear-ui`'s `commonMain`.
- If the build reports a Compose Multiplatform version mismatch, the newest compatible release is used, or the user is asked.

**Rows:**
- The members are a `Column`, so use the library's `ReorderableColumn`.
- Each row gets a drag handle (`Modifier.draggableHandle()` on `AppIcon.DragHandle`) at its trailing end, after Remove, where iOS draws its handle.
- `onSettle(from, to)` sends `EditGearCollectionEvent.Move(from, to)` once, when the drag ends. The presenter, the change count and the save bar don't change.
- Dragging is off while `!enabled`.

**Accessibility:**
- The visible Up and Down buttons go.
- Each row's semantics get `customActions` for Move up and Move down, except Move up on the first row and Move down on the last, using the existing `gearCollectionMoveUp/Down` strings iOS uses.
- The handle has `clearAndSetSemantics {}` with no label of its own, so screen readers hear the row and its actions.
- The handle is not keyboard-draggable, and custom actions reach screen readers but not plain keyboard focus on desktop and web. So each row's Remove button becomes a "…" menu holding Move up, Move down and Remove, which a keyboard reaches.

**Alternatives:**
- Hand-written drag with `detectDragGesturesAfterLongPress`. Rejected by the repo's prefer-libraries rule.
- Keep the arrows next to the handle. Rejected: the user chose drag with the arrows as accessibility actions.

## Risks / Trade-offs

- **[Frozen-column row heights drift between the two parts]** → On Compose each row is one `Row`, so it keeps one height. On iOS every cell of a split table is one line in the same fonts. A screenshot of the 7-column laps table on a phone, scrolled, checks it.
- **[Remove is one step deeper]** → It moves into the row's "…" menu with Move up and Move down, rather than a third control on every row. It stays red and still asks nothing, like the button did.
- **[Reorderable pulls a Compose version that conflicts with ours]** → Check the resolved Compose version after adding it. Gradle's resolution picks ours; if its API breaks, use an older release.
- **[Scope chip scrolled away]** → The status-bar tap returns to the top. This is accepted as the cost of showing the scope once.

## Migration Plan

UI only, with no data changes. Rolling back means reverting the commits and the dependency line.
