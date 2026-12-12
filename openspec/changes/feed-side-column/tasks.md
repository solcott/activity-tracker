# Tasks

Needs `athlete-week-summary`, `app-shell-foundation` and the three shell changes merged first, and `SearchHandoff` (`desktop-shell-dock`).

## 1. Brief

- [ ] 1.1 Re-read the shell's surface brief and its "Side column round" before editing. Verify: the verdict lines are quoted in the PR description.

## 2. State

- [ ] 2.1 Add `FeedSide`, `FeedSideTexts`, `FeedEvent.SideShown` and `FeedEvent.Find`, loading upcoming events and clubs only once shown, and the hand-off to Search. Verify: `FeedPresenterTest` cases for no requests until shown, the loads and their retries, and Find opening Search with the query. Add samples in `FeedSamples` for loaded, empty, no clubs and failed.

## 3. Compose

- [ ] 3.1 Move `ListWithPane` to `:app-common-ui` as `WithSidePane`, and use it in `ListScreen` unchanged. Verify: the existing list screenshots don't change.
- [ ] 3.2 Build `FeedSideColumn` (Coming up, Find athletes; Your week and Your clubs for the web) and place it beside the feed on Expanded Android and desktop windows. Verify: a feed UI test for the column's cards and Find, and screenshots of the feed at Expanded.

## 4. The web

- [ ] 4.1 Add `LocalContentAlignment`, `ReadableList` and `readableWidth` starting under the heading from 840dp in the web shell. Verify: a jvmTest of the padding at 760, 900 and 1,440dp, and web-look screenshots of several pages.
- [ ] 4.2 Place the web feed's column: 296dp beside the cards, rising with the sky, then staying under the header. Verify: a UI test scrolling the feed checks the column's top before and after the sky has gone.
- [ ] 4.3 Add `WebPage.headerExtra` and the feed's `FeedFilterButton` with `FeedFilterTexts.summary`. Verify: a UI test that, once scrolled, the header's button opens the choices and a choice changes the filter, and a jvmTest of the summary text.

## 5. iOS

- [ ] 5.1 Lay `FeedPage` out with `FeedSideView` when `SidePane` fits, sending `SideShown`. Verify: iPad snapshots of the feed with events, with none and with no clubs, light and dark.

## 6. Finish

- [ ] 6.1 Update the Android screenshot references and the iOS snapshots after looking at them. Verify: both suites pass.
- [ ] 6.2 Run the Impeccable finish review on the web at 1,280dp (feed, scrolled feed, Leaderboards, Settings), desktop at 1,280dp, an Android tablet and an iPad, fix what it finds, and record the verdict in the brief. Verify: the verdict line in the brief.
- [ ] 6.3 Update DESIGN.md's "Web shell" and "Wide windows" (the feed's column, start alignment). Verify: every heading DESIGN.md cites exists.
- [ ] 6.4 Run `./gradlew check` through gradle-runner, and the iOS build. Verify: both pass.
