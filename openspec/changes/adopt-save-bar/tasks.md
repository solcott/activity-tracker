# Tasks

The audit behind this change is in design.md's Context table. Move one form per commit and look at its screenshot references and snapshots before committing them. iOS snapshots compare only on an iOS 26.0 simulator, so run them on an iPhone 17 at iOS 26.0.

## 1. Shared contracts and texts

- [x] 1.1 Add `PublishesNew` to `:app-common-api` beside `SavesChanges`: `publishTitle`, `publishLine`, `publishLabel`, `publishing` and `canPublish`, with KDoc pointing at DESIGN.md's Save bar. Verify: it compiles on every target and `composeStabilityCheck` passes.
- [x] 1.2 Add `ActivityFormTexts.publishTitle(sport)` ("Saves to your log") and `publishLine(sport, audience, photos)` ("Ride · Followers · 2 photos", photos left out at none). Verify: unit tests for a ride with photos, a run with none, and a dive.
- [x] 1.3 Add a shared `ChangeNames.line(names, max = 3)` ("Photo, Display name, Bio and 1 more") to `:app-common-api`. Have Edit activity's, Edit gear's and Edit collection's change lines use it if they join names the same way. Verify: unit tests for 1, 3 and 5 names, and the existing change-line tests still pass.
- [x] 1.4 Add each new string to `strings.xml` and `SharedTextNamesTest` (or the feature's `-ui` text-names test). Run `generateIosResources`. Verify: `./gradlew :app-common-ui:jvmTest checkIosResources`.

## 2. Bar components

- [x] 2.1 Compose: add `SaveBar(changes: SavesChanges, …)` and `PublishBar(publishes: PublishesNew, …)` to `:app-common-ui`, both over `AppSaveBar`. Move Edit activity, Edit gear, Edit collection, Trim, Create club and `CreatePlaceParts` onto them if that only removes code. Verify: their screenshot references are unchanged.
- [x] 2.2 iOS: add `SaveBar.init(publishes:inPane:save:)` beside `init(changes:)`, and add it to `DesignGallery`. Verify: the gallery snapshot for the new init, light and dark.

## 3. Edit forms onto the save bar

- [x] 3.1 Default zones: `ZonesState` implements `SavesChanges` (`ZonesTexts.changesTitle` / `changesLine` naming thresholds, their update switches and zone kinds) and adds `confirmDiscard`. `ZonesUi` drops the top-bar Save for `SaveBar`, and its Back asks when changed. iOS `ZonesView` drops `AppBarAction` for `SaveBar` in a bottom `safeAreaInset`, wrapped in `UnsavedEditor`. Verify:
  - presenter tests: two changes named, one undone, Back with a change asks, Back with none leaves;
  - `ZonesUiTest`;
  - updated screenshot references and snapshots.
- [x] 3.2 A sport's zones: the same for `SportZonesState`, `SportZonesUi` and `SportZonesView`, keeping Remove as it is. Verify: the same tests for a sport's form.
- [x] 3.3 Edit profile: `EditProfileState` implements `SavesChanges` (`EditProfileTexts` names Photo, Display name, Bio, Sports, each detail and Approve followers, at most three), with `confirmDiscard`. Move `EditProfileUi` and `EditProfileView` the same way. Keep the sign-in-again notice and the save-waiting note at the top. Verify:
  - presenter tests: four changes ("and 1 more"), a detail's audience changed counting as that detail, Back asking;
  - updated references and snapshots.

## 4. Create forms onto the publish bar

- [x] 4.1 Record's Save step: `RecordState` implements `PublishesNew` while its phase is Save (lines from 1.2). `RecordUi` and `RecordView` drop the bar's Save for the publish bar, kept above the IME. Verify:
  - a presenter test for the lines;
  - `RecordUiTest` finds Save in the bar;
  - references `RecordStates` and snapshots for the Save step.
- [x] 4.2 Add activity: `ManualActivityState` implements `PublishesNew`. Held, it reads the existing "enter a duration" reason. `ManualActivityUi` drops the inline button and `ManualActivityView` drops the bar action. Verify: the same as 4.1, plus the held case.
- [x] 4.3 One-file import: `ImportActivityState` implements `PublishesNew` for a single file. `ImportActivityUi`'s private `SaveBar` is deleted for `PublishBar` (in the pane's top when wide), and `ImportActivityView` drops its bar action. Verify:
  - the import presenter tests for the lines;
  - `ImportActivityStates` references, wide and phone;
  - snapshots.
- [x] 4.4 Batch import: the batch's `publishTitle` is `BatchCalendar.saveSummary`, its label `saveBatch`, and its failure stays under the bar. `ImportBatchParts` moves its inline button into `PublishBar`, and iOS `BatchSaveBar` becomes `SaveBar(publishes:)` plus the failure row. Verify:
  - `ImportBatchStates` and `ImportBatchRange` references;
  - batch snapshots;
  - the counts line on Compose.
- [x] 4.5 Event form: `ClubEventEditState`'s `publishLine` / `publishParts` move under `PublishesNew`, and `ClubEventEditUi`'s private `SaveBar` is deleted for `PublishBar`. iOS keeps `SaveBar`, now through `init(publishes:)`. Verify: `ClubEventEditStates` references are unchanged apart from the shared bar's look.
- [x] 4.6 Stewardship application: `StewardshipApplicationState` implements `PublishesNew` (held: no trail or area, or the club not signed in). `StewardshipApplicationUi` drops the top-bar Submit, and iOS `ClubStewardshipViews` drops its bar action. Verify:
  - presenter tests for each held reason;
  - `StewardshipApplicationStates` references and snapshots.
- [x] 4.7 Join activity: `AcceptInviteState` implements `PublishesNew` ("Adds your copy" over the title and audience, labelled Join). Decline moves into the trailing slot of the inviter's `PersonRow`, still only when the session can decline. Update `AcceptInviteUi` and `AcceptInviteView`. Verify:
  - `AcceptInvitePresenterTest` for the lines;
  - `AcceptInviteUiTest` for Decline beside the row;
  - `AcceptInviteStates` references and snapshots.

## 5. Guard and docs

- [x] 5.1 Add `NoSaveInTopBar` to `:detekt-rules`: inside an `AppTopBar` call's `actions` lambda, flag `LabelText.save` and any `Res.string.*` whose name ends in `_save`, `_submit` or `_publish`. Register it in `config/detekt/detekt.yml`. Verify:
  - `./gradlew :detekt-rules:test` with a flagged top bar, a sheet header that isn't flagged, and a bar that isn't flagged;
  - `./gradlew detekt` passes with no baseline entries added.
- [x] 5.2 DESIGN.md:
  - Save bar lists every edit and create form and drops "when they're redesigned".
  - Add a "Sheet header" paragraph.
  - Add "Don't put Save in a top bar or after a form's last field."
  - Update `.impeccable/redesign-status.md` row 1 to done.

  Verify: `impeccable design-lookup "Save bar"` shows the new text.
- [x] 5.3 Update CLAUDE.md's detekt rule list (`./gradlew :detekt-rules:test` line) with `NoSaveInTopBar`, and `compose-screens.md` where it describes iOS settings pages with "Save in the bar". Verify: `scripts/check-agent-sync.sh`.

## 6. Finish

- [x] 6.1 Run `./gradlew check` through the gradle-runner. Verify: green, including `ContentLoadingConformanceTest`, `ScreenshotCoverageTest`, the screenshot suite and `composeStabilityCheck`.
- [x] 6.2 Run `xcodebuild test` on an iOS 26.0 simulator. Verify: every snapshot suite passes after the new references have been looked at.
- [x] 6.3 Re-run `/impeccable critique` on Edit profile and the zone pages. Verify: no commit action is in a top bar, and Consistency reads 3 or more.
