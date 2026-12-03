# Tasks

The direction contract is in `.impeccable/surfaces/ctivitytracker-app-edit-editactivityui-kt-65d03657.md`. The sketches are `.impeccable/mocks/decision/edit-groups*.html` (working material, not committed). iOS snapshots compare only on an iOS 26.0 simulator, so run them on an iPhone 17 at iOS 26.0.

## 1. Shared rules and data

- [x] 1.1 Add the activity type to `ActivityEdit` (`core/data`) and write it in `ActivityManager.edit`. Verify: `ActivityRepositoryTest` (or the manager's test) saves a Ride as Gravel Ride and reads the new type back from the record; the stored zones stay as they were.
- [x] 1.2 Move the combine rule (not combined into another, under `CombinedActivity.MAX_MEMBERS`) into `CombineRules` (`core/data`) and have `ActivityDetailPresenter` ask it. Verify: `CombinePresentersTest` still passes, plus a unit test of the rule.
- [x] 1.3 Add `EditSport` (dive types only for a dive, no dive type otherwise), `EditChange` and `EditRecording` (rows offered and their summaries), and `EditPreview` (map and start shown only while their tier equals the activity's) to `:feature-edit-api`. Add `EditActivityTexts.changesTitle`, `changesLine`, `saveFirst` and `previewTitle`. Verify: unit tests for each rule, including a dive, a manual entry with no recording rows, and Map narrowed to Only me.
- [x] 1.4 Add `CombineLanes` and `CombinePickerTexts.overlap` (`:feature-detail-api`), and `TrimTexts.cutSummary` (`:feature-trim-api`). Verify: unit tests for an overlapping watch recording ("Overlaps 7:12 AM to 8:15 AM"), a later walk ("starts 31 min after"), and a cut that removes an effort.
- [x] 1.5 Add `PeopleTexts.matches` (`:app-common-api`: word starts, case and accents ignored). Verify: unit tests for "er" matching Erin, "car" matching Carol, an accented name, and a handle.
- [x] 1.6 Add each new string name to `SharedTextNamesTest`, or to the feature's `-ui` text-names test. Verify: `./gradlew :app-common-ui:jvmTest` and the features' `jvmTest`.

## 2. Presenters

- [x] 2.1 `EditActivityPresenter`:
  - gains `type` (`ActivityTypeChoices` filtered by `EditSport`), `changes` (which also replaces the dirty check behind `confirmDiscard`) and `recording`;
  - adds the events `OpenTrim`, `OpenCombine` and `OpenPeople`, each refused while `changes` isn't empty;
  - re-seeds when the loaded activity's CID changes with nothing unsaved.

  Verify: presenter tests for changing the sport and saving, two changes counted and one undone, the rows locked with a change, and coming back from a trim re-seeding the form.
- [x] 2.2 `CombinePickerPresenter`: give the state this activity's span, and after combining pop to before the activity's page, then open the combined page. Verify: `CombinePresentersTest` cases for combining from the page and from Edit, each landing on the combined page with the same way back.
- [x] 2.3 `AddPeoplePresenter`: own `query` and give `shownFollowers`. Verify: presenter tests for a narrowed list, no match, and adding from a narrowed list.
- [x] 2.4 Fixtures (`:app-fixtures`):
  - `EditActivitySamples`: loaded with two changes, a dive, the recording locked, no recording card, a description past its limit, saving, failed;
  - `TrimSamples`: the suggestion applied, with an effort removed;
  - `CombinePickerSamples`: overlapping and non-overlapping candidates;
  - `AddPeopleSamples`: a search with matches and one with none.

  Verify: `./gradlew :app-fixtures:compileKotlinJvm` and `ContentLoadingConformanceTest`.

## 3. Compose

- [x] 3.1 Split `ActivityForm`'s strips (`:app-common-ui`) into parts. Add the Photos strip (thumbnails trailing, opening to `PhotoTilesRow`) and the Dive site strip. Verify: the Save step, Manual and single import screenshots don't change (`./gradlew :androidApp:testDebugScreenshotTestDefaultTestSuite` passes on those files).
- [x] 3.2 Add `AppSaveBar` (`ui/adaptive`): a white bar with a top hairline, two lines and a filled Save, plus a pane card form. Verify: a `ComponentPreview` screenshot at `@PreviewComponentVariants`.
- [x] 3.3 Redraw `EditActivityUi`:
  - the About it, Who sees it and The recording cards under `AppSectionHeader`s;
  - Who sees it's rows with `AudienceMark` and `ChoiceOptions`, and its footer;
  - The recording's `AppListRow`s with chevrons, the "Save your changes first" line, and the switch row;
  - `AppSaveBar` at the bottom, or in the side pane with the audience preview card in Expanded;
  - the dialogs unchanged.

  Delete `ActivityDetailsForm`. Verify: UI tests for opening Sport, the save bar's text after two changes, a locked recording row, and the past-limit strip staying open, then the Edit screenshots updated and each checked by eye at phone, tablet and desktop sizes, light and dark, at large text.
- [x] 3.4 Redraw `TrimUi`:
  - the map card with the before → after tile;
  - Start and End tiles;
  - the suggestion as an Info `AppBanner` with Apply;
  - the bottom bar with the cut summary and the filled Trim, which tops the side panel when wide.

  Verify: UI tests that Apply and Trim send their events, then the Trim screenshots updated and checked.
- [x] 3.5 Redraw `CombinePickerUi`: `AppExplanation`, then a card of rows with the overlap lanes (hidden from accessibility), the words, and Combine outlined. Verify: a UI test that Combine sends `Pick` and the overlap words are read, then screenshots updated and checked.
- [x] 3.6 Redraw `AddPeopleUi`: `AppExplanation`, then On this activity, then the search field over Your followers, with a no-match line and Clear search. Verify: a UI test for typing a query, then screenshots updated and checked.
- [x] 3.7 Check the Compose apps' coverage tests: `./gradlew :composeApp:jvmTest --tests "*.ContentLoadingConformanceTest" --tests "*.ScreenshotCoverageTest"`. Verify: both pass.

## 4. iOS

- [x] 4.1 Split `ActivityFormSections` into the same parts, and add `SaveBar` to `iosApp/iosApp/Design` with a `DesignGallery` entry. Verify: `DesignSnapshotTests` and `ActivityFormsSnapshotTests` on iPhone 17 / iOS 26.0, unchanged except the new gallery entry.
- [x] 4.2 `EditActivityView`:
  - About it, Who sees it and The recording sections, with `SectionHeader`s;
  - the Sport picker sheet, the Photos strip, the audience marks, and the recording rows sending `OpenTrim`, `OpenCombine` and `OpenPeople`;
  - `SaveBar` in a bottom `safeAreaInset`, with Cancel leading the bar.

  Verify: snapshots in `ActivityFormsSnapshotTests` for each `EditActivitySamples` sample, light and dark, at an accessibility size and at an iPad's width with the pane.
- [x] 4.3 `TrimActivityView` in the new order, with the bottom bar. Verify: `TrimSnapshotTests` rerecorded and checked.
- [x] 4.4 `CombinePickerView` with `Explanation`, the overlap lanes and Combine (`EditCombinationSheet` keeps its behaviour, its rows restyled to match). Verify: `ActivityRestSnapshotTests` rerecorded and checked.
- [x] 4.5 `AddPeopleView` with `searchable` over `shownFollowers`. Verify: `InviteListsSnapshotTests` rerecorded and checked.
- [ ] 4.6 Build the app and run the snapshot suites twice (record, then compare), looking at each new image before keeping it. Then, on an iPhone 17 simulator at iOS 26.0 with the local stack, edit a ride's sport, trim it from Edit, and come back. Verify: `xcodebuild test` passes on the second run, and the manual pass shows the trimmed ride in Edit.

## 5. Finish

- [x] 5.1 Run `./gradlew check` and `scripts/check-public-safety.sh`. Verify: both pass.
- [x] 5.2 Finish review: run `impeccable-finish-reviewer` against the direction contract and the `edit-groups*` sketches, with the Android screenshots and iOS snapshots, then apply its fixes. Verify: the verdict and the fixes are recorded in the surface brief.
- [x] 5.3 Check DESIGN.md's Edit activity and Save bar sections (written at the lock) against the shipped build and correct what differs, update `.impeccable/design.json`, and mark group 3 done in `.impeccable/redesign-status.md`. Verify: `impeccable context` loads the new sections.

## Workflow follow-up

- Archive the change once implemented and reviewed (`/opsx:archive`).
