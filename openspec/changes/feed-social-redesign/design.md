# Design

## Context

- **The feed today:**
  - Compose draws the feed (`FeedUi`) as `ActivityCard`s and `PostCard`s (`:app-common-ui`) under day headings (`FeedDays`), with the scope in the title's menu and the type and date chips (`FeedFilterUi`, a SubCircuit) under the bar.
  - iOS draws the same with `FeedPage`, `ActivityCardView`, `PostCardView` and `FeedFilterBar`.
  - An activity card is text first: author header, title, figures, then the mosaic (`MediaMosaicUi`, `CARD_MOSAIC_HEIGHT`) in the middle of the card's padding, the preview (`CardPreviews`: splits, depth or runs), then Like and "3 likes · 1 comment".
  - A post card shows the author, text, its proposal or quote, and like, repost and quote buttons with a counts line.
- **The pages a card opens:**
  - The post page (`PostPageUi`, iOS `PostPage`) is already the post's card followed by the activity page's social card.
  - Quotes (`PostQuotesUi`, `PostQuotesView`) list post cards.
  - Comments (`CommentsUi` in `:app-common-ui` and `feature/comments`, iOS `CommentsView` with `CommentsSection`) list threads as flat rows with the field at the foot.
  - The media gallery (`MediaGalleryUi`, `MediaGalleryView`) is full screen on black with a counter and a menu.
- **What both UIs ask:** `ActivityCardContent` and `PostCardContent` (`:app-common-api`) choose every line, figure and offer both cards show. A layout change mostly moves where each UI places them.
- **Direction:** the locked direction and its contract are in `.impeccable/surfaces/olcott-activitytracker-app-feed-feedui-kt-ad5d07a0.md`: mosaic-led cards in one column at every width. It was chosen over day boards of strips and conversation-first cards. The sketches are `.impeccable/mocks/decision/feed-mapled*.html` (working material, not committed).
- **Earlier groups this builds on:** the activity page's mosaic and social card (activity detail), card rhythm and headings (`ui/card-pages`), and the person row's quiet trailing actions (people).

## Goals / Non-Goals

**Goals:**
- A card that is the activity page in brief: the mosaic or chart first, then who, what, three figures and one quiet action row.
- A compact post card that nests its proposal or quote in an inset tile, with a repost line above it.
- One column at every width, at the readable list width.
- The post page, quotes and Comments drawn in the same card vocabulary.
- One card per platform for every list of activities or posts (feed, profile, import batch, quotes).
- Both UIs drawing the same content and words, chosen in Kotlin.

**Non-Goals:**
- A post composer, new post kinds, or new feed scopes.
- A segment line in a post's proposal tile. The post view carries none; adding one is a lexicon change, left for later.
- New behaviour in the feed filter, quotes or reposts: only their look changes.
- The gallery's behaviour. It keeps its black full-screen pager, counter, zoom and menu. It's checked against the new cards only so that opening it from a mosaic tile lands on that photo.
- Week or day totals in the feed (the strips direction's "This week" pane).

## Decisions

**1. The card opens with its picture.**
- **Head:** the mosaic sits flush to the card's top and sides, clipped by the card's 16dp corner (iOS 12pt continuous), with no inner padding.
- **Its parts:** the activity page's: the route the large tile, two photos stacked, "+N" on the last.
- **Height:** 200dp, and 280dp once the card is at least 480dp wide (a rule of the card's width, which both platforms can ask). That replaces `CARD_MOSAIC_HEIGHT`, so a wide card's picture isn't a thin band.
- **No route or photos:** the card's preview chart (splits or depth) moves up to be the head, on a Surface Container tile with its title and summary at its top. Otherwise the card opens with its author line.
- **The rule lives in Kotlin:** `ActivityCardContent` says which head a card has and whether the preview still shows under the figures. It's a new `head` value (mosaic, chart, none). Both UIs ask it, so they never decide it twice.
- *Alternative:* keep the card text-first and enlarge the map. Rejected: the round chose the picture as the card's first read.

**2. Words and figures follow, in a fixed order.**
- **The order:** author line (avatar 32dp, name, then "start · with" muted, the visibility badge), moderation notice, sport icon and title, dive site, description in two lines, three figures (`AppStat` / `StatBlock`, value over label), the owner's locks, the preview when it isn't the head, then the action row.
- **A warning label** puts its notice above the head: the athlete reads the warning before any picture is revealed. Blur and reveal stay as they are.

**3. One quiet action row.**
- **What it holds:**
  - an activity card: Like and its count, the comment count;
  - a post card: Like, comments, Repost and Quote, each with its count;
  - a trailing ⋯ when `PostCardContent.offersMenu` (Report, Delete).
- **Colour:** amber only on a given like or repost. No filled buttons.
- **The comment count** opens the subject's Comments screen. That needs two new shared events, `ActivityListEvent.OpenComments` and `PostEvent.OpenComments`, handled by the existing sinks (`rememberActivityListEventSink`, the post sink) with the Comments screen both pages already open.
- **The counts line goes:** "3 likes · 1 comment" is replaced by the counts beside their icons. `ActivityCardContent.counts()` and `PostCardContent.counts()` give each count's spoken label ("3 likes") for accessibility instead.

**4. Posts nest what they carry.**
- **No picture:** a post card has no head.
- **The proposal tile:** an inset tonal tile (Surface Container, 12dp corner, 12dp padding). It leads with the place's sport icon (`PostCardContent.placeType`), then the place, the proposed name at title size, the status and totals, and the vote buttons.
- **A quote** nests the quoted post as an inset outlined card with its own author line.
- **A repost** reads "Reposted by …" in a muted line with the repost icon, above the author line, inside the card.

**5. One column at every width.**
- **Where:** the feed, quotes, comments and the post page list in `ReadableList` (720dp) at every width.
- **No grid:** the earlier two-column grid in the mosaic direction was dropped at the lock.
- **Wide windows** keep the navigation shell beside the column. There's no side pane, since the feed only lists, as DESIGN.md's "a page with only a list stays one readable column" says.
- **iOS:** the native lists already cap their width through the list. Their cards follow the same order.

**6. Comments as thread cards.**
- **The layout:** each top-level comment and its replies share one card of rows (Card rows), the replies indented under it and split by hairlines.
- **What stays:** paging, placeholders, More replies and the field at the foot behave as they do today. This only changes how the rows are grouped.
- **iOS:** each thread is a `Section` of the inset grouped list, so the system draws the card.

**7. One card per platform for every list.**
- `ActivityCard` and `PostCard` (`:app-common-ui`), and `ActivityCardView` and `PostCardView` (iOS), stay the only cards.
- The profile, import batch and quotes keep using them, and take the new anatomy with no page-specific code (`ui/card-pages`).
- A page without Like keeps passing it as absent (`onLike = null`, `likeable: false`).

**8. A new capability, `feed/feed-cards`.**
- The code already cites `feed/feed-cards` (`FeedDays`, `ActivityCardContent`, `adaptive-ui.md`), but no spec existed.
- This change writes it: the card anatomy, the day headings and the one column.
- It moves the native card's order in `ui/ios-design-system` and the map tile in `feed/feed-route-map` to match.

## Risks / Trade-offs

- **Text-only posts look thin beside picture-led cards.** The inset proposal tile and its sport icon give posts weight of their own. If they still read as lesser, a later change can bring the segment's line into the post view.
- **Taller cards on a phone:** the head adds about 200dp to activities with a route. That's offset by dropping the separate counts line and the padding around the mosaic.
- **Map images at two heights:** a window crossing Medium draws the route image again at the new tile size. `feed/feed-route-map` caches by route, size and appearance, so each size is drawn once.
- **Screenshot and snapshot churn:** every page with cards changes look (feed, profile, import batch, quotes, post page, comments, card previews). The references are re-recorded in one task each and checked by eye.
- **iOS list rows flush to the card edge:** the head needs zero row insets on its first row. The native card already is a list row in a section of its own, so the head becomes that section's first row, with `listRowInsets` zeroed.

## Open Questions

- Whether a card in a profile's own list (the owner viewing themselves) should drop the author line, since the page already says who. Left as today (shown) unless the build shows it reads as noise.
