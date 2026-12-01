# Tasks

## 1. Rules

- [x] 1.1 Write the named rules into `DESIGN.md`: Strips, Stat Block order, Card pages, Wide windows, the Violet/Zone/Semantic colour rules, Read and edit, Badges and audience, and one row component. Add a pointer in `.agents/rules/adaptive-ui.md`. Verify: `scripts/check-agent-sync.sh` passes.
- [x] 1.2 Note in the activity page surface brief (`.impeccable/surfaces/itytracker-app-detail-activitydetailui-kt-c2523e45.md`) that the hero now puts the value over the label (decided 2026-11-30). Verify: the brief's FIRST VIEWPORT line says so.

## 2. Shared Compose components

- [x] 2.1 Add `AppStripCard`, `AppStripDivider` and `AppSummaryStrip` to `ui/designsystem/.../ui/adaptive/AppStrip.kt`. Promote them from `ZoneStripsUi.kt`, with one rotating `ChevronDown` in `onSurfaceVariant`, a shared `StripMotion`, one-control semantics with an expanded state, and `openKey`/`onOpen`. Delete the settings internals. Verify: a jvmTest UI test opens and closes a strip and asserts the expanded semantics, and `ZoneStripsUi` callers compile.
- [x] 2.2 Make `CardHeader` in `app/common/ui/.../detail/PageCardsUi.kt` use the shared chevron and `StripMotion`. Verify: the activity detail UI tests pass.
- [x] 2.3 Add `AppStat`: value over label, semibold, tabular figures, muted label. Verify: a component screenshot preview at `@PreviewComponentVariants`.
- [x] 2.4 Share the 400dp side pane, the 1040 cards cap and the 640 two-up threshold beside `ReadableWidth.kt`, used by `ActivityDetailUi.kt` and `ProfileUi.kt`. Verify: there are no local `SIDE_PANE_WIDTH` constants left (grep).
- [x] 2.5 Make `AppSectionHeader` own its gap: 4dp above rows by default (`AppListHeaderGap`, since a row's highlight inset adds the rest) and 8dp above a card (`AppSectionHeaderGap`). Verify: no screenshot reference changes until a card page opts in (8.1).

## 3. Shared iOS views

- [x] 3.1 Add `Design/Strip.swift`: `StripLabel`, `FigureStripHeader` (from `ActivityPageCards.CardHeaderRow`) and `stripMotion`. Replace the label copies in `ZoneRows.swift`, `TrainingZonesView.swift` and `EditProfileView.swift`. Verify: the app builds and `lintNonKotlin` passes.
- [x] 3.2 Add `Design/StatBlock.swift`, `MarkBadge` and `SportCapsule`. Move `AudienceMark` and `NoticeChip` into `Design/`. Replace `ProfileBadge`, the hand badges (`ActivityPage.swift`, `ActivityCardView.swift`) and the profile's sport capsule copy. Verify: the app builds.
- [x] 3.3 Zone colours in the iOS asset catalog. Already there (`ZoneRecoveryColor`…`ZonePurpleColor`, read through `Design/ZoneColors.swift`, with the tone from Kotlin's `ZoneTone`). Verify: `ZoneColors` covers every `ZoneTone`.
- [x] 3.4 Add strips, the stat block, the badges, the capsule, the audience mark, the notice chip and the zone bar to `Previews/DesignGallery.swift`, with snapshots. Verify: the gallery snapshot suite records, then compares on iOS 26.0.

## 4. Colour roles

- [x] 4.1 Move zone bars and Z labels to the zone palette: `ZoneStripsUi.kt` `ZoneBarUi`, the `feature/settings/api` `ZoneBar.kt` docs, `ZonesUi.kt` labels and `ZoneRows.swift`. Verify: the zone page screenshots and snapshots show palette colours, and match the activity page's zone times.
- [x] 4.2 Take violet off static text: the sport type (`ActivityDetailUi.kt`, `ActivityPage.swift`), the threshold change line and the Current pill text (`ThresholdHistoryUi.kt`, `ThresholdHistoryView.swift`), the trail detail note and icon (`TrailDetails.kt`, `TrailDetailsSection.swift`), the Trail details caption (`PathUi.kt`, `PathPage.swift`), the rank (`SegmentPage.swift`) and the effort span bar (`ActivityPage.swift`). Verify: grep for primary and `.tint` on those lines, and regenerate references.
- [x] 4.3 Take amber off non-kudos: "now hidden" becomes muted with an icon (`EditProfileUi.kt`, `EditProfileView.swift`), the `LeaderCard` title (`RankBoards.kt`, `RankBoards.swift`), the PR badge (`SegmentEffortsUi.kt`, `SegmentPage.swift`) and the place status label (`PlaceStatus.kt`, `PlaceFooterParts.swift`). Podium ranks, the Mayor's crown and the selected segment among violet lines stay amber as highlights (DESIGN.md "Amber Is Kudos"). Verify: regenerate references and review them.
- [x] 4.4 Remove iOS colour literals and fixed font sizes: every `.red` in `Screens/` and `Design/` becomes `.error` (`Design/AppColors.swift`), the route marker RGB moves to `RouteColors` in `Design/`, and Edit profile's photo badge scales with Dynamic Type. The photo viewer's black, the shadow on a mark over a photo and the range slider thumb's shadow stay (DESIGN.md "Semantic Colours Only"). Verify: grep `Screens/` for `Color(red:`, `.orange`, `.red` and `.system(size: 12` and find none.

## 5. Strips on every page

- [x] 5.1 Move Edit profile's `DetailStrip` onto `AppSummaryStrip`/`AppStripCard`. Verify: Edit profile UI tests, the one-open rule and the invalid strip opening itself.
- [x] 5.2 Move the zone pages and Training zones onto the shared strip. Training zones opens with every strip closed; a zone page opens its first kind, as its redesign chose (at most one open either way). Verify: settings UI tests and screenshots.
- [x] 5.3 Move threshold history's `GroupCard` onto `AppSummaryStrip`, keeping presenter `ToggleGroup`/`ToggleAll`. On iOS, replace the custom header with a `DisclosureGroup` and `StripLabel`. Verify: threshold history tests and snapshots.
- [x] 5.4 Make the trail page's details fold a summary strip on both platforms, leaving the section tree as rows. Verify: path page tests and snapshots.
- [x] 5.5 Run `cpdCheck`. Verify: `build/reports/cpd/cpd.txt` and `cpd-swift.txt` list no strip duplicates.

## 6. Stats

- [x] 6.1 Make `FigureBlock` (`PageUi.kt`) and iOS `FigureBlock` (`ActivityPageCards.swift`) use `AppStat`/`StatBlock`, value over label. Verify: activity page screenshots and snapshots.
- [x] 6.2 Make the threshold overview tiles, `StatsRow` (`ActivityCard.kt`, and the native card's stats), the segment figures (`SegmentUi.kt`) and `LeaderCard` (`RankBoards.kt`, `RankBoards.swift`) use the shared stat. Verify: screenshots and snapshots, plus the feed card UI tests.

## 7. Headings

- [x] 7.1 Replace bare `Text` section headers with `SectionHeader` on iOS: `ActivityPage.swift`, `ActivityPageCards.swift`, `ProfilePage.swift`, `SegmentPage.swift`, `TrailContributions.swift`, `TrailReportsSection.swift`. Give "Trail conditions" one style. Verify: grep for `Section(header: Text` and snapshots.
- [x] 7.2 Compose: threshold history's groups and Training zones' Visibility and History cards name themselves through their strip or row title (a title naming its card stays inside it), and turn the in-card `titleSmall` labels into strip titles or row labels (`EditProfileSportsUi.kt`, `TrainingZonesUi.kt`, `ThresholdHistoryUi.kt`, `PathConditions.kt`). Verify: screenshots.

## 8. Spacing and rows

- [x] 8.1 Make cards 12dp apart in Edit profile and the zone pages, and drop the `spacedBy` heading wrappers. Verify: screenshots.
- [x] 8.2 Set card padding to the rule: `SegmentUi.kt`, `RankBoards.kt`, `PathConditions.kt`, `TrailDetails.kt`, `EditProfileUi.kt`, iOS `CombineBanner`. Draw dividers with `AppStripDivider`. Verify: screenshots and snapshots.
- [x] 8.3 Make toggle rows and page-link rows `AppListRow`: Approve followers (`EditProfileUi.kt`), auto-update (`ZonesUi.kt`) and the History link (`TrainingZonesUi.kt`). Verify: UI tests find the switch by role, and screenshots.

## 9. Read and edit

- [x] 9.1 Add the owner's "Add…" rows for empty About details and sports on the profile, on both platforms, and wrap About values to two lines. Add the strings, the `ProfileTexts` and samples in `:app-fixtures`. Verify: profile UI tests for the owner and a visitor, screenshots and snapshots.

## 10. Integration

- [x] 10.1 Run `./gradlew check` (gradle-runner) and `xcodebuild test` on iOS 26.0. Verify: both are green with reviewed references.
- [x] 10.2 Review the touched pages, compact and expanded, light and dark, through the regenerated Android screenshot references and the iOS 26.0 snapshots (not live Hot Reload or Simulator captures), and run the `impeccable:impeccable-finish-reviewer` agent against DESIGN.md. Verify: the reviewer's findings are fixed or recorded as decisions.
- [x] 10.3 Refresh `.impeccable/design.json` with the `impeccable:impeccable-documenter` agent. Verify: the sidecar lists the strip and stat components.

## Workflow follow-up

- Archive the change once its tasks are done (`/opsx:archive`).
