# Tasks

## 1. Invite people's search

- [x] 1.1 Compose: draw `ClubInvitePeopleUi`'s query with `SearchField` (placeholder `club_invite_search_hint`, no autofocus), above the message field
- [x] 1.2 iOS: move `ClubInvitePeopleView`'s query to `.searchable(text:placement: .navigationBarDrawer(displayMode: .always), prompt:)` on the list while `canInvite`, leaving the message alone in the first section
- [x] 1.3 Re-record the Invite people screenshots and snapshots and check the field and its clear button

## 2. Tables keep their first column

- [x] 2.1 Compose: make `TableFrame`/`TableCells` freeze the first column when the table scrolls (each row one `Row`, its other cells scrolling on a shared `ScrollState`), with `edgeFades` on the scrolled part only. A wide first column still scrolls whole, and the fitting case is unchanged
- [x] 2.2 Add a UI test (jvmTest) that scrolls a 7-column laps table at phone width and asserts the Lap header stays at its x while the Ascent header moves into view
- [x] 2.3 iOS: in `LapTableView`'s scrolling fallback, draw the first column outside a horizontal `ScrollView` holding the rest, with every cell and header one line in both parts so their rows stay level, and `.sidewaysEdgeFades()` on the scrolled part
- [x] 2.4 Re-record the All data and activity page table screenshots and snapshots, checking a scrolled phone table (rows aligned, Lap column fixed): an unscrolled table draws as before, so no reference changed, and the Compose UI test checks it scrolled

## 3. iOS feed scope

- [x] 3.1 Remove `.toolbarTitleMenu` and `scopeMenu` from `FeedPage`, so the title only names the scope and the leading scope chip is the one place to pick it
- [x] 3.2 Update DESIGN.md's feed entry if it describes the title menu on iOS
- [x] 3.3 Re-record the feed snapshots that change

## 4. Drag to reorder on Compose

- [x] 4.1 Add `sh.calvin.reorderable:reorderable` (3.1.0) to `gradle/libs.versions.toml` and `:feature-gear-ui`'s `commonMain`. Run `kotlinWasmUpgradeYarnLock` if the wasm lock changes. Confirm the resolved Compose version is still ours
- [x] 4.2 Draw `EditGearCollectionUi`'s members with `ReorderableColumn`. Each row keeps Remove and gets a drag handle after it, at its trailing end (no semantics of its own). Send `EditGearCollectionEvent.Move(from, to)` once on settle, and allow no dragging while the form is disabled
- [x] 4.3 Replace the visible Up and Down buttons with Move up and Move down custom accessibility actions on each row (none past either end), using the existing strings
- [x] 4.4 Add a UI test that runs a row's Move up custom action and sees the Move event, and checks that the first row has no Move up and the last no Move down (the save bar's "1 change" after a move is the presenter's, already tested; no drag test, since the move is sent by the library on settle)
- [x] 4.5 Record in DESIGN.md that ordered lists reorder by dragging a handle on every platform, with Move up and Move down as accessibility actions
- [x] 4.6 Re-record the Edit collection screenshots
- [x] 4.7 Fold each row's Remove into a "…" menu with Move up and Move down (none past either end), so a keyboard alone can reorder on desktop and web, with a UI test that moves and removes through it, and re-record the Edit collection screenshots

## 5. Verify

- [x] 5.1 Run `scripts/gradlew-queued.sh format`, then `scripts/gradlew-queued.sh --continue check`, and the iOS snapshot suites for Invite people, the feed, All data and the activity page (once the build hold has lifted)
- [x] 5.2 Run `openspec validate small-ui-fixes --strict`
