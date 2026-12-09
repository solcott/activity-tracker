# Tasks

## 1. Shared action row (Compose)

- [x] 1.1 Rework `CardActionRow` into fixed slots (like, comment/reply, repost, quote, menu) and give `CardAction` an optional count target with its own semantics; one `actionTint(given)` for icon and count. Verify: new `CardActionsUiTest` in `:app-common-ui` covers order, split targets, labels ("Like, 3 likes", selected once given) and 48dp bounds.
- [x] 1.2 Make `CardCount` hide zero, in its drawing and its spoken label. Verify: `ActivityCardContentTest` and `PostCardContentTest` updated for zero counts.
- [x] 1.3 Add the label strings (with plurals) to `strings.xml`; run `generateIosResources`. Verify: `checkIosResources` passes.

## 2. Shared action row (iOS)

- [x] 2.1 Mirror 1.1 and 1.2 in `Screens/CardActions.swift`: fixed slots, split count target, one tint, zero hidden, accessibility labels from the shared strings. Verify: the Design `likes` snapshot and a new `CardActions` snapshot record and compare on the iOS 26.0 simulator.

## 3. Cards

- [x] 3.1 Activity card and post card draw through the slots on both platforms, with zero hidden. Verify: `FeedCardsUiTest`, `PostsUiTest`; Android ActivityCardPreviews, PostCardPreviews, Feed references; iOS ActivityCard, Posts, Feed snapshots.
- [x] 3.2 Inert cards (dive site, moderation, import previews) pass no actions; iOS loses the dead comment button. Verify: a UI test that the dive site's cards have no action controls; DiveSite, Moderation, ImportBatch references and snapshots.

## 4. Subject pages

- [x] 4.1 Activity page: the social card opens with the action row (Like, Comment, ⋯), icon acts, count opens the list; `SocialCountsRow` use goes. Verify: activity page UI test for icon vs count taps and Like's selected state; `ActivityPageTextsTest`; ActivityDetail references, ActivityPage snapshots.
- [x] 4.2 Post page: the post's card draws no action row; the social card opens with Like, Comment, Repost, Quote, ⋯ with split taps; the counts row goes. Verify: `PostPageUiTest` (likers, reposters and quotes open from counts, icons act, menu opens from the row); PostPage, PostQuotes references and Posts snapshots.
- [x] 4.3 Delete `SocialCountsRow`, `SocialCount`, `CommentCount` and the iOS `SocialCount` once unused. Verify: the build and `cpdCheck` report show no leftovers.

## 5. Comments and threads

- [x] 5.1 A comment's row becomes Like, Reply (icon and label, ink muted), ⋯ on both platforms; `LikeButton` goes. Verify: `CommentsUiTest` (order, Reply opens the reply field, own comment shows a count without a button); Comments references and snapshots.
- [x] 5.2 Club thread: the thread's row is Like, Comment, ⋯ with the selected state and labels; its comments use 5.1's row. Verify: `ClubDiscussionsUiTest`; ClubThread references and ClubDiscussion snapshots.

## 6. Docs and cleanup

- [x] 6.1 DESIGN.md: move the Feed card's "one quiet action row" into an "Action row" component section (order, amber rule, zero hidden, split taps on pages, Reply), pointed to from Feed card, Comments and Club thread; update `.impeccable/design.json`. Verify: the doc reads with no violet count anywhere.
- [x] 6.2 Remove the strings left unused and regenerate the iOS catalog. Verify: Android lint has no UnusedResources for them; `checkIosResources` passes.
- [x] 6.3 Run `./gradlew check` and the iOS build and snapshot tests. Verify: both pass.
