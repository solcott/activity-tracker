# Tasks

Starts after `record-import-redesign` lands, since Join activity uses its shared activity form.

## 1. Lexicon and AppView

- [x] 1.1 Add `sports`, `viewer` (`#viewerState`) and `latestActivity` (a new `#latestActivity`: URI, sport, distance, optional start) to `actor.defs#profileViewBasic`, all optional, in the JSON and the `core/lexicon` mirror, following the `lexicon-change` skill. Verify: `./gradlew :core-lexicon:jvmTest` and the `lexicon-auditor` agent finding no mismatch.
- [x] 1.2 Fill them in the AppView's basic actor views, for a whole page at once:
  - sports from the profile;
  - viewer state with one join, using effective follows;
  - the latest activity from one `ROW_NUMBER()` query restricted by `visibleTo`, with its start only at its Start time tier.

  Add the `activities (author, start)` index with a Flyway migration if it doesn't exist.

  Verify: `./gradlew :server-appview:test` with tests for:
  - each tier;
  - a narrower Start time;
  - nothing visible;
  - a block;
  - signed out;
  - `getBlocks` and `getMutes` carrying no activity;
  - the query count per page not growing with the page.

## 2. Shared rules and parts

- [x] 2.1 Add the shared people rules in `:app-common-api`:
  - the relationship from `viewer`;
  - `PeopleSections` for Followers, Following and search results;
  - `PeopleTexts` for the latest activity line, badges, section titles and the Inbox's words.

  Verify: unit tests, including someone else's lists, the viewer's own row and a missing start.
- [x] 2.2 Add `PersonRow` to `:app-common-ui`:
  - avatar, name, handle, badge, sport icons, activity line and a trailing slot;
  - built from `ui/adaptive`;
  - with `ComponentPreview` screenshots at normal and large text, light and dark.

  Verify: `./gradlew :androidApp:updateDebugScreenshotTestDefaultTestSuite`, then check the new references.
- [x] 2.3 Add a shared row follow action in `:app-common-presenter`, using the profile's follow, unfollow and cancel writes with `rememberSingleFlight`, keeping a row's section until reload. Verify: presenter tests for Follow, Following, Requested and a write in flight.
- [x] 2.4 Add the native `PersonRow` to `iosApp/iosApp/Design` and the design gallery. Verify: gallery snapshots on iOS 26.0, light, dark and accessibility size.

## 3. Search and recent searches

- [x] 3.1 Add `recent_searches` to `AppDatabase` (`core/data`) with a Room migration, and a repository that records, moves to the top, caps at 20, removes, clears, hides blocked accounts and deletes an account's rows on sign-out. Verify: Room in-memory tests on `jvmTest` for each, and the migration test.
- [x] 3.2 Give `AthleteSearchState` the recent searches with Clear and remove, results sectioned You follow and Others, and the row follow action. Record an opened result. Verify: presenter tests.
- [x] 3.3 Compose `AthleteSearchUi` with person rows, Recent and the sections. Verify: UI tests and screenshots updated (recent, none, results, no matches, large text).
- [x] 3.4 Native `AthleteSearchView` with `searchable`, Recent and sections. Verify: snapshots updated and checked on iOS 26.0.

## 4. Followers, Following, blocked and muted

- [x] 4.1 Section `FollowListState` with `PeopleSections` and counts, keeping paging, Remove and the empty message, with the row follow action. Verify: presenter tests for own and someone else's lists, and `ContentLoadingConformanceTest`.
- [x] 4.2 Compose `FollowListUi` and `BlockListUi` with person rows (block list: Unblock or Unmute, no activity). Verify: UI tests and screenshots updated.
- [x] 4.3 Native `FollowListView` and `BlockListView` the same. Verify: snapshots updated and checked.

## 5. Inbox

- [x] 5.1 Scaffold `feature/inbox` (`InboxScreen`, `InboxState`, `InboxEvent`) with the `new-screen` skill, with samples in `:app-fixtures`. Verify: `./gradlew checkModuleBoundaries composeStabilityCheck`.
- [x] 5.2 Write `InboxPresenter` over the follow request and invite repositories:
  - the count;
  - sections that load and page on their own;
  - decision answers through the existing writes;
  - Declined with both kinds;
  - sign in again once.

  Move the presenter tests from `FollowRequestsPresenter` and `ActivityInvitesPresenter` to it. Verify: `./gradlew :feature-inbox-presenter:jvmTest`.
- [x] 5.3 Compose `InboxUi`:
  - the count banner;
  - decision cards with one filled action each;
  - Declined folded with `StripMotion`.

  Verify: UI tests and screenshots (waiting, invites only, nothing waiting, a failed section, sign in again, large text, wide).
- [x] 5.4 Native `InboxView` with a `DisclosureGroup` for Declined. Verify: snapshots updated and checked on iOS 26.0.
- [x] 5.5 Give `ProfileState` the Inbox count, and replace the two own-profile entries with Inbox on both platforms. Verify: presenter tests for each case, and profile screenshots and snapshots updated.
- [x] 5.6 Route `you/inbox` and the old Follow requests and Activity invites paths to `InboxScreen` in `AppLinkRoutes`. Remove `FollowRequestsScreen` and `ActivityInvitesScreen`, with their UIs, presenters, fixtures, screenshots and iOS views. Verify: link round-trip tests, and `./gradlew check`.

## 6. Join activity

- [x] 6.1 Draw Join activity with the shared activity form in Compose: the inviter's row, the map-and-figures card, Title and Who sees it, the intro as `AppExplanation`, the overlap notice, Join, and Decline as a text action. Verify: UI tests and `AcceptInvite` screenshots updated.
- [x] 6.2 Native `AcceptInviteView` with the native activity form, the same. Verify: snapshots updated and checked.

## 7. Design system record and checks

- [x] 7.1 Reconcile DESIGN.md's Person row, Relationship sections and Inbox entries with what shipped, and list `PersonRow` in `.agents/rules/adaptive-ui.md`. Verify: DESIGN.md matches the built pages, and `.impeccable/design.json` is refreshed by the impeccable documenter.
- [x] 7.2 Run the impeccable finish review against the People surface brief on Android and iOS captures, and fix what it finds. Verify: the verdict is recorded in the brief.
- [x] 7.3 Mark group 8 done in `.impeccable/redesign-status.md`. Verify: `./gradlew check` and `scripts/check-public-safety.sh` pass.

## Workflow follow-up

- Archive with `/opsx:archive people-redesign` once every task is done.
