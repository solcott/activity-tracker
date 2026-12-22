# Design

## Context

See proposal.md for why. Today Share is one top-bar action on an activity's page (`ShareLinkAction`, ui/share-link) that hands on the canonical link, and the AppView answers that link with a link preview page (feed/link-previews, `preview/`) whose card tags and image come only from the viewer-less view. The client has never written an `app.bsky.*` record: every athlete write goes through the outbox (`OutboxProcessor`, `:core-data-base`) to our own collections, plus `space.for-my.activity` and `community.lexicon.preference.ai` under separate repo scopes beside the athlete permission set (`AppScopes.ATHLETE_SEPARATE_SCOPES`). Bluesky's lexicons are vendored by file (`lexicons/app/bsky/`, hand-written in `:core-lexicon-atproto`); `richtext.facet` is already there.

The design round (Impeccable shape, 2026-12-21) settled the three open questions: the action sits in Share's menu, the post is remembered on the activity record, and the composer has text and card only.

## Goals / Non-Goals

**Goals:**
- One composer, shared by Compose (Android, desktop, web) and a native iOS sheet, over one presenter.
- A card that can never show more than the signed-out preview.
- A posted state every device of the athlete sees, and a delete offer when the activity stops being Public.

**Non-Goals:**
- Threadgates, postgates, language pickers, mentions or hashtag facets.
- Any AppView indexing of `app.bsky.feed.post`, or of the new field beyond what the activity record already carries.
- Reading the post's engagement back.

## Decisions

**D1. Share becomes a menu for the owner of a Public activity only.** `ActivityDetailPage` gains `blueskyPost: BlueskyPostOffer?` (null for everyone else): `Offer` or `Posted(uri, webUrl)`, or `Pending` while the outbox holds the write. `ShareLinkAction` takes it and draws Share as an `AppMenu` with the platform's share row first and the Bluesky row second (iOS: a `Menu` on the bar button, its first row `ShareLink`). Non-owners keep the single action, so ui/share-link's existing scenarios hold unchanged. *Alternatives:* a row in the owner's ⋯ menu (easy to miss) or a card on the page (adds weight to every Public activity). Activity cards get no entry point: they have no menu on any platform, and adding one to every card for a row the activity's page already offers isn't worth it (decided 2026-12-22).

**D2. The composer is a sheet sub-screen.** `BlueskyComposeScreen(activity, title)`, a `SubScreen` in `feature/detail` (`-api`, `-presenter`, `-ui`) that the activity page holds while it is open, as Report is held: `AppBottomSheet` with `AppSheetHeader` (Cancel, Post) on Android, desktop and web, and `BlueskyComposeSheet` natively through `subScreenSheet`. The presenter owns the text as a `TextFieldState`, seeded "title\n\nlink"; counts graphemes (`graphemeCount`, the count Bluesky uses), published as `graphemes` so a native field's typing makes a new state; `canPost` is a state getter both UIs read. As a sub-screen it has no link and no `AppLinkRoutes` entry: a composer never opens from a URL.

**D3. The card is read from the AppView's preview page.** The client GETs the canonical link with `Accept: text/html` and reads `og:title`, `og:description` and `og:image` from the head (a small tag reader over the AppView's own fixed markup, `PreviewPage`), then fetches the image. This is what Bluesky's own card fetcher does, and it ties the card to feed/link-previews' guarantee: whatever that page shows a signed-out viewer, and nothing more. A preview that fails or answers the site's card leaves the image out. *Alternative:* build the card on the client from the activity view: duplicates `PreviewTexts`, and the owner's view holds more than the signed-out one, which is exactly the widening to avoid. The web app reads the same page cross-origin, so the preview paths must answer CORS like the XRPC routes (checked in `CrossOriginTest`).

**D4. The post is an outbox operation of its own.** `BlueskyPostOperation` (kind `bluesky-post`, contributed into the outbox's map) holds the text, facet ranges, card texts and the image bytes' cache key; when drained it uploads the image (`uploadBlob`), then `createRecord`s `app.bsky.feed.post` at its client TID rkey (a PDS wants the update permission for `putRecord`, which D6 doesn't ask for), then updates the activity record's `blueskyPost` through the usual activity write. Each step is idempotent (the post is read by its rkey first and created only when missing; the activity update re-reads the record), so a retry after a crash repeats safely. The facet's byte offsets are UTF-8 indices into the final text, computed where the post is built (`BlueskyPosts`, `:core-data-activity`), not in the UI. A second operation, `bluesky-post-delete`, deletes the post record and clears the field.

**D5. The activity record names its post.** `feed.activity` gains optional `blueskyPost: com.atproto.repo.strongRef`, documented as the athlete's own `app.bsky.feed.post` (public: the post itself is). The feed namespace is generated, so the JSON change regenerates the model; every edit path keeps the field (`ActivityLayout` treats it as core, carried at the activity's tier). The AppView keeps it in the stored record and serves it in `activityView.record` only to viewers who may see the activity, as every record field; it indexes no column for it. The client ignores a ref whose DID isn't the activity's author. *Alternatives:* the athlete's `self` space (private, but nothing private needs hiding) or device storage (lost across devices).

**D6. Scopes.** `ATHLETE_SEPARATE_SCOPES` gains `repo:app.bsky.feed.post?action=create&action=delete` (a permission set can only name our own namespace). `AuthCoordinator`'s grant check already sends sessions missing a scope to sign in again; the composer shows that notice (`SignInAgain`) in place of Post and keeps its text in the retained presenter state.

**D7. The delete offer.** Edit's visibility change from Public, and Delete, ask "Also delete the Bluesky post?" (Keep is the default button) only when the record names a post. A posted, non-Public activity shows its owner an `AppNotice` (secondary container, never the error colour) "Still posted to Bluesky" with Delete post and Open. Delete goes through the outbox (D4).

**D8. Vendored lexicons.** `app.bsky.feed.post`, `app.bsky.embed.external` and `app.bsky.embed.defs` are vendored with `updateUpstream` (source `bsky`) and hand-written in `:core-lexicon-atproto` (`BlueskyPostRecord`, `ExternalEmbed`), with the post's other embed union members and `com.atproto.label.defs#selfLabels` as open-union `Unknown`s, declared in its `lexicon-overrides.json`; unresolvable refs the lint rejects go in the manifest's `lintExclusions` with the reason.

## Risks / Trade-offs

- [The preview page's markup changes and the tag reader misses a field] → the reader is tested against `PreviewPage`'s own output in an AppView test, and a missing field degrades to a card without it.
- [An image too large for Bluesky's blob limit (1 MB for an external thumb)] → the preview image is a fixed-size PNG well under it; the operation drops the thumb rather than fail if a future image exceeds it.
- [Athletes post, then narrow, and the post keeps the old card in Bluesky's cache] → Bluesky's card is the post's embed, written once; only the link's target changes. The delete offer is the remedy, and the composer note says the post is theirs.
- [First post asks every existing athlete to sign in again] → asked only when they first press Post, never at launch.

## Migration Plan

Lexicon field and scope ship with the client; older clients ignore the unknown field and keep it when rewriting the record (`AtJson` keeps unknown fields on generated records with `keepUnknownFields`; check `feed.activity` has it, else add it in the same change so an older client's edit doesn't drop the ref). No AppView migration. Rollback is dropping the menu row; posts already written stay the athlete's.
