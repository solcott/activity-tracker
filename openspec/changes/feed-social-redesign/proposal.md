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
- `feed/feed-cards`: the feed card's anatomy (the picture first, then who, what, three figures and one action row), the post card's, the day headings and the one-column feed. The code already names this capability; until now it had no spec.

### Modified Capabilities
- `feed/posts`: the post card's actions.
- `feed/post-page`: the post page as a page of cards.
- `feed/comments`: the Comments screen draws each thread as a card.
- `feed/feed-route-map`: the map is the large tile of the mosaic that heads the card.
- `ui/ios-design-system`: the native activity card's order.
- `ui/card-pages`: every list of activities draws the feed card.

`feed/feed-filter`, `feed/quote-posts` and `feed/reposts` keep their behaviour. Their screens are restyled under `feed/feed-cards` and `ui/card-pages`.

## Impact

`app/common/ui` (activity card), `feature/feed`, `feature/feedfilter`, `feature/post`, `feature/comments`, `feature/media` UIs, the matching iOS screens, fixtures, screenshots and snapshots.
