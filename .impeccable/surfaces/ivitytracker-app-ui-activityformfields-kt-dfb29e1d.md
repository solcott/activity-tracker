---
version: 1
slug: "ivitytracker-app-ui-activityformfields-kt-dfb29e1d"
primary_target: "app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/ActivityFormFields.kt"
related_targets: ["iosApp/iosApp/Screens/ActivityForm.swift","app/common/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/ActivityCard.kt","feature/profile/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/profile/ProfileHeaderUi.kt"]
---

# Mentions in descriptions, posts, bios and reports

Mode: Operate. Audience: an athlete writing up a ride at the trailhead with one hand, and everyone who later reads it in a feed, on its page or in their Inbox. Job: name who was along and where it was while filling in a form, and open either from the finished text. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; the list, its rows, the colours and who may be mentioned are those of the comments brief (`itytracker-app-interactions-commentsui-kt-fbb439f1.md`) and aren't redrawn here; the forms keep their strips, order and save bars; OpenSpec change `mentions-in-posts-and-reports`.

## Direction contract

THESIS: the list of names always rises from the same place, just above the keyboard, whatever form you are in; and what you wrote is a link where it is read in full, and only a colour where it is cut short.

OWN-WORLD: The Trailhead Board: the comments' own list card at 16px over a form of white hairline cards, violet semibold only on the mention and the focused field, one muted line with an eye-off icon where someone would miss it, and feed cards otherwise unchanged.

STORY: The athlete opens Title and description, types "Great lap with @", picks Carol, who rode along, types "on @wi" and picks Wiggly Woods; further down they set the ride to Mutuals and read that Dana, whom they mention, won't see it; they save. Carol's Inbox shows the words around their name, and opens the ride.

FIRST VIEWPORT: Phone, keyboard up: the bar, the description with the line being typed, the list card 8px above the keyboard, the keyboard. The save bar is out of sight until the list closes.

FORM: Chosen Dec 23, 2026 from side-by-side mockups, all as recommended: 1A coloured in a feed card and not a link, 2A above the keyboard, 3B told under the field and where the audience is chosen, 4A only what belongs to the ride before a letter is typed, 5A the words around the name in the Inbox. Crag and water spot reports are included with trail reports. No seed was rolled: the surface joins an established system, so the options were drawn within it.

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict and DESIGN.md.

## The list in a form

- **Where:** over the form's foot, 8px above the keyboard, as wide as the form's cards and four and a half rows at most (about five on iOS). It covers the save bar, which returns when it closes. The form scrolls so that the line being typed stays above it, and nothing in the form changes size.
- **Every form alike:** Edit, Add activity, import, Record's finish, Edit profile, a post's and a quote's sheet, and the report sheets.
- **Little height** (a phone on its side): as many whole rows as fit under the line being typed, at least one, scrolling.
- **Desktop and web:** no keyboard on screen, so it opens under the field, over what follows, or above it when there is no room below. The first row is highlighted; the keys are the comments' own. Enter in a field of several lines still makes a new line while the list is closed.
- **Right after @:** on a saved activity, the people on it ("Rode with you", in the sport's own words), the people commenting, then the trails and segments it covered. Anywhere else nothing shows until the first letter: a new post, a bio, a report, or an activity not saved yet, whose trails aren't known.
- **How far away** a place is shows only from a saved activity. An unsaved ride's position is never sent to find out.

## Someone who can't see it

- Under the field, as in comments: "Dana won't see this. Only your mutuals can."
- And right under the choices of who sees the activity, while that strip is open: "You mention Dana, who won't see it." Several are named as in comments.
- Both follow the choice as it changes and are gone when it no longer holds. Ink muted, never a warning, and never in the way of Save. Neither is worked out from a block.
- Nothing of the kind on a bio or a report, which are public.

## Mentions in what is read

- **In full** (an activity's page, a post in the feed and on its page, a bio, an open report): links, styled and spoken as in comments. The rest of the text does what it does today.
- **Cut short** (a feed card's two lines, the text of a quoted post, a folded report's line): semibold violet and no link. The card stays one target. A mention the cut runs through is plain.
- **A folded strip's summary** in a form stays plain, since it repeats the field.
- **In the field:** coloured on Android, desktop and web as it is written; on iOS once it is saved.
- **Signed out:** the same, with plain text for anyone who hides their profile from people who aren't signed in.
- **Titles** never hold mentions. A typed or imported @name is never turned into one.

## In the Inbox

"Carol mentioned you", then up to two lines of the text from shortly before the athlete's own name, with an ellipsis where it starts partway, cut between words. Under it, where: "In Carol's Tuesday lap", "In Dan's post", "In a report on Wiggly Woods", "In Erin's bio". It opens the page that text is on.

## States

- **Editing older text:** mentions stay on the words they were on; changing one's letters makes it plain text again, as in comments.
- **At the limit:** a pick counts as typing. A field that takes text past its limit takes the pick too, its counter in the error colour and Save waiting.
- **Offline:** the list doesn't open, and the mentions already there stay.
- **Ranges:** none in most texts, one to three in a group ride's, twenty at most.

Signature interaction: the form holds still while the list rises over the save bar and leaves with the pick. Motion grammar: the platform's own menu appearance; nothing decorative.

Mockup (working material, not committed): `.impeccable/mocks/decision/mentions-in-posts-and-reports-options.html`.

## Finish review (Dec 24, 2026)

Verdict: pass with fixes (impeccable-finish-reviewer, against this contract and DESIGN.md; no comp, since the mockup was never committed; Compose captures from the screenshot suite, iOS from the 26.0 snapshots). The thesis held on every form: the list rises over the save bar at the cards' own width, nothing in the form changes size, and mentions are links in full and colour alone where cut. Nothing material on Android, desktop or web in the captures. The material fixes, applied once and recaptured:
1. iOS: "You mention Dana, who won't see it." was in the section's footer, five rows below the choice and shown with the strip folded. It is now right under the choices in all three layouts, only while they show, and still read out the first time.
2. iOS at 414 points and wider: the list's avatars were 4 points left of the form's words. Its rows and dividers now have the inset the form's own have there.

Found in use the same day, and fixed: on iOS on its side the save bar showed at the screen's edges beside the list; on Android on its side the list was shifted from the cards by the camera's inset.
