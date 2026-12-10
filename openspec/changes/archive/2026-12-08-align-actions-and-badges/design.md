# Design

## Context

See proposal.md for why. What the code has today:

- **Badges.** One quiet badge per platform: `MarkBadge` in `:app-common-ui` (`surfaceContainerHighest`, 4dp corner, `labelMedium` in `onSurfaceVariant`, optional icon) and `MarkBadge` in `iosApp/iosApp/Design` (`secondarySystemFill`, 6pt continuous corner). Every role and state goes through it: `ClubRowTexts.rowBadge` (Owner, Admin, Moderator, Pending), `ClubEventTexts.badges` (Cancelled, Time changed, Full), `gear_retired`, `PeopleTexts.badge`, the event answer and thread badges. Our trails draws its own `StatusPill` (`ClubTrailsUi.kt`, `ClubTrails.swift`): Closed filled in ink, Open outlined. The trail page's `StatusBand` (`TrailConditions.kt`) already draws Closed on `errorContainer` with `AppIcon.Closed`, and Open one tonal step up with `AppIcon.Check`.
- **Create actions.** Feed's Record is a raw Material `ExtendedFloatingActionButton` on Android only; iOS puts it in Feed's "+" menu. Gear has a bar "+". Clubs home and Discover end with `CreateClubButton` / `CreateClubRow`, an outlined button after the list. New event and New thread are filled `AppButton`s leading their lists. The "+" text row is `ActionRow`, internal to `feature/gear/ui`; Training zones' `AddSportRow` is hand-built; on iOS each is a plain `Button` with a `Label`.
- **Row actions.** Almost all are already outlined (`AppSecondaryButton`, iOS `small: true`). Sensors' Forget is an `AppTextButton`. Uploads' Cancel and Send again are `AppTextButton`s in dense rows. Section actions already use `AppSectionHeader(trailing:)` / `SectionHeader(trailing:)`, except iOS Our trails' Post to several, a plain footnote `Button`.
- **Import.** `PickSection` (Compose) puts the formats hint above an outlined Choose files. iOS `ImportPickSections` draws it as a list-row `Button` with a `Label`.

## Goals / Non-Goals

**Goals:**
- One component per badge kind on each platform, so a state can't be drawn as a role by accident.
- One shared add row per platform, and the four "+" rows built from it.
- DESIGN.md states the create-action, row-action and badge rules that the specs hold.

**Non-Goals:**
- No change to the action row (likes, comments), the person row's follow button, or the visibility badge.
- No new FAB wrapper. Record stays the only FAB, and it is already Android-only.
- No change to Uploads' text buttons. The rule keeps them.

## Decisions

### Keep `MarkBadge` as the role badge; add `StatusBadge`
The proposal names the quiet badge `RoleBadge`. But `MarkBadge` also carries "Follows you", PR marks, counts, "Current" and the answer badge, and "role" would be a wrong name for those. So `MarkBadge` keeps its name and is documented as the quiet badge for roles and labels. The new `StatusBadge` is the only way to draw a state. This avoids renaming about 30 call sites for no change in look.

Alternative considered: renaming it to `RoleBadge`. That's churn, and the name is wrong for PR marks and counts.

### `StatusMark(text, kind)` in Kotlin; `StatusBadge` draws it
- `StatusMark` (`:app-common-api`, `app.ui`) holds the state's words and a `StatusKind` (Pending, Cancelled, TimeChanged, Full, Retired, Open, Closed). Its `alert` says which take the error tint: Closed alone. The kind is an enum each UI maps to its own icon, as `AudienceIcon` is, since `:app-common-api` has no `AppIcon`.
- Compose: `StatusBadge(text, icon, alert)` in `ui/adaptive` (no app types): `secondaryContainer` / `onSecondaryContainer`, or `errorContainer` / `onErrorContainer` when `alert`, the trail band's colours. `StatusBadge(mark)` in `:app-common-ui` maps the kind to its icon.
- iOS: `StatusBadge(mark:)` in `Design/`: the `secondaryContainer` colour with primary text, or `.error` on `.error` at 12%, as the trail band.
- Both keep `MarkBadge`'s shape and size (4dp, `labelMedium`; iOS 6pt continuous, `.caption.weight(.medium)`) and lead with the icon.
- Icons: Pending and Time changed a clock (new `AppIcon.Schedule`), Cancelled a cross, Full two people, Retired an archive box (new `AppIcon.Archive`), Open a check, Closed the closed sign.
- The texts return marks: `ClubEventTexts.badges` (and the event page's `badges`), `GearTexts.retired`, `ClubTrailRow.statusMark`.

Alternative considered: one tone (Notice) for everything. The user chose to match the trail page's band, so Closed is Alert.

`VisibilityBadge` also uses `secondaryContainer`. It sits only on content items and carries no icon, so the two don't meet on one row. DESIGN.md records the difference.

### Club rows show role or Pending in one slot
`ClubRowTexts.rowStatus` gives Pending as a `StatusMark` and null for a role, so a row draws `rowStatus` as a `StatusBadge` or else `rowBadge` as a `MarkBadge`. `rowBadge` stays the text the row reads aloud.

### The add row moves to the design system
- `ActionRow` moves from `feature/gear/ui` to `ui/adaptive` as `AppAddRow(label, onClick, help = null, enabled)`: a card row with `highlight(Fill)`, the add icon and its label in primary, and an optional muted help line.
- Add a sport uses it with its help line, as the anchor of its menu. Its hand-built Row goes.
- iOS gets `AddRow` in `Design/`: a list row `Button` with `Label`, the accent tint and an optional help line. New collection, Add items, Mount a component and Add a sport (as a `Menu` label) use it.
- `ProfileHeaderUi`'s `AddDetailsRow` and the sport pill are a different control (a chip on the profile header) and stay.

### Create club moves to the Clubs bar
- Compose: `ClubsHomeUi` adds `AppIconButton(AppIcon.Add, "Create club")` beside Search when `state.canCreate`.
- iOS: `ClubsHomeView`'s `pageTitle` actions add `AppIconButton(.add, label: .clubsCreate)`.
- The trailing `CreateClubButton` / `CreateClubRow` items go from Your clubs and from Discover as Clubs home shows it.
- Discover is a sub-screen that Clubs and Club search both show, so removing its button removes Create club from Club search too: it is a Clubs-tab action.
- Discover's `canCreate` field and `Create` event stay for now, unused by either UI.

### Our trails uses `StatusBadge`
- The private `StatusPill` (Compose) and `pill` (iOS) go.
- For posters, the badge is wrapped in the clickable that opens the status sheet. It keeps the minimum touch target and its accessible name ("Status: Closed, change").
- The heading's Post to several on iOS becomes `AppTextButton`.

### Sensors' Forget is outlined
Compose `SensorsUi` and iOS `SensorsView` switch Forget from `AppTextButton` to `AppSecondaryButton` (iOS `small: true`), as Un-ignore is.

### Import's Choose files becomes filled
- `PickSection` shows Choose files as `AppButton` while nothing is picked, with the formats hint under it as an `AppSectionFooter`-style muted line.
- Once picked, Choose other files is `AppSecondaryButton`, so Save stays the only filled action.
- iOS `ImportPickSections` mirrors this: `AppButton(wide:)` in a clear row, the hint in the section footer, and `AppSecondaryButton` after picking.
- The batch form's pick row is the "after picking" case.

## Risks / Trade-offs

- [Every screen with a badge changes its look, so screenshot and snapshot references churn] → Re-record per group, look at each changed image before committing, and keep the groups as separate commits.
- [`StatusMark` adds a type that Swift export must carry] → It is a plain class of an `AppText`, an enum held as a property and an `AppIcon`. The stub check in the iOS build catches a miss.
- [Removing Create club from the list's end hides it from people who don't scan the bar] → The empty state (a new athlete's notice) keeps saying what clubs are, and the bar icon has its accessible name. The user chose the bar.
