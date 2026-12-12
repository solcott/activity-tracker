# Proposal

## Why

When an athlete sends a friend their ride, the friend opens the link in a browser and, without an account, meets sign-in. `web-signed-out-site` says what's waiting there, but the friend still can't see it. The AppView already serves a viewer who isn't signed in the Public tier alone (`visibleTo(null)`), so the server side of the privacy rule exists. What's missing is the page, and a way for athletes who don't want to be seen by people who aren't signed in to say so.

## What Changes

- **Shared activities and posts open signed out on the web.** A link to a Public activity or a post shows its page in the signed-out frame (header with Sign in and Create an account, the sky, the footer): the route with its hidden ends kept, the figures, the Public details and photos, and the counts. Like, comment and every link to another page (the author, a club, a place) lead to sign-in, and the shared page opens again once signed in.
- **Only what anyone may see.** An activity that isn't Public, a detail category above Public, a taken-down record or an account that isn't served shows sign-in with the shared-link notice instead, as if signed-out viewing didn't exist.
- **Athletes can opt out.** A switch in Privacy settings, "Show my public activities to people who aren't signed in", on by default, kept as a field on the athlete's app profile record (public, and saying nothing private). The AppView also honours Bluesky's `!no-unauthenticated` self-label on the athlete's Bluesky profile, which athletes set in Bluesky's own settings. An opted-out athlete's activities and posts show sign-in.
- **Kept out of search engines.** Signed-out pages say `noindex`. No link-preview cards in this change.
- **Rate limited.** The AppView limits queries without a viewer per IP.
- **Web only.** Android, desktop and iOS keep opening sign-in with the shared-link notice.

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/web-shared-pages-signed-out-*.html`; they're working material and aren't committed.

- **Surfaces:** a shared activity and a shared post signed out on the web, wide and narrow; the sign-in prompt from Like or Comment; an opted-out or non-Public link; the Privacy settings switch.
- **Builds on** `web-signed-out-site` (the signed-out frame and the shared-link notice), the activity page's layout (`feed/activity-page-layout`) and the post page.
- **Recorded:** the direction goes into the web shell's surface brief, and the change's row in `.impeccable/redesign-status.md`.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it, its verdict recorded in the brief, and DESIGN.md's "Web shell" updated.

## Capabilities

### New Capabilities
- `feed/signed-out-pages`: which shared pages open without signing in, what they show, and when they fall back to sign-in.
- `profile/signed-out-visibility`: the athlete's opt-out and Bluesky's `!no-unauthenticated` label.

### Modified Capabilities
- `ui/web-shell`: the signed-out frame around a shared page, and `noindex`.
- `ui/deep-links`: a link to an activity or post opens signed out on the web instead of waiting for sign-in.
- `feed/detail-visibility`: a viewer who isn't signed in sees only Public detail categories (to confirm against the spec when it's written).

## Impact

- **Client:** a read path in `AppScope` with no session: an anonymous XRPC client and lean read-only presenters for the activity and post pages, which can't reuse the session's repositories (Room, outbox). Web only, in the signed-out frame.
- **AppView:** anonymous query routes for an activity and a post (no service-auth token), the opt-out field and the Bluesky label in `visibleTo(null)`, per-IP rate limits for queries without a viewer, and indexing `app.bsky.actor.profile`'s self-labels (a new Jetstream collection).
- **Lexicons:** the opt-out field on the app's profile record, through the `lexicon-change` skill.
- **Privacy:** `privacy-model.md` gains what a viewer who isn't signed in gets, per feature.
- **Depends on** `web-signed-out-site`.
- **Open questions:**
  1. What the page shows: comments, the like count, who joined the activity.
  2. Rate limits: the numbers, and whether the web app's own host is exempt.
  3. The switch's wording and its place in Privacy settings.
