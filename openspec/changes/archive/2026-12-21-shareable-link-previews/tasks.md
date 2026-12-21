# Tasks

## 1. Preview pages on the AppView

- [x] 1.1 Add `PreviewTexts` (title, description, alt text per kind; 200-character word cut; HTML escaping) with metric figures matching `StatText`'s metric strings; verify with unit tests for each kind, a strength session with no distance, a profile without a bio, long text and a value holding `<` and `"`
- [x] 1.2 Add the preview page renderer: the head's `og:*`, `twitter:card`, canonical and `noindex` tags, the `location.replace` and meta refresh to the first `APPVIEW_WEB_ORIGINS` origin's same path, and the plain-text body when none is set; verify with a test reading the tags and both redirect forms
- [x] 1.3 Route `GET /profile/{actor}`, `/profile/{actor}/activity/{rkey}`, `/profile/{actor}/post/{rkey}` and `/segment/{did}/{rkey}` through the AppView's own `PreviewPaths` parsing, resolve handles, and build each from its view with `viewer = null`; verify with route tests for a Public activity, a post, a profile, a segment and a handle path whose `og:url` carries the DID
- [x] 1.4 Answer the site's card for every subject the signed-out views don't serve and for other link paths; verify with a test that a Followers activity, an opted-out athlete's run, a `!no-unauthenticated` profile, a taken-down post and a missing rkey all give byte-identical pages apart from `og:url`, and that a Public activity with an Only me heart rate mentions no heart rate
- [x] 1.5 Keep `/oauth/`, `/xrpc/` and `/.well-known/` untouched and check the routes don't shadow the club `events.ics` or privacy page; verify with the existing route tests passing

## 2. Preview images

- [x] 2.1 Add a Gradle copy of Inter (regular, medium, semibold) and the sport icons from `:ui-resources` into the AppView's resources, and move the web chrome's range paths, easing and far-range colour into `:core-model` (`SkyRanges`, beside `ShellPalette`), which the web shell and the AppView both draw from, with `SportIconNames`; verify the web shell still builds from them
- [x] 2.2 Draw the activity and segment route card with Java2D (sky, ranges, wordmark, title, name and sport, up to three stat blocks, the served track simplified and fitted, or the sport's icon with no route); verify with golden-image tests for a ride, a run with hidden ends (the hidden part absent) and a strength session
- [x] 2.3 Draw the profile card (avatar in a ringed circle or the initial, name and handle) and the site's image; verify with golden-image tests
- [x] 2.4 Serve `/preview/...png`, pointing an activity with a signed-out photo at its largest thumbnail instead; re-check that the subject is served on every request, hold renders in the bounded in-memory cache keyed by subject, CID and track hash, and send `max-age=3600`; verify with tests that a Public activity's image answers, and after it is made Followers answers 404
- [x] 2.5 Add a preview bucket to `installRateLimits` sized like the avatar routes, and send `max-age=600` on preview pages; verify with a rate-limit test

## 3. Share in the clients

- [x] 3.1 Add `AppLinkRoutes.shareUrl(screen, host)` and a `shareLink` on the activity and post states (detail and post `-api`, filled by their presenters, signed-out pages included); verify with `LinkRoundTripTest`-style tests that a handle-opened page shares the DID link
- [x] 3.2 Add `AppIcon.Share` (Material and SF Symbol) and the strings "Share", "Copy link" and "Link copied", then regenerate iOS resources; verify with `generateIosResources` and `SharedTextNamesTest`
- [x] 3.3 Add `ShareLinkAction` and the platform `LinkSharer` (`rememberLinkSharer`: Android chooser intent, clipboard and a "Link copied" note on desktop and web) in `:app-common-ui`, and Share in the activity and post pages' top bars before their menus; verify with UI tests on the samples and updated screenshot references
- [x] 3.4 Add `ShareLink` to `ActivityPage` and `PostPage` toolbars on iOS; verify with refreshed snapshots on iOS 26.0
- [x] 3.5 Check Share on a running app: the system share sheet on the Android emulator and the iOS simulator, and Copy link in the desktop app and the web app holding the AppView-host link. Done on Android, iOS, desktop and, in Chrome, the web app (2026-12-21): Copy link put the activity's AppView-host link on the clipboard and said "Link copied". The web app loads blank only in the desktop app's built-in browser (`sqlite3.oo1.OpfsDb is not a constructor`), whose workers can't start the OPFS helper worker on that port; Chrome opens it fine. `ActivityShareUiTest` and `PostShareUiTest` cover Copy link in the shared UI

## 4. Web and docs

- [x] 4.1 Give `webApp`'s `index.html` the site's card tags with an absolute image URL; verify by reading the served page from `wasmJsBrowserDevelopmentRun`
- [x] 4.2 Add the link-preview entry under "A viewer who isn't signed in" in `.agents/rules/privacy-model.md`, a note in `appview.md`'s routes, and a line in `docs/runbooks/appview-production.md` that previews need `APPVIEW_WEB_ORIGINS` to send browsers on; verify with `scripts/check-public-safety.sh` and `scripts/check-agent-sync.sh`
- [x] 4.3 End to end on the local stack: fetch a Public activity's, post's, profile's and segment's link with a crawler user agent and read the tags and image, then change the activity to Followers and see the site's card and a 404 image; run `./gradlew check`. Done for an activity, a profile and a segment, and for a Followers and a missing activity (the site's card, a 404 image), with `check` green (2026-12-21); a Public post sharing a name proposal on the local stack gave an article card with its text and the author's profile image (2026-12-21). `PreviewRoutesTest` covers the post page and image

## Workflow follow-up

- Archive with `openspec-archive-change` once every task is done.
