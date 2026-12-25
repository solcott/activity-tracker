---
version: 1
slug: "vitytracker-app-club-clubdiscussionsui-kt-fb5a5604"
primary_target: "feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/ClubDiscussionsUi.kt"
related_targets: ["feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/ClubThreadUi.kt","feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/ClubUi.kt","feature/club/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/club/CreateClubUi.kt","iosApp/iosApp/Screens/ClubDiscussions.swift","iosApp/iosApp/Screens/ClubThreadPageView.swift","iosApp/iosApp/Screens/ClubPage.swift","iosApp/iosApp/Screens/CreateClubView.swift"]
---

# Mentions in clubs

Mode: Operate. Audience: a club member calling on someone they ride with but may not follow, and a manager writing what the club says about itself. Job: reach the right member in a thread, and be found by those named. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; the list, its rows and the colours are the comments brief's (`itytracker-app-interactions-commentsui-kt-fbb439f1.md`), where it opens and how cut text looks are the longer texts' (`ivitytracker-app-ui-activityformfields-kt-dfb29e1d.md`), and neither is redrawn here; the club page, thread sheet and settings keep their layouts; OpenSpec change `mentions-in-clubs`.

## Direction contract

THESIS: inside a club the list knows the club: its members come first and can always be named, anyone else is told apart by why they can't, and nothing ever tells what a member chose to keep to themselves.

OWN-WORLD: The Trailhead Board: the comments' list card at 16px over the New thread sheet, round pictures for people and the square one for the club, a member's role as the muted line, violet semibold only on a mention, one muted line under the club's description.

STORY: Alice starts "Saturday dawn patrol?", types @ and sees who runs the club, types "da" and picks Dana, a member they don't follow; Dan, who isn't in the club, is dimmed under Dana. Dana's Inbox says who mentioned them, in which thread and which club, and opens it.

FIRST VIEWPORT: Phone, keyboard up: the sheet's bar with Post, the title, the text with the line being typed, the list card 8px above the keyboard, the keyboard.

FORM: Chosen Dec 23, 2026 from side-by-side mockups, all as recommended: 1A people outside the club listed and dimmed with why, 2A who runs the club right after @ in a new thread, 3A one line under the description, 4A thread and club in the Inbox, 5A coloured and not links in the list of threads. A club's description may mention its members and accounts that let everyone mention them. No seed was rolled: the surface joins an established system, so the options were drawn within it.

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict and DESIGN.md.

## The list in a thread and its replies

- **Order:** members, then at most two people outside the club, dimmed, "Not in Lone Peak Riders", then places. A member's line is their handle and "Member", or their role.
- **Members can always be named** here, whatever they chose in Settings. Someone in a block with the writer is never listed.
- **Right after @ in a new thread:** the club's owners, admins and moderators, by role, each with it, without the writer. With nobody else running the club, no list until the first letter.
- **Right after @ in a reply:** the thread's author ("Started this") and those who replied ("Replied"), as in comments.
- The "won't see this" line never shows in a club, since only members can be picked.

## The club's description

- **In Create club and Edit club:** the list offers members, then accounts that let everyone mention them, then places. In Create club there are no members yet.
- **One line under the field**, once a person is mentioned and unless the club is Private: "Anyone can read this, including the names of people you mention." It follows the club's visibility as it changes, is ink muted, and never blocks Save.
- **It never depends on the person.** Whether a member lets outsiders see them in the club is their private choice, so the line, the list and the row's words are the same whatever they chose.
- **On the club page** the description shows whole, so mentions are links. To someone outside the club, a member who isn't shown to them is plain text, the same as a name only typed. An account that lets everyone mention it is a link to everyone.

## In the list of threads

The one line of text: semibold violet and no link, and the row stays one target. A mention the cut runs through is plain. A thread's title never holds mentions.

## In the Inbox

- **In a thread:** "Bob mentioned you", the words, then "In Saturday dawn patrol? · Lone Peak Riders · 1 hour ago"; in a reply "On Saturday dawn patrol? · …". When it's too long the title is cut first, never the club's name or the time. Replies in club discussions name the club the same way.
- **In the description:** the club's square picture, "Lone Peak Riders mentioned you", the words around the name, "In the club's description · 3 hours ago". It opens the club's About. The manager who wrote it is never named.
- Gone once the athlete may no longer read it, as when they leave the club.

## States

- **Someone leaves the club:** their own choice of who can mention them decides again, for mentions already written too.
- **Large text and narrow windows:** the club's name wraps under the title rather than being cut.
- **Discussions off or a club from another app:** the description's mentions still work; there are no threads to hold any.
- **Ranges:** clubs of 2 to several thousand members, so members are searched and never loaded whole.

Signature interaction: the same as in every form, the list rising over the sheet and leaving with the pick. Motion grammar: the platform's own menu appearance; nothing decorative.

Mockup (working material, not committed): `.impeccable/mocks/decision/mentions-in-clubs-options.html`.

## Finish review

2026-12-24, Android captures and iOS snapshots, light and dark: fix, then fixed. The list, the line under the description and the Inbox rows held against the chosen options. Fixed after the review: on iOS an Inbox row's time was cut at large text, so the thread's title now has a line of its own, cut there, and the club's name and the time wrap whole below it; the line under the description stays unsaid while the club's visibility couldn't be read, so a Private club is never told anyone can read it. Left open, with why: the reply list's dividers run to the card's edge and the words around a mention are cut at large text, as in every other list and row (shared pieces, for a change of their own). Not in any image, tried live on an iPhone instead: the list right after @ in a reply, places in a club's list, Edit profile's list on its side.
