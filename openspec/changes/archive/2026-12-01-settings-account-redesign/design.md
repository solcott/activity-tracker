# Design

## Context

- **The Settings list** (`SettingsUi.kt`, iOS `SettingsView`) is `AppListSection`s of `AppListRow`s in a fixed order: Account, General, Privacy & sharing, Training, Safety, then Moderation where offered (`ui/settings-layout`). Rows summarise their page from `SettingsTexts`.
- **The split:** on wide windows the list sits beside its page (`SettingsListDetailDecoration`, and on iOS the presenter host's `SettingsSplit`).
- **The pages today:**
  - Activity defaults: a field and picker per detail, each with repeated help.
  - Privacy zones: a name and radius menu per zone, and no map. The iOS spec says a zone's centre isn't shown.
  - Segments & groups: switches plus a three-way segmented control, with long notes.
  - Account and Leave: mostly prose.
- **The shared strip exists already** (`AppStripCard`, `AppSummaryStrip`; iOS `StripLabel` in a `DisclosureGroup`) from `design-consistency`.
- **A zone's stored centre is offset** from the place chosen, by up to half its radius, and the place itself is never stored (`profile/privacy-zones`). The client only ever has the stored, offset centre.
- **Directions:** the chosen direction is in `.impeccable/surfaces/ctivitytracker-app-settings-settingsui-kt-419f0561.md`, and the new DESIGN.md entries are Choices in a strip, Explanations and Settings search.

## Goals / Non-Goals

**Goals:**
- Every Settings page in this group is cards of rows and strips. Their choices are lists in the strip, and their explanations are one line with More.
- One search over every setting in the Settings tree, whose matches can be changed in place.
- Privacy zones shows its zones on a map.
- Both UIs draw the same content and words, chosen in Kotlin.
- Every behaviour and condition in `ui/settings-layout`, `auth/account-page`, `auth/leaving` and `profile/privacy-zones` stays: saving, caps, sign-in-again notes, failures and the split.

**Non-Goals:**
- Adding a zone by picking a point on the map. Adding stays from an activity or the current location.
- Gear, Training zones, threshold history, and the blocked and muted lists. Gear is `gear-redesign`; the others are done or `people-redesign`. Search does find their settings and rows.
- Searching anything outside Settings (activities, people, segments).
- Changing the list's section order.

## Decisions

**1. Search runs over an index of settings defined in Kotlin.**
- **The index:** `SettingsIndex` in `feature/settings/api` lists each searchable item with:
  - its page;
  - its title and keywords, as `AppText`, so matching uses the shown, translated words;
  - its kind: a page link, a toggle, a choice strip or a value row;
  - a key the presenter uses to read and change it.
- **Matching:** case- and accent-insensitive, on words starting with the query, across title and keywords.
- **Presenter:** `SettingsPresenter` owns the query (`TextFieldState`) and builds the results from the index and the current values, grouped by page in list order.
- **Changing in place:** a match is changed through the same holders the pages use, so a change from search saves, fails and is capped exactly as on its page. That means `DefaultVisibilitySettings`, the segment and grouping prefs, the zones and units.
- *Alternative:* a full-text search of each page's composed UI. Rejected: iOS has no Compose tree, and matches must be the settings themselves, not screens.

**2. Pages' holders move up to where search can reach them.**
- **Live data:** Settings already reads the summaries' sources. Search needs the values and the change events of Activity defaults, Segments & groups, Privacy zones' radii and Hide start and end, and Units.
- **One holder per page:** each page's state holder becomes a `remember…` holder (`compose-screens.md`, "Producers") used by both its page presenter and `SettingsPresenter`, so there's one source of truth and one write path per setting.
- **Laziness:** search builds results only while a query is typed, so Settings reads nothing extra until then.

**3. Choices in a strip are one shared part.**
- `AppChoiceList` (`ui/adaptive`) draws an open strip's choices as rows, each with a radio, a title and a one-line description.
- Its iOS counterpart is `ChoiceList` (`iosApp/iosApp/Design`): a `Picker` with `.inline` style inside the `DisclosureGroup`, each option a `VStack` of title and description, so VoiceOver reads it as a picker.
- Capped choices (a detail can't be wider than its activity) show disabled with their reason, as today.
- *Alternative:* keep segmented controls and shorten labels. Rejected: the descriptions are the point, and translations grow.

**4. Explanations fold under More with one shared part.**
- `AppExplanation` / `Explanation` draws one line, then More, which opens the full text in place with the strip motion.
- Each explanation's one line and full text are separate strings, so neither is cut mid-sentence.
- **Leave is the exception:** what leaving deletes and keeps stays fully visible. The consequences of a destructive action are never folded, and `auth/leaving` requires them to be listed before confirming.

**5. Privacy zones' map draws the stored circles.**
- The page gains a map card (`RouteMap`-style shared value `ZonesMap` in `feature/settings/api`) with each zone's stored centre and radius as a dashed ink circle labelled with its name, fitted to all zones.
- It's drawn with the shared Compose map and `RouteMapView`'s MapKit, through the same `liveMaps` / inspection fallbacks, so previews, screenshots and snapshots load no tiles.
- **Why showing the centre is safe:** the circle is the stored, offset one, which is exactly the area activities hide from others. Nothing new is revealed, and the athlete's chosen point never existed on the device after saving.
- **What changes in the spec:** this replaces the iOS rule that a zone's centre isn't shown.
- *Alternative:* a list only (the old page). Rejected by the user.

**6. Activity defaults is a card of strips.**
- New activities, then one strip per detail category. Each summarises its audience and opens to `AppChoiceList` with the four audiences and their descriptions. The locked and Followers notes keep their words, as explanations.
- The split's default page (Activity defaults beside an unselected list) is unchanged.

**7. Segments & groups.**
- Each consent is a toggle row with its explanation. Toggles follow their existing conditions (leaderboards only while matching is on).
- Grouping is a choice strip: Off, People I follow, Anyone.
- Sign-in-again notes replace the one line while they apply.

**8. Account.**
- Cards of rows: the identity card (avatar, name, handle), DID with Copy, server, and sign-in state with Sign in again when needed.
- Then "Password and security" as an explanation naming the PDS host, and Export your data as a row with its explanation.
- Then Sign out, and a Leave row.
- Sign-out and sign-in-again questions are unchanged (`auth/account-page`).

**9. Leave and Left elsewhere** keep their flows. They become cards of rows with the full deleted / stays lists visible (decision 4) and the typed handle confirmation.

## Risks / Trade-offs

- **[Search's index can drift from the pages]** → A test asserts every `SettingsIndex` entry's key resolves to a live value and event, and every page's settings appear in the index (one table, checked like `ContentLoadingConformanceTest`).
- **[Hoisting page holders into Settings costs reads]** → They read only while a query is non-empty (decision 2), and the summaries already read most sources.
- **[A map of zones makes the athlete's area visible on screen]** → The user chose it knowing this. The circles are the offset ones, and the map's tiles are requested from the same provider every activity map already uses near those places.
- **[Choice lists make open strips taller]** → Only one strip opens per card (DESIGN.md), and the descriptions are one line.
- **[More hides consent text]** → The one line states what is shared. More is one tap and opens in place, and Leave's consequences are never folded.

## Migration Plan

UI and contracts only: no lexicon, AppView or stored-data change. Settings already saved keep their values.
