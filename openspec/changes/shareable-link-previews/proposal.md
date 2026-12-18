# Proposal

## Why

The guidelines ask that content shared out of an app reads well wherever it lands: a link posted to Bluesky, a chat or an email should show what it points to. Our web app is a wasm single-page app whose one `index.html` has no Open Graph or Twitter card tags (and carries `robots: noindex`), and link-preview crawlers don't run wasm. So a shared activity, post, profile or segment link shows only the bare URL or the site's name, even though `feed/signed-out-pages` already serves exactly those pages to anyone who isn't signed in.

## What Changes

- **Previews for the pages anyone may see.** A request for a shareable path (an activity `/profile/{did}/activity/{rkey}`, a post, a profile, a segment, a site, a club's public page) gets the web app's HTML with `og:title`, `og:description`, `og:image`, `og:url`, `twitter:card` and the canonical URL filled in for that page. Browsers then boot the app as today; crawlers read the tags.
- **Only what a signed-out viewer sees.** The preview is built from the AppView's answer to a viewer who isn't signed in, so it shows nothing more than the signed-out page: no non-public activity, no opted-out athlete (`profile/signed-out-visibility`), no taken-down or blocked content, and no hidden start or end of a route. Anything not served gets the generic site preview, with nothing hinting it exists.
- **A preview image.** An activity's preview image is its first public photo, or else a rendered card of its route (privacy zones and hidden ends removed) with the sport, distance and time; profiles use the avatar, segments their route. Images are rendered on the AppView, sized for link cards, and cached no longer than the page's own visibility allows.
- **Indexing stays off.** `noindex` stays for now: previews are for links people share, not for search engines. Opening indexing is its own decision.
- **The share sheet uses the same URLs.** The app's Share action already copies the web URL (`app-links`); it keeps doing so, so every shared link gets a preview.

Out of scope: hosting the web app in production (the runbook's open item); search-engine indexing; oEmbed or embeddable cards for other sites (a later change if wanted); Bluesky's own `app.bsky.embed.external` cards, which Bluesky builds from these tags.

## Design round

Yes: the generated route card image (layout, type, colours, light and dark), and the title and description wording per page kind. Run the Impeccable round when design and specs are written.

## Capabilities

### New Capabilities
- `feed/link-previews`: which paths get previews, what each preview holds, how it's limited to what a signed-out viewer sees, the preview image, and what unserved links get.

### Modified Capabilities
- `feed/signed-out-pages`: the same pages now answer crawlers with their preview tags.
- `ui/deep-links`: shared links carry canonical URLs.

## Impact

- **Serving:** the web app's HTML must be served per path, by the AppView or by whatever hosts the web app (an edge function if it's a static host); design decides, and it ties into the production web hosting item in `docs/runbooks/appview-production.md`.
- **AppView:** a preview route reading the signed-out views, a route-card renderer (the photo-thumbnail image stack), rate limits, the privacy catalogue entry.
- **Web:** `index.html` becomes a template with default tags.
- **App behaviour:** shared links show a title, description and image.
