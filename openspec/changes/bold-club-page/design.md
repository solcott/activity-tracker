# Design

## Context

`redesign-club-page` folded a member's header into one 40px identity row so the week and feed start high, and kept the mosaic (cover and home-area map), sports and headline for visitors and About. Since then the open page took the cards away, and the activity page got a header on dusk violet (`HeaderColors`, `ActivityHeader`; iOS `headerBar`, `headerBehind`). The club page is now the plainest page in the app.

What the page needs is already in `ClubState`: `ClubView` (cover, home area, sports, place, member count, badges), `ClubWeek` (events, today, totals, goals) and `ClubRowTexts.avatarToneOf(did)`, which gives a club one of four quiet tones for good. Nothing new is read from the AppView.

The user chose this direction from three sketches ("Trailhead banner", "Its own ridge", "The climb"), then asked for sharper mountains and for no artwork where there is a cover photo.

## Goals / Non-Goals

**Goals:**
- A club is recognised by its own colour and skyline, or its photo, before its name is read.
- A club of one with no photo looks as finished as a busy one.
- One header for members and visitors, on every view and platform.

**Non-Goals:**
- A colour, skyline or theme that an owner picks.
- The club event, thread, goal and Manage club pages, which keep their looks.
- Changing the violet sky's rounded ranges elsewhere.

## Decisions

### D1. One header, no identity row
`ClubState.foldsHeader` and `ClubIdentityRow` go. The feed starts lower than today, about 380pt down on a phone for a club without a photo and about 440pt with one. That is the price of the change, and the header scrolls away on the first swipe. *Alternative:* a full header on the first visit and the folded row after. Rejected: a page that changes shape between visits is harder to learn.

Order in the header: badges sit under the muted line; a member's figures or a visitor's main action follow; the ridge closes it. Refresh status, an action's error, the access note and a visitor's goals follow the header on the page's ground.

### D2. The club's colour
Four grounds, each a deep step of the avatar's tone, chosen by the same `avatarToneOf(did)`:

| Tone | Ground | Far range | Middle | Front | White | Muted (80%) |
|---|---|---|---|---|---|---|
| Sage | `#34503F` | `#4F7560` | `#82A790` | `#BED6C6` | 8.9:1 | 6.4:1 |
| Sand | `#5A472B` | `#7C6542` | `#AC946C` | `#DCCBAA` | 8.9:1 | 6.4:1 |
| Slate | `#2F4460` | `#4A6587` | `#7F9BBB` | `#BDCEE0` | 9.9:1 | 7.1:1 |
| Clay | `#65333F` | `#8A4A54` | `#B5747A` | `#E3B6B4` | 10.0:1 | 7.0:1 |

They live in Kotlin beside `AVATAR_RGB`, read by both UIs. The ground is the same in light and dark, as the activity header's is. In dark mode the ranges stop one step darker, so the front range doesn't glare against the dark page. The step is set by eye at build and recorded in DESIGN.md.

`headerScheme(ground)` already builds a scheme for any ground. It gains a neutral form whose `primary` is white, so buttons, links and focus rings are white with the ground as their label: light violet on clay or sage reads as neither the brand nor the club. iOS's `HeaderColors` takes a ground the same way.

This bends two named rules, so DESIGN.md records it: the sky is no longer the only coloured ground, and green and blue appear outside trail signs. The Sign Colours rule is about lines and badges that rate difficulty; these are low-chroma grounds that never carry a rating, and a trail sign is never drawn on one.

*Alternative:* taking colours from the avatar picture. Rejected: it gives unreadable or orange grounds, needs the picture first, and changes with every new logo.

### D3. The skyline
`ClubRidge.of(did)` in `:core-model` beside `SkyRanges` returns three runs of points, x in dp and y as a share of the height, over a span of 1200dp, repeated mirrored beyond it.

- Each run starts from summits and saddles placed by a seeded generator written out in the function (a hash of the DID, then mulberry32), never the platform's `Random`, so the skyline is the same everywhere and in every version.
- The far range has a summit every 80 to 140dp and stands highest; the front range is lowest and calmest.
- Each slope is broken into straight facets by three rounds of midpoint displacement, about 20% of a facet's length for the far range and 12% for the front.
- Runs are drawn as polylines with miter joins. No curves: the first sketch's rounded hills were turned down.

A test holds a few DIDs' points to fixed values, since changing the generator would give every club a new skyline.

The ridge is 156dp tall on a phone and 120dp from 600dp. In a window under 500dp tall it is 64dp. It is decoration, hidden from screen readers.

### D4. The sun
`ClubState.eventToday` is true when `ClubWeek.eventsOn(today)` isn't empty; that list already leaves out cancelled events and is only read for members. The sun is a 50dp disc, `#F6DDC9` on every ground, drawn behind the far range and set over its highest saddle so part of it always shows.

It rises 40dp from behind the range over 600ms, once per visit, after the header has drawn. The ranges don't move. Reduced motion shows it in place. This keeps the phone sky's rule that ranges move only to say something: here the sun says "today is a club day", which the event's row or marked day says in words.

### D5. The cover photo
A cover replaces the ridge and sun entirely, on every width.

- **Below 600dp:** the photo is edge to edge from the window's top, under the status bar and the page's bar, 252dp tall counted from the top, cropped to fill about its centre. The words start 18dp under its flat lower edge, on the club's colour.
- **From 600dp:** the words lead and the photo stands beside them in the activity header's frame (12dp corners, 270 to 360dp tall), over the trailing column from 840dp.
- **Over it:** only the bar's buttons, on a dark round backing of at least 62% black-violet, with a short shade at the top for the status bar's icons. On iOS 26 the system's glass is checked against a harsh photo and gets the backing if it isn't enough.
- **Loading or failed:** the photo's place stays, in the ground's far-range colour while loading and the ground after a failure. No ridge steps in, so the page never jumps or shows artwork for a club that has a photo.

The photo is read as "Cover photo of Lone Peak Riders", as today.

*Alternatives drawn:* the ridge rising across the photo's edge (turned down by the user: no artwork with a photo), and the words over a tinted photo (a busy photo competes with the small text).

### D6. The week
`ClubPageTexts.weekFigures` gives up to three figures (value, unit, label) in place of `weekLine`: members, activities, distance. They are Stat Blocks in even columns under a small "This week", a step under the name, as on the activity header. A quantity of one reads "1 member", "1 activity".

Under the header the club's week keeps its parts and order: next event, day strip, goals, "Set a club goal". It has no visible heading, since the header's figures already say "This week"; screen readers get "This week" as its heading.

### D7. Wide windows and the web
From 840dp the page takes the activity page's layout: the header across the page, then two columns. The view row and view lead, and a 400dp trailing column holds the club's week or a visitor's goals. The header scrolls away with the page, then the columns scroll on their own (`ActivityDetailUi`'s wide page; that layout moves to `:app-common-ui` rather than being copied). This replaces the 400dp leading pane, which can't hold a ridge that reads as a skyline. With no week and no goals, the view takes one readable column.

On the web the page has no heading strip: the header starts under the site's violet bar, its words on the content width, its ground and ridge to the window's edges. On desktop the toolbar takes the club's colour until the header has scrolled away, as it takes violet on an activity.

### D8. The Member menu
It moves to the bar (`AppTopBar`'s actions, the iOS toolbar, desktop's toolbar), keeping its label and items, so inviting people or hiding activities needs no scroll back. On the web it stands beside the name. The other states of the main action stay in the header: Join and Request to join as one white button; Requested, the invite-only and banned notes, Accept and Decline, and Sign in again in the header's inks.

### D9. Home area
The map moves to About as "Home area", between Rules and Members, 200dp tall in the page's own colours. `ClubMosaic` becomes two plain values, `cover` and `homeArea`, once nothing draws them together; `ClubEventUi`'s use of the cover is unaffected.

## Risks / Trade-offs

- [The feed starts lower for members] → The header scrolls away with the page and the view row still pins. Checked with a member's club on a small phone before the other platforms are built.
- [Four colours for many clubs: two clubs in one list can share one] → Their skylines differ, and the avatar and name are always there. More tones can be added only before release, since adding one moves clubs between tones.
- [Bright photos under the status bar] → The top shade and button backings, checked with a white, a black and a high-contrast photo.
- [Large text] → Figures go to two columns, the avatar stacks over the name, and the ridge drops to 64dp.
- [The violet Clubs tab opening onto a green or red page] → The header arrives with the page's own transition; the bar's colour never fades between the two.

## Migration Plan

One change across all platforms, with no data to move. Clubs that already have a cover show it at once.

## Open Questions

- Should the app's other mountains (tabs, web headings, the footer) get the same sharper slopes? They stay rounded here. Trying it is a change of its own.
