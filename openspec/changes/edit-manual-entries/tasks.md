# Tasks

The app isn't in production, so everything ships together. No lexicon change. iOS snapshots compare only on an iOS 26.0 simulator.

## 1. What a manual entry is, and the trim

- [ ] 1.1 Add the manual entry rule to `core/data-activity` (yes, no or unknown, design decision 2) and have `FormyMirror` use it for its source. Verify: tests for a typed entry, one with typed sets, one still in the outbox, an invite's copy, a watch file without GPS, a phone recording, a combined activity, and a failed read; `FormyMirrorTest` still passes.
- [ ] 1.2 Refuse a trim in `TrimRules` when there are no samples and no track, for a saved activity and an unsaved import. Verify: `TrimRulesTest`, and tests that the activity page, Edit and an import with only totals offer none.
- [ ] 1.3 Remove the trim screen's clock-time mode with its texts, strings, samples and screenshots, on Compose and iOS. Verify: the trim tests pass, and no use of `manual` is left in `feature/trim`.

## 2. Saving

- [ ] 2.1 Add the figures change: only what changed, cleared or set, laid over a record with moving time and speed worked out (design decisions 3 to 5). Verify: unit tests for each figure set and cleared, a removed distance, an unchanged duration keeping its moving time, and a start kept to the second.
- [ ] 2.2 Carry it in `MovePayload`, `ActivityMoves.queue`, `apply` and `laidOver`, and give Edit the last queued figures. Verify: tests for each category narrower than the activity, a hidden start, a title change behind a queued figure, two offline edits, a discarded one, a payload saved without `figures`, and a stored track that makes the move leave the figures alone.
- [ ] 2.3 Show the change at once in the athlete's own page, cards and week. Verify: a repository test for a move into last week, before and after it is sent.
- [ ] 2.4 Rebuild the combined activity when a member's figures change, reading everything before queueing (design decision 8). Verify: tests for a changed distance and start, edited sets, chosen sources and tiers kept, and an offline save that queues nothing.

## 3. AppView

- [ ] 3.1 Cover a rewritten start, duration and distance with tests, and fix any index that keeps the old values. Verify: tests for profile order, goals and goal marks, gear use, club stats, duplicate and combine suggestions, and a feed position that doesn't rise.
- [ ] 3.2 Cover who is served typed figures. Verify: route tests for heart rate, power, calories and start at a narrower tier, for an admitted viewer, one outside the tier, and a block.

## 4. The form's shared state

- [ ] 4.1 Add the figures field and its texts to `:app-common-api`, with strings: labels with units, the ends and pace line, both strips' summaries, every error, and the save bar's line. Verify: `SharedTextNamesTest`, and text tests in metric and imperial, for a sport with pace, one with speed and one with neither.
- [ ] 4.2 Build the figures' logic in `:app-common-presenter`: limits, carry-over, unit switching that keeps untouched values exact, the start that follows the duration, and offsets. Verify: a unit test for each matching `record/manual-entry` scenario, a time the clocks skipped, and a duration that crosses midnight.
- [ ] 4.3 Wire it into Add activity (`ManualActivityPresenter`), detail categories included. Verify: presenter tests for an entry ending now, one dated yesterday, every figure, each error, and a category offered at its default when its first figure is typed.
- [ ] 4.4 Wire it into Edit activity: `EditPart.When` and `EditPart.Figures`, the wide preview, and the save. Verify: presenter tests for a manual entry, a recording, a combined activity, a member that can't be rebuilt, figures that couldn't be read, and a change put back.

## 5. Compose

- [ ] 5.1 Add `AppTimePickerDialog` to `ui/adaptive` and its Material widget to `UseAdaptiveComponents`. Verify: UI tests for typing a time and Cancel in 12- and 24-hour clocks, and the detekt rule's test.
- [ ] 5.2 Add samples: an empty form, a filled run, More figures open, each error, imperial units, both strips folded and open, figures that couldn't be read, and long translations. Verify: `./gradlew :app-fixtures:compileKotlinJvm`.
- [ ] 5.3 Draw the figures card in Add activity and the When and Figures strips in Edit, following the Edit activity surface brief. Verify: UI tests for Tab order, each field's spoken label and unit, errors read out, and the date and time pickers.
- [ ] 5.4 Update the screenshot references. Verify: look at every changed image in light, dark, large text and wide.

## 6. iOS

- [ ] 6.1 Draw both natively in `ManualActivityView` and `EditActivityView`, with the system's pickers and controls trailing. Verify: Swift tests, and snapshots on iOS 26.0 in light, dark and an accessibility size.
- [ ] 6.2 Check the pickers, the keyboard and VoiceOver on a simulator. Verify: each iOS scenario in `record/manual-entry` and `feed/activity-visibility` seen working.

## 7. Docs

- [ ] 7.1 Update `data-and-auth.md` (figures in a queued move), `adaptive-ui.md` (the time picker) and `privacy-model.md` (typed figures follow their detail). Verify: `scripts/check-agent-sync.sh`.

## 8. Integration checks

- [ ] 8.1 Run `./gradlew check` and `scripts/ios-test.sh`. Verify: both pass.
- [ ] 8.2 On the local stack, as alice, log a run for yesterday with a private heart rate, then change its date, distance and start. Look as a follower and as a stranger, on the page, the card and in the API's answers. Verify: her week and goals follow, likes and comments stay, and the stranger is never served the heart rate.
- [ ] 8.3 Import a recording of a run already typed by hand with the wrong time, then correct the time. Verify: the two are suggested for combining.
- [ ] 8.4 Run `atproto-guidelines-review` over the diff. Verify: no open finding.

## Workflow follow-up

- Archive the change with `openspec-archive-change` once it has merged.
- Then start `manual-entry-sport-details` (F2) with its design round.
