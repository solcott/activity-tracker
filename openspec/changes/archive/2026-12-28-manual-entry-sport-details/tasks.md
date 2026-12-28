# Tasks

The app isn't in production, so everything ships together, the AppView first. iOS snapshots compare only on an iOS 26.0 simulator.

## 1. The athlete's own places

- [x] 1.1 Change the two query lexicons (design decision 4): `activity` optional in both, `sport` and `subSport` on `getActivityVenues`, `yours` on `getActivityCrags` with a view of a crag and its visits. Regenerate the models. Verify: `lintLexicons`, `LexiconMirrorTest`, `LexiconGuidelinesTest`, and `PermissionSetCoverageTest` and `ScopeBreadthTest` with no scope changed.
- [x] 1.2 Serve both lists without an activity. Verify: route tests for venues by sport and sub-sport, counts over every visibility, most first, the limit of 10, a place no longer live, another athlete's visits left out, no viewer, neither activity nor sport, and every existing answer with an activity unchanged.
- [x] 1.3 Read them in `core/data-sites`. Verify: repository tests with and without an activity.

## 2. Shared editors

- [x] 2.1 Move the crag, venue and tick presenters and their helpers to `app/common/presenter`, taking a seed in place of the loaded activity (design decision 3), with Edit on top of them. Verify: Edit's presenter tests pass unchanged, and `checkModuleBoundaries`.
- [x] 2.2 Add Your crags to the Crag strip's field and texts, for Edit's climb with no track too, and read a pick as "your pick". Verify: presenter tests for a track with crags, one with none, and no track; `SharedTextNamesTest`.
- [x] 2.3 Keep the description with its mentions, the photos, who sees it and the open strip while another page is on top (design decision 7). First write a test in Edit that loses them. Verify: tests through the back stack for Add and Edit, each going to Add a missing route and back both ways, and once through the presenter host.

## 3. Saving

- [x] 3.1 Add the crag, venue and ticks to `ActivityDraft` and its record. Verify: unit tests for the categories held, each at a tier narrower than the activity, and a draft with none unchanged.
- [x] 3.2 Give a new route's tick its CID before queueing, or queue the ticks as a move after the activity (design decision 6). Verify: tests online, offline then online, a refused and discarded route, and that no queued record holds a blank CID.
- [x] 3.3 Wire the strips into Add activity, the dive site included. Verify: presenter tests for each `record/manual-entry` scenario, the strips for every sport in design decision 2, a sport changed and changed back, Map and Ticks offered from the first pick, and one save for a double tap.

## 4. Compose

- [x] 4.1 Reorder `ActivityForm`: the sport's card under the figures, with the strips it brings, and one strip open across both cards (design decision 1). Verify: `ActivityFormUiTest`, and UI tests of the Save step, import and Join activity.
- [x] 4.2 Place the strips in Add activity, and Dive site for an imported dive. Verify: UI tests for Tab order through both cards, a pick by keyboard, the tick sheet, and the location asked for only on the tap.
- [x] 4.3 Add samples: a climb with a crag and routes, Crag open with and without visits, a pool swim with Venue open, a dive, and long names. Verify: `./gradlew :app-fixtures:compileKotlinJvm`.
- [x] 4.4 Update the screenshot references. Verify: look at every changed image in light, dark, large text and wide, the Save step's and import's included.

## 5. iOS

- [x] 5.1 Reorder `ActivityFormSections` the same way and place the strips in `ManualActivityView`. Verify: Swift tests, and snapshots on iOS 26.0 in light, dark and an accessibility size.
- [x] 5.2 Check the strips, the location prompt, and a trip to Add a missing route and back on a simulator. Verify: each iOS scenario in `feed/activity-visibility` seen working.

## 6. Docs

- [x] 6.1 Update `privacy-model.md` and `appview-segments.md` (the lists without an activity), `data-and-auth.md` (a new entry's ticks), and "Activity form" in `.impeccable/design-full.md`. Verify: `scripts/check-agent-sync.sh`.

## 7. Integration checks

- [x] 7.1 Run `./gradlew check` and `scripts/ios-test.sh`. Verify: both pass.
- [x] 7.2 On the local stack, as alice, add yesterday's climb with a crag, a listed route, a new route and a private Map, then a pool swim with a venue. Look as a follower and as a stranger, on the page and in the API's answers. Verify: the visits, routes and Your crags count follow, and nobody else is served the crag pick or its visit (a public tick still names its route's crag).
- [x] 7.3 Repeat the climb with the connection cut before the new route is sent. Verify: the route, climb and ticks all arrive once it is back.
- [x] 7.4 Run `atproto-guidelines-review` over the diff. Verify: no open finding.

## Workflow follow-up

- Archive the change with `openspec-archive-change` once it has merged.
- Then start `manual-dive-details` (F3) with its design round.
