# Tasks

Lands after `add-club-events` (its `AppViewRow`, `EventDateBlock` and `club.getEvents`).

## 1. Contracts and texts

- [x] 1.1 Add `ClubPageTexts` in `feature/club/api`: the week line from a `statsTotal` ("9 members · 14 activities · 412 km"), the week strip's day labels and its accessibility text, and the reply field's hint, as `AppText`. Unit-test each, including a week with no events and a total of zero (design D3, D6, D8).
- [x] 1.2 Add the This week content to `ClubState`: the next upcoming uncancelled event, this week's event days (from the first upcoming and past pages of `club.getEvents`, limited to Monday to Sunday) and this week's totals for the club's default sport (`club.getClubStats`), each loaded beside the feed for members only, with a failure hiding that part (D3). Add a getter for whether the card shows, for both UIs to ask.
- [x] 1.3 Cover the card's content in `ClubPresenterTest`: next ride, several events in a day, events off, stats off, nothing this week, a non-member (no loads), and a failed load hiding only its part.

## 2. Shared pieces

- [ ] 2.1 Build `WeekStrip` in `:app-common-ui` and `iosApp/iosApp/Design`: seven days from Monday, today's label bold, past days muted, an ink ring on event days, each marked day a button (D3, D9). Add it to DESIGN.md's Components.
- [ ] 2.2 Build `ClubIdentityRow` beside `ClubRow` (Compose and iOS): 40px club avatar, name, the muted place and member line, and a trailing slot for the main action (D2).

## 3. The club page on Compose

- [x] 3.1 Redraw `ClubUi`'s header: the identity row for members on every view but About, the full header (mosaic, overlapping avatar, name, details line, visibility badge) with the main action at full width for non-members and on About; drop the header card (D1, D2).
- [x] 3.2 Place the This week card between the identity row and the view row, with the next ride as the Events card body, the strip and the week line (D3).
- [x] 3.3 Keep the view row pinning under the bar and the bar taking the name once the header has gone; make the identity row and the card scroll away (D1, D4).
- [x] 3.4 Restyle Discussions (thread rows in one card, New thread pill, unread mark), Stats (menu chips, `StatBlock` totals, board card with the "you" tint) and About (cards of rules and members, first 8 then All) (D5).
- [x] 3.5 Wide windows: the side pane holds the full header, main action and This week card, the content pane the view row and view (D7).

## 4. The thread page on Compose

- [x] 4.1 Redraw `ClubThreadUi` as a post card (person line with role badge, title, text, photos, embed, `SocialCountsRow`) with Replies under it as rows, replies indented one level, and the comment field pinned at the bottom (D6). The author's role comes from `club.getMembers` asked for the author alone (its existing `actors` filter), so no query changes.

## 5. iOS

- [ ] 5.1 Redraw `ClubPage` to match: identity row or full header, the This week card, the capsule view row in a pinned section header, each view's sections; the side pane once `sidePaneFits` (D7, D8).
- [ ] 5.2 Redraw `ClubDiscussions` and `ClubThreadPageView` (post card, reply rows, `CommentComposer` at the bottom) (D5, D6).
- [ ] 5.3 Update the previews and snapshot suites: member with and without a next ride, events off, non-member, About, Discussions, Stats, the thread page, a wide window, light and dark.

## 6. Samples, tests and screenshots

- [ ] 6.1 Update `ClubSamples` and the thread samples for each state above; keep `ContentLoadingConformanceTest` passing.
- [ ] 6.2 Update `ClubUiTest`, the Discussions and thread UI tests for the identity row, the card's parts and the accessibility text from D9.
- [ ] 6.3 Rewrite the club page and thread screenshot references and look at each before keeping them.

## 7. Finish

- [ ] 7.1 Run a finish review against design D1–D9 and the chosen sketch (`.impeccable/mocks/decision/cp-week.html`), fix what it finds, and record the club identity row and `WeekStrip` in DESIGN.md.
- [ ] 7.2 Run `./gradlew check` and the iOS build and tests, and set group 11 to done in `.impeccable/redesign-status.md`.
