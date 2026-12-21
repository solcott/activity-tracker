# Design

## Context

- **Where links point.** Links are https on the AppView's public host (ui/deep-links). Android App Links and iOS Universal Links verify against that host, so a phone with the app opens them in the app. Anywhere else the AppView answers 404 for these paths today.
- **The web app** is a wasm single-page app. Its one `index.html` has no preview tags and carries `noindex`. Production hosting is still an open item in `docs/runbooks/appview-production.md`; `APPVIEW_WEB_ORIGINS` names its origins once it exists.
- **What may be shown signed out.** `feed/signed-out-pages` already answers activities and posts to a viewer who isn't signed in. The AppView's views take `viewer = null` and apply `served` and `signedOutHidden` (`api/Moderation.kt`), so anything not admitted reads as not found. `getProfile` and `getSegment` answer signed out by the same rules.
- **Images.** The AppView already resizes photos and avatars in memory (`PhotoThumbnails`, Thumbnailator over ImageIO; feed/photo-thumbnails), admitted exactly as the full photo. Inter ships in `:ui-resources` (`nonMobileMain`).
- **No Share action exists.** The activity page's bar holds only the owner's Manage menu or someone else's Report menu. Settings' calendar feed row already copies a link to the clipboard.

## Goals / Non-Goals

**Goals:**
- A link to a Public activity, post, profile or segment shows a title, description and image wherever it is pasted.
- A preview never says more than the signed-out page, and an unserved link looks the same whatever the reason.
- People can hand a link on from the activity and post pages on every platform.

**Non-Goals:**
- Search indexing (`noindex` stays), oEmbed, and embeds for other sites.
- Previews for sites, clubs and other pages: they get the site's card.
- Hosting the web app in production.
- Signed-out pages for profiles, segments and trails: `signed-out-profiles-and-segments` adds them. Until it lands, a browser opens those links as the web app does today, on the front page with the shared-link notice.

## Decisions

### The AppView answers the shareable paths
Shared links already point at the AppView's host, so the AppView answers `GET /profile/{actor}`, `/profile/{actor}/activity/{rkey}`, `/profile/{actor}/post/{rkey}` and `/segment/{did}/{rkey}` with a small HTML page. It holds the preview tags and sends browsers on to the web app: a `<link rel="canonical">`, an immediate `location.replace` to the same path on the first `APPVIEW_WEB_ORIGINS` origin, and a `<meta http-equiv="refresh">` fallback for browsers with scripts off. Crawlers read the head and don't run the script. With no web origin configured, the page shows the title and description as plain text.

The AppView parses the four path shapes itself (`PreviewPaths`), pinned by tests on both sides: the AppView's parse tests, and an `:app-links` test that its links for those screens have those shapes. `:app-links` isn't used on the server: it depends on Circuit and every feature's `-api`. A handle is resolved with the AppView's identity cache, and `og:url` is written with the DID.

*Alternatives:*
- An edge function on the web app's static host would tie previews to a host we haven't chosen, and would have to call the AppView anyway.
- Serving the whole web app from the AppView would make the AppView a static host.

### Built only from the signed-out views
Each page kind calls the same view function the XRPC query uses, with `viewer = null`: `views.activity`, `views.post`, `views.profile`, `segments.segment`. Anything those answer as not found, or any failure, gives the site's card, byte for byte the same page whatever the reason. Only `og:url` echoes the request, which the visitor already has. So privacy follows the existing rules and adds none:
- tiers;
- detail categories (only the summary figures the signed-out page shows);
- hidden ends and privacy zones (the served track);
- blocks: none apply with no viewer;
- takedowns, opt-outs, and unserved accounts.

A new catalogue entry in `privacy-model.md` says so under "A viewer who isn't signed in".

### Wording
Wording is built in the AppView in a small `PreviewTexts`, English only, matching the brief:

| Page | Title | Description |
|---|---|---|
| Activity | its title (`Morning run on Lone Peak`) | `Alice Rivera's run · 12.4 km · 1:02:15 · 20 Dec 2026` |
| Post | `Alice Rivera on Activity Tracker` | the post's text |
| Profile | `Alice Rivera (@alice.bsky.social)` | the bio, or `Alice Rivera's activities on Activity Tracker` |
| Segment | its name | `Run segment · 1.2 km · +85 m` |
| Site's card | `Activity Tracker` | the front page's line |

- The figures are metric, formatted on the AppView with the same rounding as `StatText`'s metric branch. A test holds the two to the same strings for a set of values.
- A description is cut at a word before 200 characters, with an ellipsis.
- Every value is HTML-escaped.
- A crawler sends no locale we can trust, so previews stay English until the app has a second language.

### The image
`og:image` points at `/preview/{kind}/{did}/{rkey}.png` (or `/preview/profile/{did}.png`) on the AppView. For an activity whose first signed-out photo exists, it points at that photo's existing thumbnail route at its largest bucket instead.

The route card is drawn with Java2D, headless, at 1200 by 630:
- **Ground:** the web shell's sky (`web-sky`) with the far and near ranges as two filled paths, the same shapes as the web shell's heading, exported once as path data.
- **Text:**
  - the wordmark top left;
  - the title (Inter SemiBold, two lines at most, with an ellipsis);
  - the name and sport (Inter Regular, white at 80%);
  - up to three figures as stat blocks: value in Inter SemiBold over a label at 80%.
- **The route:** the served track, simplified and fitted into the right half with its aspect kept, a 6 px white line with round joins on a faint darker casing. It has no basemap and no markers for start or end.
- **No route:** the sport's icon in white at the route's place.
- **Profile card:** the sky and ranges with the avatar in a white-ringed circle, the name and handle beside it. An athlete without an avatar gets the initial in the circle.
- **Segment card:** the same as an activity, with the segment's distance, gain and average grade.

The fonts are copied from `:ui-resources` into the AppView's resources at build time by a Gradle copy task, not committed twice. The sky and range colours come from DESIGN.md's web chrome tokens; a test checks them against `WebChromeLight`.

*Alternatives:*
- Skia (skiko) on the server is a large native dependency for one image.
- Drawing a basemap would need a tile source and would show where the athlete was more plainly.

### Caching
- Rendered PNGs are held in memory only, in the same bounded cache as thumbnails. The key is the subject, its record CID and the served track's hash, so an edit renders anew.
- Responses send `Cache-Control: public, max-age=3600`.
- The preview route re-checks the subject on every request it renders or serves from memory, so a subject that stops being served answers 404 at once from us, and within the hour from any cache downstream.
- Preview pages send `max-age=600`.

### Rate limits
The preview pages and images join `installRateLimits` as their own bucket per client address, sized like the public avatar routes. A crawler burst from one platform can't starve the XRPC routes.

### Share in the clients
- **The link:** `AppLinkRoutes.linkOf(screen)` on the configured AppView host, as `https://<host><path>`, through a new `AppLinkRoutes.shareUrl(screen, host)`. The activity and post contracts expose it as `shareLink` on their states, so Swift doesn't build it.
- **Compose:**
  - An `AppIconButton(AppIcon.Share)` in `AppTopBar`'s actions, before the Manage or Report menu.
  - On Android, `Intent.ACTION_SEND` through the system chooser.
  - On desktop and web, the clipboard, with a snackbar saying "Link copied". The page places `ShareLinkAction` (`:app-common-ui`), which asks `rememberLinkSharer()`, an `expect` with an Android actual (the chooser) and a desktop and web one (the clipboard), as `rememberFileHandOff` does for exports, so the page has no platform code. "Link copied" is a short note over the foot of the window, since the shells have no snackbar host.
- **iOS:** SwiftUI's `ShareLink(item: URL)` in the page's toolbar (`ActivityPage`, `PostPage`). A link needs no "did it run" answer, so `ShareLink` fits here, unlike an export.
- **Signed-out web pages** offer Copy link too.

### The web app's own page
`index.html` gains the site's card tags (static, with an absolute image URL to the AppView's `/preview/site.png`), so a link to the web origin reads as the site.

## Risks / Trade-offs

- **A cached image outlives a visibility change by up to an hour** on Bluesky's or a chat's own cache, which we can't purge. An hour is the bound we state, and it is no worse than any link card on the web. The page and image stop answering at once from us.
- **A crawler fetching a profile link** sees the name, handle, bio and avatar, which are already public on the athlete's Bluesky profile. Opted-out athletes get the site's card.
- **The rendering cost of a burst.** This is bounded by the rate limit, the in-memory cache and one render per key at a time, as thumbnails are.
- **Previews for profiles and segments arrive before their pages** if this change lands first: a visitor clicking one lands on the front page's notice until `signed-out-profiles-and-segments` ships those pages. Trails get their preview with that change.
- **English-only wording.** It matches the app today.
