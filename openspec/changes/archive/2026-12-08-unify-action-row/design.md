# Design

## Context

See proposal.md for why. Today:

- **Compose.** `CardActionRow` / `CardAction` (`:app-common-ui`, `app/ui/CardActions.kt`) draw the feed cards' row: one tint for icon and count (amber when `given`, else `onSurfaceVariant`), merged semantics with role Button and `selected`. `CardCount(value, spoken)` lives in `ActivityCardContent.kt`. The pages draw counts with `SocialCountsRow` / `SocialCount` (`interactions/SocialCounts.kt`), violet and tappable; `CommentCount` is always violet. `LikeButton`'s compact form draws a comment's like; its full form is unused.
- **iOS.** `CardActionRow` / `CardAction` (`Screens/CardActions.swift`), `likeTint` (`Design/LikeButton.swift`) and `SocialCount` (`Screens/SocialCounts.swift`, violet in a Button) mirror the same split.
- **Surfaces:**
  - activity card;
  - post card (and the post page's card, which passes `showCounts = false`);
  - the post page's counts row (`PostPageUi`, `PostPage.swift`), in the order Like, Repost, Quote, Comment;
  - the activity page's social card (`ActivityDetailUi`, `ActivityPage.swift`), whose Like has no selected state on Compose;
  - comments (`CommentsUi`, `CommentsSection.swift`), with violet Reply text first;
  - club threads (`ClubThreadUi`, `ClubThreadPageView.swift`);
  - inert cards on the dive site and moderation pages, where iOS keeps a tappable comment button that does nothing.

## Goals / Non-Goals

**Goals:**
- One action-row component per platform that every surface draws through, so order, colour, zero counts and labels cannot drift again.
- Pages and cards look the same; a page differs only in that its counts are separate tap targets.

**Non-Goals:**
- No change to what is liked, reposted or quoted, where it's stored, or what lists open: presenters and events stay as they are, apart from removing state the pages no longer need.
- No new actions (no share, no bookmark).
- The likers and reposters lists keep their current look.

## Decisions

**1. Grow `CardAction` rather than add a second component.** `CardAction` gains an optional `countTap` (Compose) / `countTap` (Swift). When set, the icon and the count become two targets side by side, each with its own semantics: the icon labelled "Like, 3 likes" and marked selected once given, the count read as "3 likes" with "Show likes" as what a tap does. When unset, the whole action is one target, as now.
*Alternative:* keep `SocialCount` and restyle it. Rejected: it would keep two components with the same job, and the order would stay each caller's to get right.

**2. The row takes its actions as a fixed set, not a list.** `CardActionRow` takes nullable slots (`like`, `comment`, `repost`, `quote`, `menu`) and lays them out in that order. A surface passes what it offers and cannot reorder.
*Alternative:* a list of actions in caller order. Rejected: that's how the post page ended up in a different order.

**3. `CardCount` hides zero itself.** A `CardCount` of zero draws nothing beside the icon, and its spoken label drops the number. Callers stop special-casing zero; comments' own zero rule goes.

**4. One tint function.** The amber/ink-muted choice lives in one place per platform (`actionTint(given)`), used for icon and count together. `SocialCount`'s `countColor`, `CommentCount`'s violet and iOS `SocialCount`'s violet are deleted.

**5. Reply is an action, not text.** A comment's row is `CardActionRow(like = …, reply = …, menu = …)`, where `reply` is an icon plus the word "Reply" in ink muted. It reuses the comment slot's position, so the order rule holds. `LikeButton`'s compact form goes; its unused full form goes with it.

**6. Pages draw the row at the head of the social card.** Both subject pages open their social card with the subject's `CardActionRow`, with counts and `onCountClick` set; the post page's card draws no action row (its ⋯ moves to the end of the social card's row). The activity page and post page then share the social card's layout.
*Alternative:* put the row on the post's card. Rejected: the activity page has no such card, and the two pages would differ again.

**7. Inert cards pass no actions.** `ActivityCard` takes its actions as nullable; the dive site, moderation and import previews pass none, and the row is not drawn. On iOS this removes the dead comment button.

**8. Strings.** The labels become formatted strings with plurals: `action_like` ("Like"), `action_like_state` ("%1$s, %2$d, liked"), and "%d likes, show who liked" style list labels per action. Dead strings (`detail_like`, `detail_liked`, `comment_like`/`unlike`, `club_thread_like`/`unlike`, `post_show_*`, `detail_show_likes`/`hide`, …) are removed once unused, and the iOS String Catalog is regenerated.

## Risks / Trade-offs

- [Split targets are small on a phone] → each target keeps the 48dp / 44pt minimum by extending its touch area, not its visual size; a UI test checks the bounds.
- [Hiding zero makes rows shift width as counts appear] → the row is left-aligned with fixed gaps, so an appearing number pushes only what follows, as on the feed today.
- [Many screenshot references and snapshots change] → refresh them per surface in the same task as the surface, so each diff is reviewable.
- [The post page's ⋯ moves from the post's card to the social card] → the menu's contents don't change; a UI test opens it from its new place.
