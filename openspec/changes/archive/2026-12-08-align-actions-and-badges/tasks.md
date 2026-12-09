# Tasks

## 1. Rules in DESIGN.md

- [x] 1.1 Add a "Create actions" section to DESIGN.md (one FAB for Record on Android; bar add icon for a page's own list; a leading filled button where making is the main act; the add row for a list inside a card; an outlined button in an empty state). Then extend Buttons with "a row's own action is outlined; text buttons only in dense status rows; a section's action is the heading's trailing text button". Verify by reading both sections against specs/ui/card-pages.
- [x] 1.2 Rewrite "Badges and audience" so the small badges are two kinds: `MarkBadge` for roles and labels, and `StatusBadge` for states with tones and icons. Update "Trail stewards" (the status badge, not ink and outline pills), "Club row" and "Event card" / "Event title block" (status badges). Verify that no DESIGN.md line still calls Cancelled, Time changed, Full, Pending or Retired a neutral badge (`grep -n "neutral badge\|neutral small badge" DESIGN.md`).

## 2. StatusBadge on both platforms

- [x] 2.1 Add `StatusTone`, and `StatusMark(text, tone, icon)` in `:app-common-api`. Add any missing `AppIcon`s (Schedule, Group, Archive, Closed as needed) and run `generateIosResources`. Verify with `:app-common-api:jvmTest` and `checkIosResources`.
- [x] 2.2 Add Compose `StatusBadge(text, tone, icon)` to `ui/adaptive` (Notice: secondaryContainer; Alert: errorContainer; the MarkBadge shape and a 14dp leading icon), and a `StatusBadge(mark)` overload in `:app-common-ui`. Add it to the AdaptiveControls screenshots and verify a UI test reads its text.
- [x] 2.3 Add iOS `StatusBadge` to `iosApp/iosApp/Design` (the same tones, `MarkBadge` shape, leading icon). Add it to `DesignGallery`, record its Design snapshots and look at them.

## 3. States move to StatusBadge

- [x] 3.1 Give club events, the club row's Pending, gear's Retired and Our trails' Open/Closed their `StatusMark`s in their Texts objects: `ClubEventTexts`, `ClubRowTexts` (`ClubRowBadge` role or status), `GearTexts`, `ClubStewardTexts`. Add or update their Kotlin tests for which tone each state gets (Closed alone is Alert).
- [x] 3.2 Compose: draw them with `StatusBadge` in `ClubRow`, `ClubEventCard`, `ClubEventUi`, `GearUi` / `GearItemRow`, and replace `ClubTrailsUi`'s `StatusPill` (keeping the posters' click and accessible name). Verify the affected UI tests (`:feature-club-ui:jvmTest`, `:feature-gear-ui:jvmTest`, `:app-common-ui:jvmTest`).
- [x] 3.3 iOS: the same in `ClubRow`, `ClubEventCard`, `ClubEventPageView`, `GearItemRow`, `GearItemView` and `ClubTrails` (replace `pill`; Post to several becomes `AppTextButton`). Verify the iOS build.

## 4. Create actions

- [x] 4.1 Move `ActionRow` from `feature/gear/ui` to `ui/adaptive` as `AppAddRow(label, onClick, help, enabled)`, use it for New collection, Add items and Mount a component, and rebuild Training zones' Add a sport on it with its help line. Verify the gear and settings UI tests.
- [x] 4.2 iOS: add `AddRow` to `Design/` (with DesignGallery), and use it for New collection, Add items, Mount a component and Add a sport's menu label. Verify the iOS build.
- [x] 4.3 Move Create club to the Clubs bar: an add icon beside Search when `canCreate` (Compose `ClubsHomeUi`, iOS `ClubsHomeView`), and remove the trailing Create club from Your clubs and Discover on both platforms (first checking whether Discover is also a screen of its own). Update the club UI tests to find Create club by its bar icon's content description.

## 5. Row actions and Import

- [x] 5.1 Sensors' Forget becomes an outlined pill (Compose `SensorsUi`, iOS `SensorsView`). Verify the Sensors UI test still finds and taps Forget.
- [x] 5.2 Import activity: Choose files is a filled button with the formats hint under it while nothing is picked, and Choose other files is outlined after (Compose `PickSection`, iOS `ImportPickSections`). Verify `ImportActivityUiTest` and the batch form test.

## 6. References and checks

- [x] 6.1 Re-record the Android screenshot references (`:androidApp:updateDebugScreenshotTestDefaultTestSuite`), look at every changed image, and verify `testDebugScreenshotTestDefaultTestSuite` passes.
- [x] 6.2 Re-record the iOS snapshots on the iOS 26.0 simulator (a full `xcodebuild test` run to record, then one to compare), look at the changed images, and verify every suite passes.
- [x] 6.3 Run `./gradlew format` then `./gradlew check`, and verify it passes.

## Workflow follow-up

- Archive the change, syncing its specs, once reviewed.
