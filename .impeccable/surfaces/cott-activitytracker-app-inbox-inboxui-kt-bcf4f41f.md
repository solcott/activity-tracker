---
version: 1
slug: "cott-activitytracker-app-inbox-inboxui-kt-bcf4f41f"
primary_target: "feature/inbox/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/inbox/InboxUi.kt"
related_targets: ["iosApp/iosApp/Screens/InboxView.swift"]
---

# Inbox

Mode: Operate. Audience: an athlete who saw a mark on You, on a phone between rides or at a desk, wanting to know who said what and whether anyone waits for an answer. Job: answer what's asked, read what was said, and open one comment where it was made. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; requests and invites keep their decision cards; nothing the athlete may not read is listed, counted or hinted at; OpenSpec change `inbox-mentions-and-replies`.

## Direction contract

THESIS: one page that asks first and tells second: what waits for an answer is a card with buttons, what was said is a plain row you can read without opening, and a small ink dot is all that says new.

OWN-WORLD: The Trailhead Board: the quiet lilac lead banner, white hairline cards at 16px (iOS: the system's grouped list), a round avatar beside a sentence that starts with a semibold name, the words themselves in ink, the place and time muted under them, violet only on the athlete's own handle inside a mention.

STORY: The athlete sees a dot on You, opens the Inbox from their profile, reads "1 waiting, 3 new", approves Gus, reads that Fay asks about the creek crossing, taps it and is on that comment in the ride's thread.

FIRST VIEWPORT: Phone: the bar, the banner with both numbers, the first decision card, Declined folded, then the first rows of Comments and mentions. With nothing waiting, the rows start right under the banner.

FORM: Chosen Dec 23, 2026 from side-by-side mockups: 1A one page with answers first, 2A who, their words and where, 3A a dot before the name, 4A one row each, 5A waiting and new side by side, 6B a dot on You as well as the profile's row. Seen follows the account. Comments on the athlete's own activities are listed too, which was not my recommendation and widens the change. No seed was rolled: the surface joins an established system, so the options were drawn within it.

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict and DESIGN.md.

## The page

- **Order:** the banner; Follow requests, Activity invites, Club invites, Club reports; Declined, folded; then Comments and mentions. Declined moves above the list because the list has no end.
- **Long sections:** a decision section with more than three cards shows three, then Show all with its count, so the list stays within reach.
- **The bar** drops its "Requests and invites" subtitle, which is no longer the whole of it.
- Each section still loads, pages and fails on its own.

## The banner and the counts

- Numerals at title size, words in body: "1 waiting" and "3 new" side by side, wrapping one under the other in large text. Either is left out at zero; with both at zero, "Nothing waiting". Read aloud as one phrase ("1 waiting, 3 new").
- "New" on the page is what was new as it opened, and stays until the athlete leaves. The profile's number and You's mark drop to what waits as soon as the Inbox has opened and its list has loaded.
- The profile's row reads "Inbox (4)", the two added up. It shows once anything has ever been listed, as well as when it does today.

## A row

- **Sentence:** a 40px avatar, then the semibold name and why it is here: "mentioned you", "replied to you" or "commented". A comment that fits more than one is listed once, by the first of those that is true.
- **Their words:** up to two lines in ink, with mentions coloured as in any preview and none of them a link of its own.
- **Where and when**, muted: "On your Ridge loop · 5 minutes ago", "On Dan's Ridge loop". A post and a club discussion name themselves the same way.
- **New:** the 6px ink dot before the name, the mark an unread club discussion has. A screen reader says "New" first and reads the row as one sentence.
- One row for each comment, never grouped. Newest first, hairlines between, one card.
- The whole row opens the comment. Nothing on it answers, likes or removes.
- The athlete's own comments are never listed.

## Opening one

The Comments page opens scrolled to that comment, its thread open if it is a reply, with the row highlight behind it for a moment and then gone (none of it animated with reduced motion). A screen reader lands on the comment. If it has gone since, the page says so in one muted line and shows the rest.

## Finding out

- **You** carries a small dot at the avatar's top corner while the profile's number is above zero: near-white with a ring of the bar's own dusk, never red, amber or violet. The named desktop and web sidebar shows the number in the chip clubs use; the narrow one shows the dot. Read as "You, 4 in Inbox".
- **iPhone and iPad:** the system's own tab badge, with the number, since that is what the platform gives a tab.
- No bell and no second way in.

## States

- **Nothing yet:** the heading, then "Comments on your activities, replies to you and mentions of you show here." in muted text.
- **Loading, failed, paging:** as every section (ui/content-loading). A failed list leaves the decisions usable and marks nothing as seen.
- **An older sign-in:** one notice at the top asks to sign in again. The decisions work as before. A session that may still ask for the rows lists them and keeps "new" on that device; one that may not shows no section for them, and nothing that reads as a failure.
- **Ranges:** none for most of a week, a handful after a group ride, and hundreds over a season, so it pages.

## Settled with the brief (Dec 23, 2026)

- Comments on the athlete's own posts count as those on their activities do.
- Replies between two other people on the athlete's activity or post are listed as "commented".
- For someone who has never opened it, only the last 30 days are new.

Signature interaction: the tapped row's comment is already lit when its thread appears. Motion grammar: the platform's own push, then the highlight fading; nothing decorative.

Mockup (working material, not committed): `.impeccable/mocks/decision/inbox-mentions-and-replies-options.html`.

## Finish review (Dec 23, 2026)

Verdict: **fix first**, six small fixes, none structural; the list, the counts and the landing match the contract. All six were made:

1. An empty Follow requests was a tall block over the news: now one quiet line.
2. The comments' empty line was centred in full ink on Android, desktop and web: now muted and leading, as on iOS.
3. iOS hairlines started under the avatar's initial: now at the avatar's edge.
4. The new dot sat between the lines of a sentence that wraps: now by its first line, with a large-text picture of the rows on each UI.
5. With everything failed the page blamed follow requests: now "Couldn't load your Inbox".
6. On the web the cards sat 8px inside the page's edge: now on it.

Found in the running iPhone app in the same round: opening a comment far down a long thread showed the top of the list first, and its light went out without fading. Both fixed. Not judged by eye: the desktop sidebar's number chip and dot, and an iPad in a running app (pictures only).
