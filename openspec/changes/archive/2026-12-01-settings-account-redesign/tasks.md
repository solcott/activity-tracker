# Tasks

## 1. Shared parts

- [x] 1.1 Add `AppChoiceList` to `ui/adaptive`: rows with a radio, title and one-line description, unavailable options with their reason, and the whole row the target. Add `ComponentPreview` screenshots at normal and large text, light and dark. Verify: `./gradlew :androidApp:updateDebugScreenshotTestDefaultTestSuite`, then check the new references.
- [x] 1.2 Add `AppExplanation` to `ui/adaptive`: one line plus More, opening the full text in place with `StripMotion`. Add a UI test that More reveals the full text and a screen reader reads both. Verify: `./gradlew :ui-designsystem:jvmTest`.
- [x] 1.3 Add `ChoiceList` (an inline `Picker` with title and description per option) and `Explanation` to `iosApp/iosApp/Design` and the design gallery. Verify: gallery snapshots on iOS 26.0, light, dark and accessibility size.

## 2. Search

- [x] 2.1 Add `SettingsIndex` to `feature/settings/api`. Each entry has its page, title and keywords as `AppText`, its kind (page, toggle, choice, value) and a key, and `SettingsTexts` gives the results' group titles. Verify: unit tests for matching (case, accents, word starts, the shown language).
- [x] 2.2 Hoist the holders of Activity defaults, Segments & groups, Privacy zones' radii and Hide start and end, and Units into `remember…` holders (`app/common/presenter` or `feature/settings/presenter`) that the pages' presenters and `SettingsPresenter` share. Verify: the existing page presenter tests still pass unchanged.
- [x] 2.3 Give `SettingsPresenter` the query (`TextFieldState`) and results grouped by page in list order. Read values only while the query is non-empty, and send changes through the shared holders. Verify: presenter tests that:
  - "heart" finds Heart rate and the heart rate zones;
  - a change from the results saves, caps and fails as on its page;
  - an empty query reads nothing extra.
- [x] 2.4 Add a conformance test that every `SettingsIndex` key resolves to a live value and event, and that every setting on these pages is indexed. Verify: `./gradlew :feature-settings-presenter:jvmTest`.

## 3. Settings list

- [x] 3.1 Compose `SettingsUi`: the search field, the account card (avatar, display name, handle), sections in the existing order, and the results view (groups under page titles, each match drawn as its strip, toggle or row). Verify: UI tests for the order, the account card and a change from results, and `SettingsScreenshots` updated (loaded, searching, no matches, wide split).
- [x] 3.2 Native `SettingsView`: `searchable` bound to the query through a `TextFieldModel`, the account card, and results as native strips and rows. Verify: `SettingsSnapshotTests` updated on iOS 26.0, including searching and the iPad split.

## 4. Activity defaults

- [x] 4.1 Compose `ActivityDefaultsUi` as a card of strips with `AppChoiceList`, its notes as `AppExplanation`, and the locked and sign-in-again states. Verify: UI tests for capped choices and failure, and screenshots updated (loaded, capped, can't choose, failed, large text).
- [x] 4.2 Native `ActivityDefaultsView` with `DisclosureGroup` strips and `ChoiceList`. Verify: snapshots updated and checked.

## 5. Segments & groups

- [x] 5.1 Compose `SegmentsAndGroupsUi`: switches with `AppExplanation`, and grouping as a choice strip, keeping every condition and note. Verify: UI tests (leaderboards follow matching, saving, sign in again) and screenshots updated.
- [x] 5.2 Native `SegmentsAndGroupsView` the same. Verify: snapshots updated and checked.

## 6. Privacy zones

- [x] 6.1 Add `ZonesMap` to `feature/settings/api` (stored centres, radii, labels, bounds fitted to every zone) and give it to `PrivacyZonesState`. Verify: unit tests for the bounds of one and several zones and none.
- [x] 6.2 Compose `PrivacyZonesUi`: a map card drawing dashed ink circles with labels (the inspection fallback draws them on a plain ground), zone strips with radius choices and Remove, the Hide start and end strip, and notes as explanations. Verify: UI tests for adding and removing updating the map, and screenshots updated (none, one, several, can't change).
- [x] 6.3 Native `PrivacyZonesView` with MapKit `MapCircle`s behind `liveMaps` (a drawn stand-in in previews and snapshots), plus strips and Add a zone at my location as today. Verify: snapshots updated and checked, and the map checked on a simulator with a session.

## 7. Account, Leave and Left elsewhere

- [x] 7.1 Compose `AccountUi` as cards of rows with explanations, keeping export, sign-out and sign-in-again flows. Verify: UI tests for the questions still asked, and screenshots updated.
- [x] 7.2 Compose `LeaveUi` and `LeftElsewhereUi` as cards of rows, with Leave's deleted / stays lists in full and the typed confirmation. Verify: UI tests and screenshots updated.
- [x] 7.3 Native `AccountView`, `LeaveView` and `LeftElsewhereView` the same. Verify: snapshots updated and checked on iOS 26.0.

## 8. Design system record and checks

- [x] 8.1 Reconcile DESIGN.md's Choices in a strip, Explanations and Settings search entries with what shipped. Add that a destructive action's consequences are never folded (if not already added), and list `AppChoiceList` and `AppExplanation` in `.agents/rules/adaptive-ui.md`. Verify: DESIGN.md matches the built pages, and `.impeccable/design.json` is refreshed by the impeccable documenter.
- [x] 8.2 Run the impeccable finish review against the Settings surface brief on Android and iOS captures, and fix what it finds. Verify: the verdict is recorded in the brief.
- [x] 8.3 Mark group 4 done in `.impeccable/redesign-status.md`. Verify: `./gradlew check` and `scripts/check-public-safety.sh` pass.

## Workflow follow-up

- Archive with `/opsx:archive settings-account-redesign` once every task is done.
