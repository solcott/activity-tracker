# Tasks

Every group from 3 on ends the same way. "Land" below means:

- the group's Android references and iOS snapshots are re-recorded, and the changed images read at phone and wide widths, light and dark, and at large text;
- its modules' detekt baselines are regenerated and hold no `NoCardSurface` entry;
- its screens' entries in DESIGN.md describe the open page;
- `fastCheck` and the group's Swift tests pass.

## 1. Foundation

- [ ] 1.1 Add `PageRhythm`, `AppGroup`, `AppRowGroup` and `AppTile` to `:ui-designsystem`, with the `titleLarge` section heading and its heading semantics; verify with Compose tests for the gutter, 40dp and 10dp gaps, hairlines between rows only, and the heading role
- [ ] 1.2 Add the same rhythm to `iosApp/iosApp/Design` (the plain list page, `SectionHeader` at the section size, a tile), leaving Settings and forms on the system's grouped list; verify in `DesignGallery` snapshots, light, dark and at a large text size
- [ ] 1.3 Turn `AppNotice` and `NoticeCard` into filled notices with no outline; verify their screenshots and the contrast tests
- [ ] 1.4 Add the detekt rule `NoCardSurface` (`AppCard`, `AppStripCard`, a bordered `Surface` in feature code) with today's uses in the baselines; verify with rule tests and `:detekt-rules:test`
- [ ] 1.5 Add `AppTabs` (one scrolling row, edge fades, the chosen tab kept in view, content-width tabs) to `:ui-designsystem`; verify with Compose tests for tab semantics, arrow keys moving focus without choosing, five views at 360dp and two at 1280dp
- [ ] 1.6 Add `AppChoiceRow` beside `AppChoiceList` (48dp targets, equal shares on request, stacking when a label doesn't fit, nothing chosen); verify with Compose tests for each, at the largest text size and right to left
- [ ] 1.7 Move Clubs home, a club's views, Manage club and Profile to `AppTabs`, every value choice to `AppChoiceRow`, and `BoardSegments` and the venue's sport choice to filter chips; delete `AppSegmentedControl` and `AppViewRow`, and point `UseAdaptiveComponents` at the new pair; verify a search finds neither, the screens' UI tests pass and their screenshots are read
- [ ] 1.8 On iOS, hold segmented pickers to 420pt, make them menus at accessibility sizes, and scroll a club's five views in one control in place of `ClubViewRow`'s capsules, and give an event's answer the same control at its large size in place of its three buttons; verify snapshots on iPhone, iPad and at an accessibility size
- [ ] 1.9 Rewrite DESIGN.md's Elevation, Card pages, Cards, Section headings, Card rows, Strips, Choices in a strip and A page's views for the open page (and `adaptive-ui.md`'s wrapper list), replace The Hairline Not Shadow Rule, and update `.impeccable/design-full.md` and `design.json`; verify `impeccable context` reports no stale map

## 2. Activity header

- [ ] 2.1 Add the dusk scheme for content on the header (white text, light violet marks, maps on the page's own scheme) in Compose and Swift; verify contrast tests at 4.5:1 for text, badges and muted labels on dusk and on both sky colours
- [ ] 2.2 Replace `LogbookPanel` with `ActivityHeader` in `:feature-detail-ui`, holding the mosaic or effort picture, title, author line, lines, figures and story; verify UI tests for its order, the picture's place per width, story jumps and a page with nothing to picture
- [ ] 2.3 Put the app bar and status bar on the header until it scrolls away, with the title rule kept; verify the bar tests and Android screenshots at the top and scrolled
- [ ] 2.4 Build the same header natively in `ActivityPage.swift`; verify snapshots for a ride, a strength workout, a dive and a manual walk

## 3. Activity page

- [ ] 3.1 Move the lead card, strips, tables, training load, social block, segments, routes, summits, venue, Together with and owner cards to groups; verify with `ContentLoadingConformanceTest`, `ActivityPageTest` and the page's UI tests
- [ ] 3.2 Lay the wide page out as header, charts and a 400dp trailing column that stays in view, All data opening in the column; verify layout tests at 600, 840 and 1280dp, and on iPad in both orientations
- [ ] 3.3 Draw the header in the web's sky with no ranges, signed in and signed out; verify in the running web app at 1440 and 390dp, light and dark, with the keyboard
- [ ] 3.4 Move All data, the import preview and the shared activity page; land the group

## 4. Feed and social

- [ ] 4.1 Redraw `ActivityCard` and `ActivityCardView` as open items (author, title, picture edge to edge, figures) split by hairlines; verify the card content tests with the new order and the media label and blur tests
- [ ] 4.2 Redraw post cards, quotes and proposals with one tile and no outline; verify `PostsSnapshotTests` and the post UI tests
- [ ] 4.3 Move the post page, comments, quotes, the feed's side columns, goal tiles and the import card; check feed scrolling with `scripts/compose-trace.sh` against main; land the group
- [ ] 4.4 Show the user the activity page, the feed, Clubs' tabs and an event's answer bar running on Android, iOS, desktop and web, and adjust the rhythm from what they say before group 5

## 5. Profile and people

- [ ] 5.1 Move Profile, Edit profile, the climbing and goals groups, organization header, follow lists, search, invites and the Inbox's decision groups; land the group

## 6. Places and map browse

- [ ] 6.1 Move segment, trail, site, route and board pages: groups on the page or on their sheet, and signs unchanged; verify a trail page with every section reads clearly at phone width
- [ ] 6.2 Move map browse, starred segments, reports and photos; keep the floating selection as a filled surface; land the group

## 7. Clubs

- [ ] 7.1 Move Clubs home, club pages, threads, events, races, stats, trails and stewardship; land the group
- [ ] 7.2 Move club settings, review, moderation and create forms; land the group

## 8. Gear and goals

- [ ] 8.1 Move the gear list, items, collections and ignored sensors; land the group
- [ ] 8.2 Move Goals, a goal's page, new goal and pauses; land the group

## 9. Record, add and edit

- [ ] 9.1 Move Record's sheet, heart zones and live segments, checking them in the largest text and in light mode for outdoor use; land the group
- [ ] 9.2 Move import, batch, duplicate compare and uploads; land the group
- [ ] 9.3 Move Add and Edit activity, trim and combine, after rebasing on any in-flight change to the activity form; land the group

## 10. Settings, sign-in and safety

- [ ] 10.1 Move Settings, zones, thresholds, privacy zones, sensors and account pages on Android, desktop and web, confirming iOS stays on the system's grouped lists; land the group
- [ ] 10.2 Move sign-in, create account, onboarding, report, moderation and the privacy page; land the group

## 11. Remove the card

- [ ] 11.1 Delete `AppCard`, `AppStripCard`, `HighlightPlacement.Fill`, `AppCardColors.container` and `cardSpacing()`, and leave `NoCardSurface` with no baseline entries; verify a search finds none of them
- [ ] 11.2 Run the full `check`, `scripts/ios-test.sh` and the finish review over captures of every platform; verify all pass and the review's findings are fixed
- [ ] 11.3 Record the finished groups in `.impeccable/redesign-status.md`; verify every screen it lists is marked for the open page

## Workflow follow-up

- Archive the change once every group has landed.
