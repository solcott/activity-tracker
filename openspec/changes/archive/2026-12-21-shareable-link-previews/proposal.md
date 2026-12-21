# Proposal

## Why

The guidelines ask that content shared out of an app reads well wherever it lands: a link posted to Bluesky, a chat or an email should show what it points to. Our web app is a wasm single-page app whose one `index.html` has no Open Graph or Twitter card tags (and carries `robots: noindex`), and link-preview crawlers don't run wasm. So a shared activity, post, profile or segment link shows only the bare URL or the site's name, even though `feed/signed-out-pages` already serves exactly those pages to anyone who isn't signed in.

## What Changes

- **Previews for the pages anyone may see.** A request for a shareable path (an activity `/profile/{did}/activity/{rkey}`, a post, a profile or a segment) gets the web app's HTML with `og:title`, `og:description`, `og:image`, `og:url`, `twitter:card` and the canonical URL filled in for that page. Browsers then boot the app as today; crawlers read the tags.
- **Only what a signed-out viewer sees.** The preview is built from the AppView's answer to a viewer who isn't signed in, so it shows nothing more than the signed-out page: no non-public activity, no opted-out athlete (`profile/signed-out-visibility`), no taken-down or blocked content, and no hidden start or end of a route. Anything not served gets the generic site preview, with nothing hinting it exists.
- **A preview image.** An activity's preview image is its first public photo, or else a rendered card of its route (privacy zones and hidden ends removed) with the sport, distance and time; profiles use the avatar, segments their route. Images are rendered on the AppView, sized for link cards, and cached no longer than the page's own visibility allows.
- **Indexing stays off.** `noindex` stays for now: previews are for links people share, not for search engines. Opening indexing is its own decision.
- **A Share action.** The app has none today. Activities and posts get Share in the page's top bar for every viewer: the system share sheet on Android and iOS, Copy link on desktop and web. It always hands on the page's canonical https link on the AppView's host (`app-links`), so every shared link gets a preview where anyone may see it, and the site's card where not.

Out of scope: previews for sites, clubs and other pages (they get the site's card); hosting the web app in production (the runbook's open item); search-engine indexing; oEmbed or embeddable cards for other sites (a later change if wanted); Bluesky's own `app.bsky.embed.external` cards, which Bluesky builds from these tags.

## Design round

Done (Impeccable shape, 2026-12-20): the image is the web shell's violet sky and ranges, one image for light and dark feeds; figures always metric; Share on every activity and post. The brief is in design.md.

## Capabilities

### New Capabilities
- `feed/link-previews`: which paths get previews, what each preview holds, how it's limited to what a signed-out viewer sees, the preview image, and what unserved links get.
- `ui/share-link`: Share on activities and posts, each platform's way of sharing, and the link it hands on.

### Modified Capabilities
- `feed/signed-out-pages`: the same pages now answer crawlers with their preview tags.
- `ui/deep-links`: a shared link is the page's canonical https link.

## Impact

- **Serving:** the AppView answers the shareable paths on its own host, where shared links already point, and sends browsers on to the web app; the web app's static host needs no edge function.
- **AppView:** a preview route reading the signed-out views, a route-card renderer (the photo-thumbnail image stack), rate limits, the privacy catalogue entry.
- **Web:** `index.html` becomes a template with default tags.
- **Clients:** a Share action on the activity and post pages (Compose and SwiftUI).
- **App behaviour:** shared links show a title, description and image.
