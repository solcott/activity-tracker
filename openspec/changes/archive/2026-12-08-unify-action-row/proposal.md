# Proposal

## Why

DESIGN.md's Feed card defines "one quiet action row": each action an icon with its count, amber only on a given like or repost, and a trailing ⋯. The feed cards use the shared `CardActions`. The other places likes appear draw their own: the activity page, the post page, comments, club threads and the dive site page. The 2026-12-08 UI critique found that they have drifted:

- **Colour:** a like count is violet on the activity page and the post page, amber and filled on comments, and neutral on feed cards. Violet breaks the Amber Is Kudos rule and reads as a link.
- **Order:** one page uses two orders. On the post page, the post reads like, comment, repost, quote; its replies card reads like, repost, quote, comment. Quotes reads like, comment, repost, quote.
- **Zero counts:** feed and quote cards print "0", while the post page's first card prints no counts.
- **Labels:** the icons are icon-only, with uneven accessibility labels.

This is the most-tapped control in the social half of the app, so muscle memory should carry from one screen to the next.

## What Changes

**One shared action row per platform** (Compose in `:app-common-ui`, iOS in `Design/`), which every surface that shows social actions uses:
- **Fixed order:** Like, Comment, Repost, Quote, then the trailing ⋯. A surface leaves out actions it doesn't offer, but never reorders them.
- **Colour:** amber only for the viewer's given like or repost. Everything else, counts included, is in ink muted. Never violet.
- **Zero counts:** hidden everywhere: an action with nothing yet shows its icon alone.
- **Pages:** one row, split taps. The icon acts and the count opens its list, so the pages' separate violet counts row goes.
- **Accessibility:** each action's label carries its name, count and state ("Like, 3 likes", selected once given).

**Surfaces moved onto it:**
- The activity page's social card.
- The post page (the post and its replies).
- Quotes.
- Comments and replies (a comment's like and Reply).
- Club threads and their replies.
- The dive site page's dives.
- Any other like found in the audit.

**Docs:** DESIGN.md's Feed card rule moves into its own "Action row" component section that the others point to.

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `feed/feed-cards`: the action row's order, colour and count rules, now shared.
- `feed/post-page`: the post's and replies' actions.
- `feed/comments`: the page's social card opens with the action row; a comment's row reads Like, Reply, ⋯.
- `feed/comment-likes`: a comment's like in the shared row.
- `clubs/club-discussions`: a thread's and replies' actions.

## Impact

- **Compose:** `CardActions`, `LikeButton`, `ActivityDetailUi`, `PostPageUi`, `CommentsUi`, `ClubThreadUi`, `DiveSiteUi` and the post quotes UI.
- **iOS:** the matching views.
- **Also:** DESIGN.md, fixtures, screenshot references and snapshots.

Behaviour is unchanged apart from order, colour and labels. This is the second change in the critique's "patterns first" plan and is independent of `adopt-save-bar`.
