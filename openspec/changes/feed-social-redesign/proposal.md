# Proposal

## Why

The feed is the most-seen screen, and it hasn't been redesigned. Its activity and post cards got only the value-over-label stat fix, and the pages a card opens into (a post, its quotes, comments, photos) still use stock layouts that don't match the redesigned activity page and profile.

## What Changes

- Redesign these screens on Compose and SwiftUI, in the direction chosen in this change's impeccable decision round:
  - Feed (`FeedScreen`, iOS `FeedPage`), with the activity card (`ActivityCard`, iOS `ActivityCardView`) and post card (iOS `PostCardView`).
  - Feed filter (`FeedFilterScreen`, iOS `FeedFilterBar`).
  - Post page and quotes (`PostPageScreen`, `PostQuotesScreen`, iOS `PostPage`, `QuoteSheet`).
  - Comments (`CommentsScreen`, iOS `CommentsView`, `CommentsSection`).
  - Media gallery (`MediaGalleryScreen`, iOS `MediaGalleryView`, `GalleryChrome`).
- Set the feed card as a pattern in DESIGN.md, since profile, places and people lists reuse it.

## Capabilities

### New Capabilities
- None expected. The round decides whether the feed card needs its own capability.

### Modified Capabilities
- `feed/feed-filter`, `feed/post-page`, `feed/posts`, `feed/quote-posts`, `feed/comments`, `feed/reposts`, `feed/feed-route-map`: the presentation each one specifies.
- `ui/card-pages`: if the card's anatomy becomes a shared rule.

## Impact

`app/common/ui` (activity card), `feature/feed`, `feature/feedfilter`, `feature/post`, `feature/comments`, `feature/media` UIs, the matching iOS screens, fixtures, screenshots and snapshots.
