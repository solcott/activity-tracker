# Tasks

## 1. AppView: pin the stranger rule

- [x] 1.1 Write `:server-appview` tests calling `getProfile`, `getAuthorActivities` and `getAuthorPosts` with no viewer for a profile with mixed-visibility activities and posts, an opted-out athlete (`hideWhenSignedOut` and `!no-unauthenticated`), a taken-down profile and an unserved account. Fix any query that serves more, and verify with the tests: Public rows only, counts as served, and `ProfileNotFound` the same for every hidden case
- [x] 1.2 Write tests for `getSegmentLeaderboard` and `getPath`'s row leaders with no viewer: a leader whose best effort is Followers, an opted-out leader, a `hideFromLeaderboards` athlete and an effort on a taken-down activity. Fix `boardOf` or the path query only where a test fails, and verify each ranks the next athlete by Public efforts
- [x] 1.3 Write tests that `getSegment`, `getPath`, `getPathConditions`, `getTrailPhotos` and `getPlaceAmenities` answer `NotFound` (or empty) with no viewer for a segment or trail whose creator opted out, was taken down or is gone, and serve it otherwise; verify with the tests
- [x] 1.4 Extend the "A viewer who isn't signed in" entry in `.agents/rules/privacy-model.md` with what a signed-out profile, segment and trail are served (Design 7); verify with `scripts/check-agent-sync.sh` and `scripts/check-public-safety.sh`

## 2. Trail preview

- [x] 2.1 Add `PreviewPath.Trail` for `/trail/{actor}/{rkey}` (handle resolved, `og:url` with the DID) and `PreviewTexts.trail` ("{sport} trail · {distance} · {n} segments", figures left out when absent); verify with `PreviewTexts` unit tests and a route test reading a trail's tags
- [x] 2.2 Give a trail's preview its official photo, else a route card of its served path, and the site's card for a trail not served signed out; verify with a golden-image test for the route card and a test that a taken-down or missing trail gives the site's card and a 404 image (a trail is the importer's, the same for every viewer, so an opt-out never applies)
- [x] 2.3 Add trails to the link-previews line in `privacy-model.md`; verify with `scripts/check-agent-sync.sh`

## 3. Shared signed-out pieces

- [x] 3.1 Add the reads to `AnonymousAppView` (`profile`, `authorActivities`, `authorPosts`, `segment`, `leaderboard`, `path`, `pathConditions`, `trailPhotos`, `placeAmenities`, each null on `NotFound`); verify in `AnonymousAppViewTest` that each sends no `Authorization` and maps `NotFound` to null
- [x] 3.2 Add `SignInReason.Follow(name)`, `ReportConditions` and `Leaderboard`, with their `login_heading_*` strings mapped in the login texts, and regenerate iOS resources; verify with `LoginPresenterTest` headings, `SharedTextNamesTest` and `generateIosResources`
- [x] 3.3 Move the activity and post pages' private `SignedOutCard`s to one `SignedOutCard` in `:app-common-ui`, with its wording as `SignedOutTexts` (`:app-common-api`) for an author, a segment or a trail; verify with the existing `SharedActivityPageUiTest` and post UI tests passing and the screenshot references unchanged
- [x] 3.4 Add `SignedOutLinks` (`:app-common-presenter`), which sends a screen with a signed-out twin to the twin and anything else to `LoginScreen` with its ask, and have `SharedActivityPresenter` and `SharedPostPresenter` use it for the author and commenters; verify with presenter tests that the author opens `SharedProfileScreen` and Likes still asks
- [x] 3.5 Extend `AppLinkRoutes.signedOutPageOf` to a profile's, segment's and trail's own paths, using the same twin map, and add the new screens to `excluded`; verify in `SignedOutPageTest` (profile by handle and DID, segment, trail; follow lists, the full leaderboard, a site and a club still null)

## 4. Signed-out profile

- [x] 4.1 Add `SharedProfileScreen(actor)` (`AppScope`) and `ProfileState.signedOut`, with getters for what drops away (own tools, More menu, week, goals and climbing cards, tabs other than Activities and Posts); verify with `-api` unit tests on the getters
- [x] 4.2 Write `SharedProfilePresenter`: header from `AnonymousAppView.profile`, paged activities and posts, Follow asking `SignInReason.Follow`, cards opening their signed-out pages, and `resetRoot(LoginScreen)` when not served; verify with a presenter test over a `MockEngine` (loaded, paged, Follow asks, opted-out resets, no request carries authorization)
- [x] 4.3 Draw it in `ProfileUi`: drop what the getters drop, Follow as the primary button, the sign-in card under the counts (header pane when wide, above the tabs when narrow), and Share in the top bar for every profile, signed in or not; add `ProfileSamples.signedOut` and verify with a UI test, `ContentLoadingConformanceTest` and new screenshot references at phone and desktop sizes
- [x] 4.4 Register `SharedProfileScreen` on iOS against `ProfilePage` and add Share to its toolbar; verify with `checkIosScreenRegistry` and refreshed profile snapshots on iOS 26.0

## 5. Signed-out segment and trail

- [x] 5.1 Add `SharedSegmentScreen(uri)` and `SharedPathScreen(uri)` (`AppScope`), and `signedOut` on `SegmentState` and `PathState` with getters (`showsMayor`, `showsOwnPlace`, own controls); move the pure shaping both presenters need out of `SegmentPresenter` and `PathPresenter` into shared functions; verify with the existing segment and path presenter tests passing unchanged and new `-api` getter tests
- [x] 5.2 Write `SharedSegmentPresenter`: segment, leader from the first leaderboard page, conditions and amenities, no Mayor call, the board and report asks (Report conditions offered alone, asking `ReportConditions`), trail names opening `SharedPathScreen`, and `resetRoot(LoginScreen)` when not served; verify with a presenter test (loaded, no Mayor request made, leaderboard asks, opted-out resets)
- [x] 5.3 Write `SharedPathPresenter`: path with row leaders, conditions, photo and amenities, the sport filter, rows opening `SharedSegmentScreen`, and photos asking to sign in; verify with a presenter test
- [x] 5.4 Draw both in `SegmentUi` and `PathUi`: the Leaderboard card alone across the boards row, no Mayor card, no "Your place" or "You:" lines, the sign-in card after the boards row (or the figure row) and after the trail's conditions, in the side pane when wide, and Share in both top bars for every viewer; add `SegmentSamples.signedOut` and `PathSamples.signedOut`, and verify with UI tests, `ContentLoadingConformanceTest` and new screenshot references
- [x] 5.5 Register both screens on iOS against `SegmentPage` and the native Trail page, and add Share to their toolbars; verify with `checkIosScreenRegistry` and refreshed snapshots on iOS 26.0

## 6. End to end

- [x] 6.1 Run `./gradlew fastCheck`, then `./gradlew check` before merging; verify both pass
- [x] 6.2 In the web app signed out (Chrome, local stack), open alice's profile by handle, one of her Public runs from it and back, a segment and its trail from its heading, and choose Follow, the Leaderboard card and Report conditions; verify each page shows only Public data with one sign-in card, each ask names its reason, back returns, and an opted-out athlete's profile link shows the shared-link notice
- [x] 6.3 Fetch a trail's link as a crawler from the local AppView; verify its `og:*` tags and image, and that a browser goes on to the signed-out Trail page
