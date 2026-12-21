# Design

## Context

Signed-out pages already exist for an activity and a post (`feed/signed-out-pages`), and they set the pattern this change copies:

- **Routing.** On the web, `SignedOutContent` (`composeApp`) reads the pending link once and asks `AppLinkRoutes.signedOutPageOf` for a signed-out screen. Today that answers only an activity's or post's own page (`SharedActivityScreen`, `SharedPostScreen`), and everything else gets `LoginScreen` with the shared-link notice. Both screens are in `AppScope` and sit in `AppLinkRoutes.excluded`.
- **Reads.** `AnonymousAppView` (`:core-data-feed`, `AppScope`) is an `XrpcClient` with no authenticator. It has `activity`, `streams`, `post`, `comments` and `suggestActors`, each turning `NotFound` into null, and it stores nothing.
- **Presenters.** `SharedActivityPresenter` and `SharedPostPresenter` build the signed-in page's own state (`ActivityDetailState`, `PostPageState`) from those reads, with `SignedOutViewer(author)` set and `viewerDid = SignedOutViewer.NO_ONE`. Every act goes through `SignInAsks` and `navigator.goTo(LoginScreen)`, and an answer of null calls `resetRoot(LoginScreen)`. The UIs draw the sign-in card when `signedOut` is set. iOS registers the shared screens against the native page for the same state and never opens them.
- **AppView.** Every query these pages need already takes an optional viewer and applies the stranger rule when it's null (`visibleTo(null)`, `served`, `signedOutHidden`):
  - `getProfile`, `getAuthorActivities`, `getAuthorPosts`;
  - `getSegment`, `getSegmentLeaderboard`, `getSegmentMayors`;
  - `getPath`, `getPaths`, `getPathConditions`, `getTrailReports`, `getTrailPhotos`;
  - `getPlaceAmenities`.

  Boards use `boardOf(viewer, …)`, which drops `hideFromLeaderboards` athletes. Whether each of these leaves out opted-out athletes and non-Public efforts with no viewer is assumed from `visibleTo(null)` and not yet proven by a test. Tasks check it first.
- **Previews.** `preview/` answers four kinds (`PreviewPath`: profile, activity, post, segment) from `views.profile(null, …)` and `SegmentViews`. Trails have none.
- **Screens.** `ProfileScreen`, `SegmentScreen` and `PathScreen` are `SessionScope`, and their presenters take session repositories (`ProfileRepository`, `SegmentRepository`, `FeedRepository` over `SessionClients`), so they can't run signed out as they are.

## Goals / Non-Goals

**Goals:**
- A profile, a segment and a trail open signed out on the web, each drawn by its existing UI from its existing state, with only what the AppView serves with no viewer.
- Moving between signed-out pages stays signed out. An author's name, a profile's activity card and a trail's segment row open the other page's signed-out view, and back returns.
- One sign-in card per page, built as the activity page's is.
- Trails get Share and a preview. Profiles and segments get Share.
- AppView tests that pin the stranger rule for each query these pages call.

**Non-Goals:**
- Year totals or records on any profile (decided 2026-12-21; the signed-in profile has neither).
- Signed-out sites, clubs, routes, full boards, follow lists and every sub-page.
- A signed-out iOS or Android app.
- Search indexing: the web app keeps `noindex`.

## Decisions

### 1. New `AppScope` screens over the existing states, as for activities

The change adds `SharedProfileScreen(actor)`, `SharedSegmentScreen(uri)` and `SharedPathScreen(uri)`, each in its feature's `-api`, `@CircuitSerializable(AppScope::class)`, and in `AppLinkRoutes.excluded`. Their presenters (`SharedProfilePresenter`, `SharedSegmentPresenter`, `SharedPathPresenter`) return the signed-in screens' own states (`ProfileState`, `SegmentState`, `PathState`), so the existing UIs, samples and iOS native pages draw them unchanged.

*Alternative:* a `signedOut` mode inside the existing presenters. Rejected because those presenters inject a dozen session repositories that can't be built in `AppScope`. Splitting them would touch every signed-in path for a web-only page. The activity page already chose the parallel presenter, and the two stay readable side by side.

Each state gains an optional `signedOut: SignedOutViewer?` (`ProfileState`, `SegmentState`, `PathState`), as `ActivityDetailState` has. The UIs read it to drop own controls and draw the card. Getters on the state decide what drops (`offersFollowControls`, `showsMayor`, `showsOwnPlace`), so iOS needs none of that rule, though it never shows these pages.

### 2. `AnonymousAppView` grows the reads these pages call

The client gets `profile(actor)`, `authorActivities(did, cursor)`, `authorPosts(did, cursor)`, `segment(uri)`, `leaderboard(uri)` (first page, default board, for the leader only), `path(uri, sport)`, `pathConditions(uri)`, `trailPhotos(uri)` and `placeAmenities(uri)`, each null on `NotFound`. Every one still sends no `Authorization`, and `AnonymousAppViewTest` asserts that for each. The page-shaping code the signed-in presenters use stays in shared helpers. Where a helper takes a repository today (`SegmentDisplay`, `PathPresenter`'s grouping), its pure part moves to a function the two presenters both call, with no copy (compose-screens: shared code has one home).

### 3. Signed-out navigation: open what opens signed out, ask for the rest

The signed-out pages share one rule, `SignedOutLinks.open(screen, navigator, asks, reason)` (`:app-common-presenter`):
- a screen that has a signed-out twin goes to the twin: `ActivityDetailScreen` → `SharedActivityScreen`, `PostPageScreen` → `SharedPostScreen`, `ProfileScreen` → `SharedProfileScreen`, `SegmentScreen` → `SharedSegmentScreen`, `PathScreen` → `SharedPathScreen`;
- anything else sets the ask and goes to `LoginScreen`.

The two existing shared presenters adopt it too, so an activity's author name now opens the signed-out profile (a MODIFIED requirement in `feed/signed-out-pages`). `signedOutPageOf` uses the same map, so a link and a tap agree.

### 4. `SignInReason` gains Follow and ReportConditions, and the board ask

`SignInReason.Follow(name)` reads "Sign in to follow {name}". `SignInReason.ReportConditions` reads "Sign in to report conditions". `SignInReason.Leaderboard` reads "Sign in to see the leaderboard". Each is a new `login_heading_*` string that `LoginTexts` maps, so the iOS catalog picks it up through `generateIosResources`.

### 5. Design round brief (Impeccable shape)

The mode is Operate, inside the established world (DESIGN.md, the web shell's violet sky and footer). This is a refinement: no new components, and every piece comes from the existing page.

- **Job.** A visitor taps a shared link from Bluesky or a message, at most mildly curious, and must understand the person, climb or trail in one screen. Success is reading it without friction, then one clear reason to sign in.
- **Heading.** Each page keeps its signed-in heading. What drops away:
  - **Profile:** the More menu (Report, Block, Mute), Follows you, request and inbox counts, the week summary, goals and climbing cards, and own-visibility marks. Follow stays as the filled primary button, because it is the one act a visitor most wants and it asks with their name.
  - **Segment:** Star, Set a goal, the efforts part and Add photos. Report conditions stays in the conditions card, offered whether or not there are reports, and asks to sign in, since reporting is what a rider arriving from a shared link most wants to do. The heading's trail names stay and open the signed-out Trail page.
  - **Trail:** the photo add. Its page, signed in too, reports per segment and has no Report control. The sport filter stays.
- **Sign-in card.** One per page: title, one line, Sign in filled, and Create an account beside it (a link under 600dp). The activity and post pages each have a private `SignedOutCard` today. They first become one `SignedOutCard(title, line, compact, onSignIn, onCreateAccount)` in `:app-common-ui`, whose wording is chosen as `AppText` in `SignedOutTexts` (`:app-common-api`), and then all five pages use it.
  - Profile: "See more from {name}" and "Sign in to follow {name} and see who they follow. Activity Tracker keeps your training in your own ATProto account." It goes under the header's counts: in the header pane when wide, above the tabs when narrow.
  - Segment and trail: "Find your place on {name}" and "Sign in to see your efforts and place, and to report conditions. Activity Tracker keeps your training in your own ATProto account." It goes after the boards row on a segment (after the figure row when there is none), and after the conditions on a trail. When wide, it sits in the side pane on both.

  The card is the only call to sign in on the page. No banner and no second prompt.
- **Boards with no viewer.** The boards row uses its existing "only one has anything" rule: the Leaderboard card fills the row, leader and time, no "Your place" line, and no Mayor card or placeholder. A ranked track keeps "Best laps". Trail rows keep the leader column and drop the "You:" line, so the list reads exactly as for a signed-in athlete who has no effort there.
- **Nothing hints at what's left out.** There are no locked tabs, no greyed rows and no "sign in to see more" in place of a part. Parts that need an account are absent, and the card says what signing in adds.
- **States.** Loading and failure use the page's own `ContentStateLayout` under the sky with the footer. Not served goes to `resetRoot(LoginScreen)` with the shared-link notice, as for an activity.

The builder must not invent new copy beyond the strings above, add parts a signed-in stranger doesn't see, or show any count or board computed differently from the signed-in page.

### 6. Trail preview and Share

`PreviewPath` gains `Trail(did, rkey)` for `/trail/{actor}/{rkey}`. Its text comes from `PreviewTexts.trail(name, sport, distance, segmentCount)`. Its image is the official photo when `getPath(null)` serves one, else a route card of the path's served line (`PreviewCards.route`, the segment's card). `PreviewPage.Kind.WEBSITE` stays for the site card.

Share joins the profile, segment and trail top bars with the existing `ShareLinkAction` and `ShareLinks.of(screen)`. `linkOf` already writes these screens' canonical paths. On iOS, the native profile, segment and trail pages add the same share item.

### 7. Privacy catalogue

The "A viewer who isn't signed in" entry in `privacy-model.md` grows one sentence per page. A profile gives its `getProfile(null)` view, counts as served, and Public activities and posts. A segment or trail gives its record views, conditions and amenities, and boards from Public efforts with opted-out, keep-off-leaderboards and unserved athletes left out, and no Mayor shown. The link previews line names trails.

## Risks / Trade-offs

- **Some AppView queries may not hold the stranger rule exactly.** The leaderboard leader must leave out opted-out athletes (`signedOutHidden`), not just unserved ones, and `getPath`'s per-row leader is computed in its own query. → Tasks write the failing AppView tests first (opted-out leader, Followers effort, keep-off, taken-down activity) and fix the query only where one fails.
- **The Mayor is hidden on the client, though the AppView still answers `getSegmentMayors` signed out.** → The signed-out presenter never calls it. Refusing it with no viewer would break nothing the app does, but it's left alone to stay out of signed-in paths; noted in the catalogue.
- **Parallel presenters can drift from the signed-in ones.** → The pure shaping moves to shared functions (Decision 2), and each page's samples gain a signed-out sample that the UI test, the screenshot suite and `ContentLoadingConformanceTest` all render.
- **Anonymous rate limit.** A profile page makes up to three anonymous calls and a trail up to five, all under `RATE_LIMIT_ANONYMOUS_PER_MINUTE` (120 per address). That's enough for a visitor; a crawler gets previews, not pages.
