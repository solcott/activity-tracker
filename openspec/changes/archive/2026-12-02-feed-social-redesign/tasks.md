# Tasks

The direction contract is in `.impeccable/surfaces/olcott-activitytracker-app-feed-feedui-kt-ad5d07a0.md`. iOS snapshots compare only on an iOS 26.0 simulator: run them on an iPhone 17 at iOS 26.0.

## 1. Shared rules

- [x] 1.1 Give `ActivityCardContent` (`:app-common-api`) the card's head: `mosaic`, `chart` (the preview chart moves up when there's no route or photos) or `none`. Also say whether the preview still shows under the figures, and give each count a spoken label in place of the joined counts line. Verify: unit tests in `:app-common-ui`'s `ActivityCardContentTest` for a ride with photos, a dive with no route, a run with a route and splits, a strength session, a blurred and a taken-down activity, and a non-public activity (Like and counts as on a public one, `feed/activity-visibility`).
- [x] 1.2 Give `PostCardContent` each count's value and spoken label, and the repost line's placement. Keep `placeType` for the proposal tile's icon. Verify: `PostCardContentTest` for a proposal post, a quote, an unavailable quote, a repost, own and others' posts.
- [x] 1.3 Add `ActivityListEvent.OpenComments` and `PostEvent.OpenComments`. Handle them in `rememberActivityListEventSink` and the post sink by opening the subject's Comments screen. Verify: presenter tests that the feed, the profile and the quotes list open the Comments screen for an activity and a post.
- [x] 1.4 Add each new name to `SharedTextNamesTest`. Verify: `./gradlew :app-common-ui:jvmTest`.

## 2. Fixtures

- [x] 2.1 Extend `ActivityCardSamples` and `PostCardSamples` (`:app-fixtures`):
  - a ride with a route and three photos;
  - a run with a route and splits;
  - a dive with no route or photos;
  - a strength session;
  - a warned activity;
  - a followers-only activity;
  - a proposal post, a quote, a repost.

  Make sure `FeedSamples` holds two days, with a late upload under the earlier day's heading. Verify: `./gradlew :app-fixtures:compileKotlinJvm` and `ContentLoadingConformanceTest`.

## 3. Compose cards

- [x] 3.1 Redraw `ActivityCard` (`:app-common-ui`):
  - the head flush to the card's top and sides (the mosaic at 200dp in Compact and 280dp from Medium, or the chart tile);
  - then the author line, notice, title, dive site, description, figures, locks and preview;
  - then the action row (Like with its count, the comment count, no filled buttons; amber only on a given like).

  A warning notice goes above the head. Verify: `ActivityCardContentTest` and a UI test that the comment count sends `OpenComments` and a mosaic photo sends `OpenMedia` at that index.
- [x] 3.2 Redraw `PostCard`:
  - the repost line above the author;
  - the text;
  - the proposal tile (sport icon, place, name, status, votes) or the quote's inset card;
  - the action row (Like, comments, Repost, Quote with counts, ⋯ for Report or Delete).

  Verify: `PostCardContentTest` and a UI test for each tap in `feed/posts`'s "A post card opens its segment".
- [x] 3.3 Re-render the shared card screenshots (`ActivityCardPreviewsScreenshots` and the post card's) at normal and large text, light and dark, Compact and Expanded. Verify: `./gradlew :androidApp:updateDebugScreenshotTestDefaultTestSuite`, then look at every changed reference.

## 4. Compose pages

- [x] 4.1 Feed (`FeedUi`): one column in `ReadableList` at every width, day headings outside the cards, the filter chips under the bar, and the uploads and prompts rows unchanged. Verify: `FeedUi` tests, then the feed's screenshots updated and checked at phone, tablet and desktop sizes.
- [x] 4.2 Post page (`PostPageUi`): the post card and the social card as a page of cards in one column. Quotes (`PostQuotesUi`): post cards in one column. Verify: UI tests, then their screenshots updated and checked.
- [x] 4.3 Comments (`CommentsUi` in `:app-common-ui` and `feature/comments`): each thread as a card of rows, replies indented and split by hairlines, More replies and failures at the thread's end, the field at the foot of the column. Verify: the Comments UI tests (replying, more replies, own hidden, empty, failed), then screenshots updated and checked.
- [x] 4.4 Profile activities and posts, and the import batch: confirm they draw the new cards with no page code of their own. Verify: their screenshots updated and checked.
- [x] 4.5 Media gallery: confirm opening from a card's mosaic lands on the tapped photo and the gallery is otherwise unchanged. Verify: a UI test through the feed sample, and the gallery screenshots unchanged.

## 5. iOS

- [x] 5.1 `ActivityCardView`, with `MediaMosaicView`, `CardRouteTile` and `CardPreviewBody`: the head as the section's first row with zeroed insets, then the shared order and the action row. Verify: card snapshots updated in `DesignSnapshotTests` (or the card's suite) on iPhone 17 / iOS 26.0, light, dark and accessibility size.
- [x] 5.2 `PostCardView`: the repost line, the proposal tile with its sport icon, the quote's inset card, and the action row with ⋯ (`canReport:`). Verify: snapshots on iOS 26.0.
- [x] 5.3 `FeedPage` and `FeedFilterBar`: the cards in the shared order, with day headers as `SectionHeader`. The scope chip, Add and pull to refresh stay as they are. Verify: feed snapshots on iOS 26.0.
- [x] 5.4 `PostPage`, `QuoteSheet` and `PostQuotesView`: the post card then the social section, and the quotes as native cards. Verify: snapshots on iOS 26.0.
- [x] 5.5 `CommentsView` and `CommentsSection`: each thread a `Section` of the inset grouped list, replies indented, the composer in the bottom `safeAreaInset`. Verify: snapshots on iOS 26.0.
- [x] 5.6 `MediaGalleryView`: opening from a mosaic photo lands on it. Verify: on an iPhone 17 simulator at iOS 26.0 with the local stack, tap the second photo of a card and see "2 of 3".
- [x] 5.7 Build the iOS app and run the snapshot suites twice (record, then compare). Look at each new image before keeping it. Verify: `xcodebuild test` on an iPhone 17 / iOS 26.0 destination passes on the second run.

## 6. Finish

- [x] 6.1 Run `./gradlew check` and `scripts/check-public-safety.sh`. Verify: both pass.
- [x] 6.2 Run the impeccable finish review against the direction contract and `feed-mapled.html` / `feed-mapled-wide-one.html`, with Android screenshots and iOS 26.0 snapshots as the evidence. Apply its material fixes and record the verdict in the surface brief.
- [x] 6.3 Update the Feed card entry in DESIGN.md (written at the lock, 2026-12-02) to what was built, through the documenter with the user's refresh or merge choice, and mark group 2 done in `.impeccable/redesign-status.md`.
