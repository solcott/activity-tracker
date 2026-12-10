# Design

## Context

See proposal.md for why. Every athlete-facing string is in `:ui-resources` `strings.xml`. The iOS String Catalog (`iosApp/iosApp/Localizable.xcstrings`) is generated from it by `generateIosResources`, so a copy change is one edit plus a regeneration. Most of the screens' words are chosen in shared Kotlin text objects (`AccountTexts`, `PlaceTexts`, `SegmentPageTexts`, `EditGearTexts`, `ImportBatchTexts`, `LinkedSensorTexts`), which the Compose UIs and the SwiftUI views both read. A rule changed there reaches both platforms; only layout changes (the DID fold, the card-level More, the Mayors line) need work in both UIs.

The explanation pattern today: `AppExplanation` (Compose, `:ui-designsystem`) and `Explanation` (SwiftUI, `Design/ChoiceList.swift`) each draw a line, then their own More, which opens their own rest. `SettingSwitch`/`SettingNote` (Compose `feature/settings/ui` `SettingsParts.kt`; iOS `SettingsParts.swift`) put one under each switch. These cards hold more than one explanation with a rest today:

| Page | Card | Explanations with More |
|---|---|---|
| Segments & groups | Segments | Find segments on my activities; age, weight and gender boards (leaderboards has a line only) |
| Activity defaults | Other apps | Share Public activities; Follow other apps' deletes |
| Clubs settings | (untitled) | Club feeds default; club stats default |

Account's two Mores are in two cards (Password and security, Your data), so per-card leaves both. They explain different things.

## Goals / Non-Goals

**Goals:**
- Each fix below lands on Compose and SwiftUI from one string or one shared rule.
- A card shows More at most once.

**Non-Goals:**
- The ATProto wording on sign-in and account creation. It's deliberate: the sign-in spec's promise names the account.
- "or DID" in Find athletes' prompt: searching by DID works, and the prompt says so.
- "records" in the export's and Leave's progress ("12 records deleted"). It's plain English there, and `ui/settings-layout` quotes it.
- Edit activity's "About it". `ui/card-pages` names it, and the critique didn't flag it.
- Any server or lexicon change.

## Decisions

### The copy, screen by screen

| # | Screen | Today | New | String(s) |
|---|---|---|---|---|
| 1 | Account › Signed in as | "DID" row with Copy | Folded "Technical details" strip at the card's end; open: "Account ID (DID)" over the DID, with Copy | `account_did` → "Account ID (DID)"; new `account_technical_details` "Technical details" |
| 2 | Account › Copy | "DID copied" | "Account ID copied" | `account_did_copied` |
| 3 | Segment sign | Active badge | No badge while active; Proposed, Duplicate, Archived keep theirs | `segment_status_active` removed |
| 4 | Starred segments row | "Ride, Run · Active" | "Ride, Run" ("Ride · Archived" when archived) | none (rule) |
| 5 | Dive site sign | Active badge | No badge while active | none (rule) |
| 6 | Mayors board | No explanation | "Whoever has the most efforts here in the period is Mayor. A tie goes to whoever reached it first." under the chips | new `mayors_explained` |
| 7 | Ignored devices | "Un-ignore" / "Un-ignore Garmin Edge 840" | "Stop ignoring" / "Stop ignoring Garmin Edge 840" | `gear_unignore`, `gear_unignore_named` |
| 8 | Ignored devices › More | "…Un-ignore one to be offered it again." | "…Stop ignoring one to be offered it again." | `gear_ignored_more` |
| 9 | Edit gear / Edit collection | "About it" | "Details" | new `gear_edit_about` (Edit activity keeps `edit_about_it`) |
| 10 | Edit gear | "Its usage" | "How you use it" | `gear_edit_usage` |
| 11 | Edit gear | "Its life" | "Retire or delete" | `gear_edit_life` |
| 12 | Import batch title | "Imported by Bob" | "Bob's imported activities" | `import_batch_title` → "%1$s's imported activities" |
| 13 | Activity defaults › Other apps | "Puts a summary of each Public activity in your repo as a for-my.space record, so other fitness apps can show it." | "Adds a summary of each Public activity to your account, where other fitness apps can show it." | `settings_sharing_line` |
| 14 | Other apps › More | "…deletes every record this app shared; records other apps wrote stay theirs." | "…deletes every summary this app shared; ones other apps wrote stay theirs." | `settings_sharing_more` |
| 15 | Every card with several Mores | More under each setting | One More at the card's foot | `explanation_more_label` stays; a group reads it too |

Each is checked against its spec. (6) restates `segments/segment-mayors`' ordering: most counted efforts first, ties to the earlier latest effort. (13) and (14) restate `feed/formy-mirror`: what is shared and that turning it off deletes this app's records only. Neither promises more than those specs.

### Card-level More: an explanation group

- **Compose:** a new `AppExplanationGroup { … }` in `:ui-designsystem`. It holds one `open` state and provides it through a CompositionLocal.
  - An `AppExplanation` inside it draws its line and, while the group is open, its rest. It draws no More of its own. It registers that it has a rest (a `DisposableEffect` keyed on `more != null`), so a note standing in for it (Saving…) doesn't count.
  - The group draws one More/Less after its content, in the same style and placement as today's, with `explanation_more_label`, and only while one of its explanations has a rest.
  - `SettingsCard` doesn't wrap its content by default. The three cards above opt in, so a card with one explanation keeps its More under its line, where it reads best.
- **SwiftUI:** the same split.
  - A view holds an `@Observable` `ExplanationGroup` as `@State` and puts it on the section with `.environment(\.explanationGroup, …)`.
  - `Explanation` reads it: inside a group it hides its own More and follows the group's `open`.
  - The group's More row (`ExplanationGroupMore`, after the section's switches) is told by its caller which explanations show, the ones no note stands in for. A `List`'s rows are hosted apart and can't report a preference up to their section, so registration from the explanation, as Compose does, isn't possible there.
- **Why not a page footer:** the user chose per card. It keeps each switch's rest beside it, which matters for consent text such as what matching shares.
- **Why Compose registers instead of taking `hasMore` from the caller:** the notes that stand in for a line (Saving…, Sign in again) change which explanations show. Registering from the explanation keeps the count true without each page computing it. On iOS the caller passes them, for the reason above.

### The DID fold

- **Compose:** `AccountUi`'s Identity card drops the DID row. It adds an `AppSummaryStrip` "Technical details" (no summary, closed by default, `rememberSaveable`) after Server, opening to the "Account ID (DID)" row with Copy.
- **iOS:** `AccountView` adds a `DisclosureGroup` "Technical details" in the same section.
- `AccountTexts.didCopy` keeps choosing Copy or the copied label.

### Status only when it says something

- **Kotlin:** `PlaceTexts.statusLabel` goes, and `status()` (already null for active) is used instead:
  - `PlaceSign.statusMark` returns `StatusMark?`, null for active. `PlaceSign.status` is already nullable, and both UIs already skip a null badge.
  - `SegmentPageTexts.heading` and `DiveSitePageTexts.eyebrow` use `AppText.dotted(listOfNotNull(...))`.
  - `StatusKind.Active` stays only if something else uses it. Otherwise it goes.
- The Proposed help line already exists (`segment_status_proposed_help`), so a proposed segment still says what it's waiting for.

### Mayors line

- `SegmentBoardTexts.mayorsExplained` (shared) is drawn under the chip row in `SegmentMayorsUi`'s header and in `SegmentMayorsView` above the entries, muted, at the page intro's style.
- It shows on an empty board too.

## Risks / Trade-offs

- **[Strings shared with `small-ui-fixes`]** It runs on another branch. Only the generated String Catalog is likely to conflict. → Re-run `generateIosResources` after either merges.
- **[A screenshot reference for every touched screen]** Account, Segments & groups, Activity defaults, Clubs settings, the segment and dive site pages, Starred, Mayors, Ignored devices, Edit gear and the import batch all change. → Re-record the Android references and the iOS 26 snapshots, and review each diff by eye.
- **[Swift tests pin strings]** For example, `GearPagesTextTests` expects "Un-ignore". → Update them with the strings, and grep the Swift and Kotlin tests for every old value.
- **[A group's More with no rest after a note]** If every explanation in a group is replaced by a note, the group's More must vanish. → Registration is keyed on the drawn explanation, and a test covers it.
