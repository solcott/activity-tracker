# Proposal

## Why

The AT Protocol guidelines suggest bringing the conversation to your content by publishing it where people already are. Today an athlete can share a Public activity's link (`ui/share-link`), and Bluesky shows its card (`feed/link-previews`), but they have to leave the app, open Bluesky and paste it. `community-lexicon-reuse` decided that athletes may post a Public activity to Bluesky as an `app.bsky.feed.post` with its link card, and that it is built as its own change. This is that change.

## What Changes

- **Post to Bluesky on a Public activity.** The owner of a Public activity gets "Post to Bluesky" beside Share on its page (and in its card's menu). It opens a composer prefilled with the activity's title and the link, which the athlete edits within Bluesky's 300-grapheme limit, with the link card shown as Bluesky will draw it. Posting is always the athlete's choice per activity: nothing is posted automatically.
- **What the post holds.** An `app.bsky.feed.post` in the athlete's repo: their text with a link facet, and an `app.bsky.embed.external` card (the canonical link, the title and description and the card image the signed-out preview serves). Nothing on it goes beyond what the activity's signed-out page shows, so it widens nothing: only Public activities offer it, and the image and wording come from the viewer-less view.
- **Written like our records, but in Bluesky's namespace.** Through the outbox with a client TID key, uploading the card image as a blob first. It is the app's first `app.bsky.*` write, so the athlete permission set gains `repo:app.bsky.feed.post` (create only) and athletes are asked to sign in again the first time they post.
- **After posting.** The page shows "Posted to Bluesky" with a link to the post. If the activity later stops being Public or is deleted, the post stays on Bluesky (it's theirs), its card falls back to the site's card, and the app offers to delete the post.
- **Bluesky replies stay on Bluesky.** The app doesn't show the post's likes or replies in this change.

Out of scope: posting other things (segments, routes, goals, posts), automatic posting of every Public activity, reading Bluesky replies into comments, and posting to other networks.

## Open questions for design

- Where the post's URI is kept so the page knows it was posted: locally per device, in the athlete's `self` space, or a public field on the activity record (public anyway, since the post is).
- Whether to offer a default ("Ask to post to Bluesky when I save a Public activity") or keep it per activity only.
- Whether the composer offers Bluesky's own interaction settings (who can reply, quote) or uses Bluesky's defaults.

## Design round

Yes: the composer (text, counter, card preview), the action's place beside Share, the posted state, and the offer to delete the post. Run the Impeccable round when design and specs are written.

## Capabilities

### New Capabilities
- `feed/bluesky-cross-post`: posting a Public activity to Bluesky, what the post holds, the scope, the posted state and what happens when the activity changes.

### Modified Capabilities
- `ui/share-link`: Post to Bluesky beside Share for the owner of a Public activity.

## Impact

- **Lexicons:** vendor `app.bsky.feed.post`, `app.bsky.embed.external` and the facet richtext they need (`upstream-lexicon-bump`), mirrored in `:core-lexicon-atproto`.
- **Scopes:** `repo:app.bsky.feed.post?action=create` (and delete, for the offer) in the athlete permission set and `AppScopes`.
- **Client:** a `BlueskyPosts` writer through the outbox, the composer screen (Compose and native iOS), the activity page's action and posted state.
- **AppView:** none required: the card comes from the existing preview routes. It never writes the post.
- **Depends on:** `community-lexicon-reuse` (records the decision), `shareable-link-previews` and `oauth-permission-sets` (both done).
- **Privacy:** Public activities only, built from the signed-out view; `privacy-model.md` notes the app's first write outside its own namespace.
