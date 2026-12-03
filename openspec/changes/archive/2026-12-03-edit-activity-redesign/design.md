# Design

## Context

- **Edit activity today** (`EditActivityUi`, iOS `EditActivityView`):
  - What it draws: the older `ActivityDetailsForm` (`:app-common-ui`: title, dive site, description, photos), then `GearPicker`, `ActivityVisibilityForm` with the leaderboard switch folded in, and a Save button at the end of the scroll.
  - The sport only fills the title's placeholder.
  - iOS draws the same fields as a grouped `Form` from `ActivityFormSections.swift` and `VisibilityFormSections`, with Save in the bar.
- **The other entries** (Save step, Manual activity, single import) already use the shared activity form:
  - Compose `ActivityForm`, iOS `ActivityFormSections`, over `ActivityFormTexts`;
  - its parts: a map and figures card, Photos, then Sport, Title and description, Gear and Who sees it strips;
  - Edit is the one entry still on the old form.
- **The three screens beside it:**
  - Trim (`TrimUi`, `TrimActivityView`) is a stock layout: map, segmented control, chart, readouts, a Suggested trim card with a filled Apply, totals.
  - Combine (`CombinePickerUi`, `CombinePickerView`) is a paragraph over plain rows.
  - Add people (`AddPeopleUi`, `AddPeopleView`) already draws person rows in cards (people redesign).
- **Where they open from:**
  - Trim and Combine are only in the activity page's ⋯ menu (`ActivityPageTexts.ownerMenu`).
  - Add people is opened from the page's group section.
- **Direction:**
  - Locked 2026-12-02: three cards by what changes. It was chosen over the page in edit mode and the one activity form.
  - The contract is in `.impeccable/surfaces/ctivitytracker-app-edit-editactivityui-kt-65d03657.md`.
  - The sketches are `.impeccable/mocks/decision/edit-groups*.html` (working material, not committed).
  - From the round's questions: Edit gains Sport, and Save stays within thumb reach.
- **Earlier groups this builds on:**
  - strips and choices in a strip (settings);
  - audience marks;
  - the person row and its quiet actions (people);
  - banners and notices (record and import, sign-in);
  - the mosaic and feed card's figures (feed).

## Goals / Non-Goals

**Goals:**
- Edit as three headed cards built from the activity form's own strips and summaries, with Sport added.
- A save bar at thumb height that names what changed.
- Trim, Combine and People reachable from Edit, and returning to it.
- Trim, Combine and Add people in the same vocabulary: banner, bottom action bar, overlap lanes, search.
- Every rule both UIs follow chosen once in Kotlin.

**Non-Goals:**
- **New owner actions on Edit:** Split, Ungroup, Hide start and end, Create segment or dive site, Export and Delete stay in the page's menu.
- **Zones on a sport change:** recomputing an activity's zones for a new sport. The stored zones stay, as a trim keeps them.
- **The activity form's other entries:** Save step, Manual and single import keep their anatomy.
- **Batch import:** its rows aren't touched.

## Decisions

**1. One set of strips, two arrangements.**
- **Shared parts:** the activity form's strips (Sport, Title and description, Gear, Who sees it) are split out of `ActivityForm` (`:app-common-ui`) and `ActivityFormSections` (iOS) into parts each one composes.
  - `ActivityForm` keeps its card order.
  - Edit arranges the same parts under About it and Who sees it headings.
- **Photos:** Photos becomes a strip for Edit: three thumbnails trailing, with "3 of 10" as its summary, opening in place to `PhotoTilesRow` / the native photo tiles.
- **Dive site:** a dive's Dive site is a strip under About it, opening to `DiveSiteField`.
- **Retired:** `ActivityDetailsForm` has no other user, so it's deleted (DESIGN.md's Activity form note goes with it).
- *Alternative:* draw Edit's own strips. Rejected: the Do list asks for one form, and two copies would drift.

**2. Who sees it is a card of its own.**
- **Rows:** the activity's audience strip first, then one strip per offered `DetailCategory`, each with its `AudienceMark` trailing and opening to `ChoiceOptions` (unavailable choices dimmed with why).
- **Narrowing:** narrowing the activity updates every row it narrows, as `EditVisibility` already does to the fields.
- **Footer:** "A detail is never shown to more people than the activity."
- **Leaderboards:** the switch leaves this card for The recording, since it's about the track, not an audience.

**3. Sport on Edit.**
- **State:** `EditActivityState` gains `type: ActivityTypeField?` (`ActivityTypeChoices`, as Manual uses).
- **What's offered:** an `EditSport` rule in `:feature-edit-api` (both UIs ask it). A dive offers only dive types; anything else offers every type but dives.
- **Saving:** `ActivityEdit` (`core/data`) gains the activity type, and `ActivityManager.edit` writes it to the record.
- **AppView:** needs no change. `activityChanged` (`index/MatchInputs.kt`) already queues a `track` job when sport or sub-sport changes, which re-derives efforts and pairs.
- **Gear:** the gear picker re-orders for the new type and keeps the chosen gear.
- *Alternative:* allow any change. Rejected: a dive's depth data has no meaning under a run, and a run has none to give a dive.

**4. The save bar names what changed.**
- **State:** `EditActivityState.changes: ImmutableList<EditChange>`. `EditChange` is a contract class whose `part` names a strip or row: Sport, Title (title or description), Photos, Gear, Dive site, Who sees it (the activity or any category), Leaderboards.
- **Derivation:** the presenter compares each field with the seed. The same comparison replaces today's dirty check behind `confirmDiscard`.
- **Words:** `EditActivityTexts.changesTitle` ("2 changes", plural) and `changesLine` (joined names).
- **New shared pieces:**
  - `AppSaveBar` (`ui/adaptive`): a white bar with a top hairline, the two lines and a filled Save;
  - `SaveBar` (`iosApp/iosApp/Design`, in a bottom `safeAreaInset`), added to the design gallery.
- **Placement:** Compact and Medium put it at the bottom. Expanded puts its content in a card at the top of the side pane.
- **iOS:** Save leaves the nav bar and Cancel keeps the leading slot.
- **Nothing changed:** Save is disabled and the line reads "No changes".

**5. The recording opens its screens and comes back.**
- **State:** `EditActivityState.recording: EditRecording?`, holding which rows are offered, with their summaries:
  - Trim: `TrimRules.canTrim`. Summary: elapsed time and distance.
  - Combine: the page's rule, not combined into another and under `CombinedActivity.MAX_MEMBERS`, moved to `CombineRules` in `core/data` so the page and Edit ask one place. Summary: the device, or "2 recordings" on a combined activity.
  - People: the session can invite. Summary: the people added by name, or "No one added".
  - The leaderboard switch: unchanged.
- **Locked with changes:** while `changes` isn't empty, the three rows are disabled under one line, "Save your changes first". The trim or combine rebuilds the record from what's stored, so saving Edit afterwards from its stale copy would undo it.
- **Events:** `OpenTrim`, `OpenCombine`, `OpenPeople` go to `TrimScreen`, `CombinePickerScreen` and `AddPeopleScreen` through their `-api` modules (allowed by `checkModuleBoundaries`).
- **Coming back:** Edit re-seeds when the loaded activity's CID changes while nothing is unsaved (`rememberEditSeed` keyed on it), so the trimmed or combined activity shows.

**6. Combining lands on the combined page.**
- **Today:** `CombinePickerPresenter` pops twice.
- **Change:** it pops until the activity's own `ActivityDetailScreen`, pops that, then goes to the combined page. Opened from the page or from Edit, the way back is the same.

**7. The wide pane previews the audience's view.**
- **Content:** in Expanded, under the save card, "As followers see it" (`EditActivityTexts.previewTitle(visibility)`) draws a compact activity card: map tile, sport icon and title, three figures.
- **The rule:** `EditPreview` (`:feature-edit-api`), from the edited fields. The map shows only while Map's tier equals the activity's, and the start time only while Start time's does. It reuses `ActivityCardContent`'s figures.
- **Not an exact render:** it's a preview of the card, not the page.

**8. Trim's layout.**
- **Phone order:** map card (route kept in violet, cut ends dashed ink muted, as today) with a tonal tile of before → after totals; Time / Distance; the profile with handles; Start and End readouts as two tiles; the suggestion as an Info `AppBanner` with Apply (no longer a card with a filled button); a bottom bar with `TrimTexts.cutSummary` (time, distance, the efforts it removes) and the one filled Trim.
- **Wide:** the map stays on the left. The panel opens with the summary and Trim, then the rest.
- **What stays:** the exact sheet, nudges, slow drag and confirm dialog.

**9. Combine's overlap lanes.**
- **State:** `CombinePickerState` gains this activity's span (start and elapsed).
- **The rule:** `CombineLanes` (`:feature-detail-api`) puts every candidate and the activity on one axis (the earliest start to the latest end) as fractions, with `CombinePickerTexts.overlap` for the words.
- **Drawing:** the bar is two thin tonal tracks: this activity in ink muted, the candidate in violet, since it's the athlete's choice. It's drawn the same way in Compose and Swift, and hidden from accessibility.
- **Rows:** each row is the sport icon, title over device, lanes, the words, and Combine outlined.
- **Explanation:** the paragraph becomes `AppExplanation` / `Explanation` (one line and More).

**10. Add people's search.**
- **State:** `AddPeopleState.query: TextFieldState`, owned by the presenter.
- **The rule:** `PeopleTexts.matches(profile, query)` in `:app-common-api` (word starts, case and accents ignored, as settings search does). `shownFollowers` is a getter both UIs read.
- **iOS:** the system `searchable`.
- **Note:** the 20-invitee limit and its words stay as specified.

## Risks / Trade-offs

- **[Unsaved changes lock The recording]** → An athlete who wants to trim mid-edit must save first. The line says so, and Save is a thumb away. The alternative, saving silently before opening, would save changes the athlete may still undo.
- **[Sport change with segment efforts]** → Efforts on a group the activity no longer belongs to vanish once the `track` job runs, as they do for any resent activity. No warning is added: the efforts belong to the sport.
- **[Edit gets longer]** → Three cards are taller than one form. Every strip is folded, and the first viewport holds About it and Who sees it on a phone (checked in the sketch).
- **[Preview differs from the page]** → The pane shows a card, not the page. Its heading says whose view it is, and it follows only the Map and Start time rules, which it can do exactly.
- **[Two Save placements]** → Bottom bar narrow, pane card wide. Both are the same `AppSaveBar` content, and the pane sits where the eye starts on a pointer screen.

## Migration Plan

- Client-only: no lexicon, AppView or migration change.
- Older clients keep working against the same records.
- Rollback is reverting the client change.
