---
version: 1
slug: "olcott-activitytracker-app-feed-feedui-kt-ad5d07a0"
primary_target: "feature/feed/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/feed/FeedUi.kt"
related_targets: ["app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/ActivityCard.kt","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/posts/PostCard.kt","feature/post/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/post/PostPageUi.kt","feature/comments/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/comments/CommentsUi.kt","iosApp/iosApp/Screens/FeedPage.swift","iosApp/iosApp/Screens/ActivityCardView.swift","iosApp/iosApp/Screens/PostCardView.swift","iosApp/iosApp/Screens/PostPage.swift","iosApp/iosApp/Screens/CommentsView.swift"]
---

# Feed and social

Mode: Operate. Audience: an athlete catching up on what the people they follow did, and answering it (a like, a comment, a vote on a name), mostly on a phone between sessions, sometimes on a wide screen. Job: see at a glance where each person went and what it looked like, read the few figures that matter, react, and open the activity, post, comments or photos for more. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; every rule of `feed/posts`, `feed/quote-posts`, `feed/reposts`, `feed/comments`, `feed/post-page`, `feed/feed-filter` and `feed/feed-route-map` stays (what a viewer may see, live proposals, moderation); no lexicon change; OpenSpec change `feed-social-redesign`.

## Direction contract

THESIS: A feed card is the activity page in brief: it opens with the same picture the page opens with (the mosaic of route and photos, or the sport's chart when there is neither) and the words, three figures and one quiet action row follow; it refuses the category's text-first card with a map stuck in the middle and the wall of buttons under every item.

OWN-WORLD: The Trailhead Board: plain grey ground, white hairline cards at 16px, the mosaic flush to the card's top and sides (map the big tile, photos stacked, "+N"), a violet route line with green and red ends, value-over-label figures, amber only on a given like or repost, posts as compact cards whose proposal or quote sits in an inset tonal tile, day headings outside the cards.

STORY: The athlete opens Feed, sees Alice's ride as its map and photos, reads 42.6 km, 1:38:20, 410 m, likes it; reads Bob's post proposing "Wiggly Woods" and votes; opens the post, reads its social card and two comments, opens the Comments screen and replies; taps a photo on a card and swipes the gallery.

FIRST VIEWPORT: Phone: bar "Following" with its scope menu and Add; the type and date chips; "Today" heading; Alice's card headed by a 200dp mosaic flush to its edges, then avatar, name and "Today at 7:12 AM · with Carol", the sport icon and title, three figures, and Like with its count, Comment with its count, ⋯ trailing; Bob's compact post card below with the proposal tile. Wide: the same cards in one centred column at the list width (720dp), never two columns, with the mosaic taller; the navigation shell beside it.

FORM: Mosaic-led cards, position 6 on the ordered list of 7, dealt card 3 of 3 (Day boards of strips led the roll; Conversation first was the second), steered 2026-12-02: one column at every width instead of a two-column grid when wide. seed:5f2d085ec28e9ded

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: tapping a card's mosaic tile opens what it shows (the map opens the activity, a photo the gallery at that photo); the card's picture and the page's are the same mosaic, so opening an activity continues the picture. Motion grammar: the platform's own navigation and list changes; nothing decorative.

Mockups (working material, not committed): `.impeccable/mocks/decision/feed-mapled.html`, `feed-mapled-open.html`, `feed-mapled-wide-one.html` (the steered wide window), `feed-compare.html`.

Adaptations decided at the lock:
- The sketch's segment thumbnail in a post's proposal tile is left out: the post view carries no segment line, and adding one is a lexicon change outside this change. The tile leads with the place's sport icon instead.
- The post page keeps its order (post card, social card); the sketch's Quotes section under it is not added, since the quote count already opens the quotes.
