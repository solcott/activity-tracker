# Tasks

The app isn't in production, so everything ships together: deploy the AppView first, then the clients. iOS snapshots compare only on an iOS 26.0 simulator.

## 1. Lexicon and categories

- [x] 1.1 With the `lexicon-change` skill, add `setPreview`, `setCount`, `setVolume`, `lengthTimes`, `lengthRests`, `lengthCount`, `heartRateProfile` and `powerProfile` to `feed.activity`, the two profiles to `feed.activityDetails`, the new `cardPreview` values (`sets`, `lengths`, `routes`, `power`, `heartRate`), and `climbs` to `feed.defs#tickSummary`. Verify: `./gradlew lintLexicons :core-lexicon:jvmTest`.
- [x] 1.2 Place the profiles in the Heart rate and Power categories and the rest in core (`DetailCategory`). Verify: `DetailCategoryTest` and `DetailCategoryLexiconTest`, with a Public activity whose Heart rate is Followers splitting and merging its profile, and narrowing it later.

## 2. AppView

- [x] 2.1 Bound the new fields in `ActivityIndex.kt` (limits, no negatives, rest indices inside the list). Verify: `FeedCardPreviewsTest` with oversized, negative and malformed records.
- [x] 2.2 Serve `tickSummary.climbs` from the ticks already loaded, after the tier check. Verify: tests for an admitted viewer, a viewer outside the tier, a block, an unindexed route and mixed grade systems.
- [x] 2.3 Prove a rewrite that only adds summaries is quiet: same feed position and post time, likes, comments, group, efforts and goals kept, no notification, no segment matching queued. Fix what isn't. Verify: a new AppView test over an indexed activity rewritten with a new CID.
- [x] 2.4 Update `privacy-model.md`. Verify: `scripts/check-agent-sync.sh`.

## 3. Building summaries

- [x] 3.1 Extend `CardPreviewData` with the four builders. Verify: `CardPreviewDataTest` for weighted, bodyweight and mixed sets, over 60 sets, rests, over 200 lengths, heart rate gaps and a single reading.
- [x] 3.2 Write them on save, combine and trim (`ActivityDraft`, `CombinedSummary`, `ActivityTrimmer`), and leave out a core summary whose source is stored narrower than the activity. Verify: their tests, with one case each for import, combine and trim.

## 4. Choosing the picture

- [x] 4.1 Make `CardPreviews` choose for card and page: the order, the athlete's choice, None on the card only, and power and heart rate never automatic with a route. Verify: `CardPreviewsTest` over each kind and each hidden category.
- [x] 4.2 Add the pictures' models, captions and spoken labels to `CardPreviewCharts` (exercise rows and their small-tile bars, tinted bars, route lines, broken line), with strings and `SharedTextNamesTest`. Verify: unit tests in metric and imperial units.
- [x] 4.3 Give `MediaMosaic` the effort tile. Verify: `MediaMosaicTest` for no photo, one, two and four, with and without a picture and a route.
- [x] 4.4 Update `CardStatsText` for sports without a rate and indoor rides, and mark a lone figure. Verify: `ActivityCardContentTest`, hidden categories included.

## 5. Samples and Compose

- [x] 5.1 Record the chosen direction (design.md, One form per sport) in the feed and activity page surface briefs with `impeccable surface-brief write`. Verify: both read back.
- [x] 5.2 Add samples for each kind, bodyweight sets, a circuit, six exercises with long names, 14 routes, 100 lengths, a hidden heart rate, sets with one and four photos, and a time-only session. Verify: `./gradlew :app-fixtures:compileKotlinJvm`.
- [x] 5.3 Draw the pictures in `:app-common-ui` (`ui/chart`, since they take the app's own picture models, which `:ui-designsystem` can't see) and place them in `ActivityCard`. Verify: UI tests that each is one labelled image and that nothing repeats under the figures.
- [x] 5.4 Open the activity page and import preview with the picture, start its card as a strip, and jump on tap. Verify: `ActivityDetailUi` tests, with charts still loading.
- [x] 5.5 Add the new kinds to the feed card choice in the activity form. Verify: `DetailsFormCardPreviewTest`.
- [x] 5.6 Update the screenshot references. Verify: look at every changed image in light, dark, large text and wide, and at a feed mixing maps, photos and pictures.

## 6. iOS

- [x] 6.1 Draw the pictures natively in `ActivityCardView`, `MediaMosaicView`, `ActivityPage` and the import preview, from the same Kotlin models. Verify: snapshots on iOS 26.0 in light, dark and an accessibility size.
- [x] 6.2 Add the tap to the section, one VoiceOver label per picture and the form's new choices. Verify: Swift tests, then on the simulator with the local stack.

## 7. One-time upgrade

- [x] 7.1 Add the temporary step to `RepositorySessionSteps.runWork`: list, pick candidates by `channels`, newest first, build, and queue one bulk rewrite each. Verify: tests for an interrupted run, an unreadable activity, a queued edit, nothing to add, and Heart rate at Only me staying there. It also fills in missing best efforts for runs (design.md): tests for a run without them, Pace/Speed at Only me, a ride and a run too short left alone, and unsent rewrites.
- [x] 7.2 Run it on the local stack with imported activities. Verify: every activity with sets, lengths, heart rate or power has its summary, and feed order and inbox are unchanged.
- [ ] 7.3 Run it on the real accounts, with the user's go-ahead. Verify: the same checks, and the cards look right.
- [ ] 7.4 Delete the step and its tests. Verify: `./gradlew fastCheck`.

## 8. Finish

- [x] 8.1 Run the Impeccable finish review on the card and page on Compose and iOS, against `.impeccable/mocks/decision/no-map-pictures.html?v=d`, then update DESIGN.md, `.impeccable/design-full.md` and both surface briefs. Verify: the review's material fixes are done.
- [x] 8.2 Run `atproto-guidelines-review` and the `lexicon-auditor`. Verify: no open findings.
- [x] 8.3 Run `./gradlew check` and `scripts/ios-test.sh`. Verify: both pass.
