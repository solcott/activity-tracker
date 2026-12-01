# Design

## Context

DESIGN.md names the rules: Strips, Stat Block, Card pages, Wide windows, the colour rules, Read and edit, Badges and audience. See proposal.md for why. The code today:

- **Compose summary strips:** `StripCard`, `StripDivider` and `FoldStrip` are `internal` to `feature/settings/ui` (`ZoneStripsUi.kt`). Edit profile copies them as `DetailStrip`, and threshold history as `GroupCard`.
- **Compose metric strips:** `PageCardUi` and `CardHeader` in `app/common/ui/.../detail/PageCardsUi.kt` own the activity page's strips, with a rotating chevron and a no-bounce spring.
- **iOS:** has no strip view. `ZoneRows`, `TrainingZonesView` and `EditProfileView` each write the same `DisclosureGroup` label. `ThresholdHistoryView` hand-builds a button header. `ActivityPageCards.CardHeaderRow` is the figure strip.
- **Stats:** none are shared. `FigureBlock` puts the label first on both platforms, while profile counts put the value first.
- **Zone bars:** `ZoneStripsUi.ZoneBarUi` and `ZoneRows` draw zone bars in brand shades. `ui/chart/ZoneBars.kt` holds the zone palette.

## Goals / Non-Goals

**Goals:**
- One strip, one stat and one set of layout measures per platform.
- Every flagged screen moved onto them.
- `cpdCheck` no longer reports the strip copies.

**Non-Goals:**
- No new screens and no content changes beyond the owner's "Add…" rows.
- No change to what the trail page's section tree shows. Its tree rows stay list rows, and only its details fold becomes a summary strip.
- No Android/iOS pixel parity. Each platform keeps its idiom, and iOS summary strips keep the system disclosure chevron.

## Decisions

- **Promote, don't rewrite.** The settings strip is the most complete summary strip, so it moves to `ui/adaptive` as `AppSummaryStrip` / `AppStripCard` / `AppStripDivider`. It takes the activity page's rotating chevron and spring, which become `StripMotion`.
  - Alternative considered: generalise `PageCardUi`. Rejected: it is one strip per card with figures, which is a different shape.
- **Two strip kinds, one behaviour.** Summary and figure strips stay separate components, because their content differs. They share the chevron, the motion and the semantics helper, so they can't drift again.
- **Open state stays where it is.** Edit profile and the zones keep `rememberSaveable` in the UI. The activity page and threshold history keep presenter state, because their events (section chips, Expand all) need it.
  - `AppStripCard` takes `openKey` and `onOpen`, so it doesn't care which holds the state.
- **`AppStat`, value over label.** `FigureBlock` becomes a call to `AppStat`, which flips the hero and open card headlines in one place.
  - Tables keep `LabelValueRow`.
- **Zone colours from `ZoneBars.kt`.** The settings bar reads the zone palette by zone index. The widths and summaries from `67d1e478` stay; only the colours change.
  - iOS gets the palette as catalog colours (`Zone0Color`…`Zone6Color`), generated beside `GradeBand*` by `generateIosResources` so the two can't diverge.
- **iOS stays system-first.** A summary strip is a `DisclosureGroup` with `StripLabel`, and a card is a grouped `Section` with `cardSpacing()`.
  - `AppCard` stays for the rare card outside a list.
  - DESIGN.md is updated to say iOS cards are sections.
- **Headers own their gap.** `AppSectionHeader` adds its 8dp bottom gap itself, so callers drop `spacedBy` wrappers.

## Risks / Trade-offs

- [Many screenshot and snapshot references change at once] → Land the work one concern per commit (colour, strips, stats, headings, spacing, rows), each with its own regenerated references, reviewed by eye.
- [Promoting to `ui/adaptive` exposes new public API, so `composeStabilityCheck` and detekt apply] → Keep parameters stable: lambdas and `ImmutableList`s only.
- [Flipping `FigureBlock` changes the activity hero that the user has just approved (the mosaic brief)] → The user chose value-over-label on 2026-11-30; note this in the activity page surface brief.
- [Zone colours in iOS's catalog] → They are generated from Kotlin, so a mismatch fails `checkIosResources`.

## Migration Plan

Work in phases: shared components first, then screens. Each phase ends with `check` green, plus the iOS build and snapshots. Nothing is persisted, so rolling back means reverting commits.
