# Proposal

## Why

The redesigns of 2026-11-20 to 11-30 converged on one page vocabulary: cards of folding strips under plain section headings, with numbers leading. They covered the activity page, profile and edit profile, the zone pages, threshold history, the segment boards and the trail pages. Each surface built that vocabulary by hand, and it has already drifted:

- **Strips:** four near-copies in Compose and about six in SwiftUI. They use three chevron behaviours and three motions.
- **Stats:** some put the label first, others the value.
- **Zones:** the settings zone bars are a violet ramp, while the activity page uses the zone palette.
- **Colour:** violet and amber appear on static text.
- **Headers:** iOS group headers are still bare small-caps `Text`.
- **Spacing:** the gaps between headings and cards vary.

DESIGN.md now names the rules (Strips, Stat Block order, Card pages, Wide windows, the colour rules, Read and edit, Badges and audience). This change makes the code follow them, so the next redesign starts from shared parts instead of a fifth copy.

## What Changes

**Shared parts, Compose (`ui/adaptive`):**
- `AppStripCard`, `AppStripDivider`, `AppSummaryStrip`, with one rotating chevron and one `StripMotion`.
- `AppStat`.
- Shared side-pane and cap measures.
- `AppSectionHeader` owns its 8dp gap.

**Shared parts, iOS (`Design/`):**
- `StripLabel`, `FigureStripHeader` and `stripMotion`.
- `StatBlock`.
- `MarkBadge` and `SportCapsule`.
- `AudienceMark` and `NoticeChip` move into `Design/`.
- All of these, plus the zone bar, are added to the design gallery.

**Screens:**
- Edit profile, the zone pages, threshold history and the trail page's details fold move onto the shared strip on both platforms.
- The activity page's metric strips share its chevron and motion.

**Stats:**
- The hero, open card headlines, threshold overview tiles and the feed card's stats put the value over the label.
- Segment and leader figures are semibold, through the shared stat.

**Colour:**
- Zone bars and zone labels use the training-zone palette everywhere.
- Violet comes off sport labels, ranks, change lines, source notes and the "Trail details" caption.
- Amber comes off warnings, leader titles, PR badges and the selected segment line.
- iOS screens lose their colour literals and fixed font sizes.

**Headings and spacing:**
- Every iOS group header is `SectionHeader`.
- Groups in threshold history and Training zones get real headings.
- Cards are 12dp apart and padded 16dp.
- Dividers come from one component.

**Rows:**
- Toggle rows and page-link rows are `AppListRow`.

**Read and edit:**
- The owner's empty About and sports show an "Add…" row.
- Read values wrap to the strip summary's two lines.

## Capabilities

### New Capabilities
- `ui/card-pages`: how a page of cards looks and behaves on every shell. It covers:
  - summary and figure strips, and how they open
  - stat order
  - card and heading rhythm
  - zone and brand colour roles on those pages
  - read and edit parity
  - audience markers

### Modified Capabilities
- `ui/ios-design-system`: the native design system gains the strip, stat, badge, sport capsule and audience views, and the design gallery shows them.

## Impact

**Compose:**
- `ui/designsystem` (adaptive)
- `app/common/ui`: page cards, `ActivityCard`, `RankBoards`, `AudienceMark`
- `feature/profile/ui`
- `feature/settings/ui` and `feature/settings/api` (ZoneBar docs)
- `feature/detail/ui`
- `feature/segment/ui`

**iOS:**
- `iosApp/iosApp/Design`
- `iosApp/iosApp/Screens`: activity page, profile, edit profile, zones, threshold history, segment, path, trail reports, segments map
- `iosApp/iosApp/Previews/DesignGallery.swift`

**Tests:** Android screenshot references and iOS snapshots change for every touched screen.

No lexicon, AppView or data change.
