---
version: 1
slug: "itytracker-app-interactions-commentsui-kt-fbb439f1"
primary_target: "app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/interactions/CommentsUi.kt"
related_targets: ["feature/comments/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/comments/CommentsUi.kt","iosApp/iosApp/Screens/CommentsView.swift","iosApp/iosApp/Screens/CommentsSection.swift"]
---

# Comments and mentions

Mode: Operate. Audience: an athlete commenting on a ride, run or post, mostly one-handed on a phone with the keyboard up. Job: name a person or a place in a sentence without leaving the field, and open one from someone else's sentence. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; the thread's cards, rows and composer keep their current form; a mention never lets anyone see more; OpenSpec change `mentions-in-comments`.

## Direction contract

THESIS: @ opens one short list right above the field, people first and then places, told apart by what they already look like (a round picture, a trail sign or badge) and never by headings or tabs; what's picked becomes ordinary words in the sentence that happen to open something.

OWN-WORLD: The Trailhead Board: a white hairline card at 16px (iOS: the system's grouped card and field), 36px avatars with a semibold name over the muted handle, the place rows' own swatches with a muted line of what it is, violet only on the mention itself, the field's focus and the cursor.

STORY: The athlete types "Nice, did you take @", sees the ride's athlete, the people commenting and the trails it covered, types "wi", taps Wiggly Woods and carries on; a reader taps it and is on the trail's page.

FIRST VIEWPORT: Phone, keyboard up: the bar, the first comment still readable, the list card (four and a half rows; about five on iPhone) floating over the thread 8px above the composer, the composer, the keyboard. The field never moves when the list opens or closes.

FORM: Chosen Dec 23, 2026 from side-by-side mockups, option A of each: 1A one list, 2A this conversation and this ride, 3A listed and dimmed with why, 4A allowed with a line above the field, 5A handle for people and plain name for places, 7A the setting opens in place. Sections 1 to 5 and 7 of the mockup were the choices; 6 (desktop, web, iPhone) follows them. No seed was rolled: the surface joins an established system, so the options were drawn within it.

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict and DESIGN.md.

## The list

- **Order:** people who can be mentioned, then at most two people who can't, then places. No headings, no chips.
- **Right after @:** the activity's or post's athlete, the people commenting, then the trails and segments the activity covered, only as far as the viewer may see them. Each says why in its muted line ("Rode this" in the sport's own words, "Commented", "On this ride"). A place found by name says how far it is from the activity instead ("1.2 mi from this ride"), when the viewer is shown where that was. Nobody who can't be mentioned shows here. With nothing to suggest, no list.
- **Can't be mentioned:** the avatar and name dimmed, the reason in full-strength muted text ("Only mutuals can mention Dan Reyes": the whole display name, since the app keeps no first name), not selectable. Someone who blocks the viewer, or whom the viewer blocks, is never listed.
- **Loading:** earlier results stay while new ones load, as at sign-in. No match closes the list.
- **Desktop and web:** opens upward too, since the field is at the foot, as wide as the field. The first row starts highlighted; Up and Down move the highlight, Enter or Tab picks, Escape closes and leaves the text. Enter sends only while the list is closed.
- **iOS:** hairlines between rows; the system's field and send button stay.

## Someone who can't see the comment

One muted line above the field, an eye-off icon first: "Dana won't see this. Only Carol's followers can." It never blocks Send and is ink muted, not a warning colour (The Notice Is Ink Rule). It is worked out only from the audience and the follows, never from a block, and never shows where the audience is Public. It shares the row above the field with "Replying to…", under it.

## A mention in text

- A person reads as `@handle`, a place as its name without @. Both semibold in the primary colour, light and dark, in the thread, the two-line preview and, on Android, desktop and web, the field while composing. On iOS a mention takes its colour once sent.
- One that isn't allowed, is blocked or is gone is the surrounding text's own style, with nothing to say it was a mention.
- Tapping it opens the page; tapping the rest of the comment does what it does today. The inline link highlight applies on hover and press.
- In the two-line preview the whole row still opens Comments, so a mention there is coloured text and not a link of its own.
- **Screen readers:** the comment reads as one passage, each mention a link within it by its written words; on iOS and Android the links are also reachable as the system's links actions. The list announces how many suggestions there are when it opens, and each row reads as one phrase ("Wiggly Woods, trail, on this ride"); a dimmed row reads its reason and that it is unavailable.

## The setting

"Who can mention you", in Settings under Privacy & sharing after "Show to people who aren't signed in", a strip that opens in place (Choices in a strip): its summary names the choice; open, one line ("A mention links to your profile. From anyone else, your name stays plain text."), then Public ("Anyone on Activity Tracker"), Followers ("People who follow you", with the usual note while followers aren't approved) and Mutuals ("People you follow who follow you back"). Mutuals to start.

Signature interaction: the picked name settles into the sentence in violet and the list is gone, with the cursor after it. Motion grammar: the platform's own menu appearance; nothing decorative.

Mockup (working material, not committed): `.impeccable/mocks/decision/mentions-in-comments-details.html`.

## Finish review (2026-12-23)

Verdict: fix. The structure, mention styling, refusal row and notice match the approved options. Judged on Android layoutlib screenshots and iOS 26.0 snapshots. Fixed from the review, each looked at again in new captures:

- An unrated trail or segment has a grey line, so no row is without a mark.
- The setting's line is above its choices on Compose, as on iPhone (seen open on an iPhone 17 simulator).
- The Android list is four and a half rows, so a longer one shows that it scrolls, and the page's ground fills the gap between it and the bar.
- The iPhone list takes its content's height up to its limit or the room there is, with the system card's corners (26pt on iOS 26), and is captured in a short room and in large text.
- The eye-off icon sits beside the notice's first line, a labelled avatar is blurred in the list, and Enter does nothing while the list holds only people who can't be mentioned.

Seen in the running apps: on an Android phone the list sits right above the on-screen keyboard and the field doesn't move; TalkBack reads each row as one phrase and stays in the field. On the web the arrows, Enter, Tab, Escape and the mouse all leave the cursor where the text goes on, and the ground under the list is as wide as the card, so the comments beside it aren't cut.

On a small and a large iPhone upright and an iPad both ways up, the list clears the keyboard and the field doesn't move; on the iPad it starts at the field's leading edge. On the large iPhone on its side about one row shows during a reply, and the list scrolls.
