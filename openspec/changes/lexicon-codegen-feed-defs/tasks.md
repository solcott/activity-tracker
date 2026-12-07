# Tasks

## 1. Type every union member

- [ ] 1.1 In `tools/lexicon`'s `Generator.kt`, give `typed = true` to every `DataNode` whose def `memberOfAnyUnion` finds, as copies already get it. Keep `field()` recording each union a member belongs to.
- [ ] 1.2 Add generator tests:
  - a generated def that only a hand-written lexicon's union lists encodes `$type`
  - a def that no union lists encodes none
- [ ] 1.3 Regenerate. Confirm that no type outside `feed.defs` changes in `core/lexicon/build/generated/lexicon`: diff the output before and after, with `feed.defs` not yet generated.

## 2. Generate `feed.defs`

- [ ] 2.1 Add `app.activitytracker.feed.defs` to `generated`. Run `generateLexiconModels` and the drift check.
- [ ] 2.2 Add `kotlin` overrides:
  - `#viewerState` → `ActivityViewerState`
  - `#postProposalEmbedView` → `PostEmbedView.Proposal`
  - `#postQuoteEmbedView` → `PostEmbedView.Quote`
  - `#quotedPostView` → `QuotedPost.Post`
  - `#quotedPostUnavailable` → `QuotedPost.Unavailable`
  - `#quotedPostLink` → `QuotedPostEmbed.Link`
  
  Keep `#imageView` → `ActivityMediaView.Image`. Add any other name the drift check reports.
- [ ] 2.3 Add `union` overrides naming the four unions:
  - `activityView.media[]` → `ActivityMediaView`
  - `postView.embed` → `PostEmbedView`
  - `postQuoteEmbedView.quoted` → `QuotedPost`
  - `quotedPostView.embed` → `QuotedPostEmbed`
  
  Confirm that `PostEmbedView.Proposal` implements both `PostEmbedView` and `QuotedPostEmbed`.
- [ ] 2.4 Add `constants` overrides for the objects in the design's table. Shared fields name one object. `trailDetailInfo.source` gives `TrailSource` its values, and the `trailSources` fields name it unless the generator refuses the subset. Add a `names` override for each constant name the drift check reports.
- [ ] 2.5 Where a hand-written `all` (or `TrailDetail.all`) orders values differently from the lexicon's `knownValues`, reorder those `knownValues` in `feed/defs.json` to match, so the generated `all` keeps its order. Run `lintLexicons`.

## 3. Replace the hand-written mirror

- [ ] 3.1 Delete `feed.defs`' types from `Views.kt`, `Posts.kt`, `TimelineItem.kt`, `TrailAttributes.kt`, `TrailDetails.kt`, `TrailReports.kt` and `ClubEvents.kt`. Delete `ActivityMedia.kt`. Delete the constants objects the generator now writes, `SegmentStatus` and `SegmentElevationSource` (from `SegmentRecords.kt`) among them.
- [ ] 3.2 Write the view helpers as extensions in the files that held them:
  - `visibilityOrPublic` on `ActivityView`, `PostView` and `QuotedPost.Post`
  - `CommentView.ref`
  - `SegmentView.currentName` and `groupKey`
  - `DiveSiteView.currentName`
  - `OfficialStatus.closed`
  - `PostEmbedView.Proposal.isOpen`
  - `TrailAttributes.isEmpty`
  - `TrailSources.of(detail)` and `TrailSources.Companion.of(byDetail)`
- [ ] 3.3 Write the constants objects' other members as extensions on the generated objects:
  - `TrailDetail`'s `suggestable`, width constants, `widthKind`, `valueOf`, `replace`, `detailsOf` and `isSuggestion`
  - `TrailSource.imports`
  - `TrailAttributes.Companion`'s `MONTH_DAY`, `isMonthDay`, `WEBSITE` and `isWebsite`
- [ ] 3.4 Trim `TimelineItem.kt` to `TimelineItem` and its serializer. `ACTIVITY_TYPE` aliases `ActivityView.TYPE`, and the `Activity` member encodes through `ActivityView.serializer()` like the others, with no `$type` added by hand.
- [ ] 3.5 Move KDoc from the deleted types that says more than the lexicon descriptions into those descriptions. Run `lintLexicons`.
- [ ] 3.6 Remove overrides the drift check reports as stale, until `:core-lexicon:jvmTest` passes.
- [ ] 3.7 Add a test that decodes a timeline holding an activity, an import card, a post with a quote embed and a repost, plus an unknown kind, and encodes it back unchanged. Add a test that an `ActivityView` decodes with and without `$type`.

## 4. Dependents

- [ ] 4.1 Add the extension imports across `core/data`, `app/fixtures`, `app/common`, the features, `server/appview` and `server/segment-importer`.
- [ ] 4.2 Run `:core-lexicon:generateLexiconDetektTypes`. Name every positional call detekt reports, mapped by the constructors' order at the commit before this change. List any call whose meaning the new order would have changed in the commit message.
- [ ] 4.3 Update AppView tests and fixtures that compare an activity view's JSON exactly, for its `$type`.
- [ ] 4.4 Add `PlaceNameTexts.currentName(segment)` and `currentName(site)` to `:app-common-api`. Point `DiveSitePage`, `SegmentPage`, `StarredSegmentsView`, `DiveSiteBrowseView`, `CreateDiveSiteView` and `DesignGallery` at them.

## 5. Docs

- [ ] 5.1 Update `.agents/rules/lexicons.md`:
  - `feed.defs` joins the generated list
  - every union member carries `$type`
  - the lexicon's `knownValues` order is the constants' order
  - a constants object's other members go in extensions
- [ ] 5.2 Update `AGENTS.md`'s generated list, `.agents/agents/lexicon-auditor.md` and `.agents/skills/lexicon-change/SKILL.md` where they name the hand-written views.

## 6. Verify

- [ ] 6.1 Run `./gradlew check` through `scripts/gradlew-queued.sh`. The Android screenshot references and the trail UI tests must not change.
- [ ] 6.2 Run the iOS `xcodebuild`, with `:iosExport:checkSwiftExportStubs` clean.
- [ ] 6.3 Run `scripts/check-agent-sync.sh`.
