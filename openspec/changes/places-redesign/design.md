# Design

## Context

- **Places today:**
  - **The dive site page** (`DiveSiteUi`; iOS `DiveSitePage`): the site's ring alone on a blank map, then "Within 100 m of its centre", the creator and the licence, a Top regular card, a Conditions heading over a card of sentences (water, visibility, depth, then a line per month), the names section, and the dives as feed cards. It has no eyebrow, no figures card and no second leader card, so it doesn't match the trail page.
  - **Create dive site** (`CreateDiveSiteUi`; iOS `CreateDiveSiteView`) and **create segment** (`CreateSegmentUi`; iOS `CreateSegmentView`): a bare map, a label and a slider, a name field, the public notice and a Publish button under it (iOS: Publish in the bar).
  - **Trail reports** (`TrailReportsUi`; iOS `TrailReportsView`): every report open, one after another under "Last 14 days" and "Older".
  - **Trail photos** (`TrailPhotosUi`; iOS `TrailPhotosView` in `TrailReportsView.swift`): a pager on grey with a dark caption card.
- **Done pages these must match, and their vocabulary:**
  - The segment page (`SegmentUi`, `SegmentPage`): the map, the "Ride · Active" eyebrow over the name, a figures card (`SegmentPageTexts.figures`), two leader cards side by side (`LeaderCardView`, `RankBoards.kt`), then grouped details. Wide, it is one centred column.
  - Strips (`AppSummaryStrip` in an `AppStripCard`; iOS `StripLabel` in a `DisclosureGroup`) and the Save bar (`AppSaveBar`; iOS `SaveBar`) from Edit activity, Edit gear and Settings.
  - Map browse's `PlaceRow` and the site's violet ring.
  - The media gallery's black ground (`MediaGalleryUi`, `MediaGalleryView`).
- **Direction:**
  - Locked 2026-12-03: one summary, every part a strip. It was chosen over "What it's like leads" (conditions as the figures, with a season chart) and "The place on its map" (the page as a sheet over a full map).
  - The contract is in `.impeccable/surfaces/ctivitytracker-app-divesite-divesiteui-kt-41f2884f.md`.
  - The sketches are `.impeccable/mocks/decision/strips.html` and `strips-wide.html` (working material, not committed).

## Goals / Non-Goals

**Goals:**
- The dive site page opens as the segment page does: map, eyebrow and name, a figures card, two leader cards side by side.
- Everything else on the dive site page that isn't its dives folds into one card of summary strips: Conditions, Names, About.
- Both create forms are cards of strips over a map card, with Publish in a bar at the thumb that says what will be public.
- Trail reports read as one strip per report; trail photos take the media gallery's look.
- Every rule both UIs follow chosen once in Kotlin.

**Non-Goals:**
- **Behaviour:** what each screen loads, checks, publishes and refuses is unchanged (`dive-sites/*`, `segments/segment-creation`, `segments/trail-reports`). The radius bounds, the stretch rules, the duplicate check, the allowance and the outbox stay.
- **The segment and Path pages** are done and unchanged, including the segment page's Conditions card and its report sheet.
- **New server reads:** the figures come from the views already loaded (`DiveSiteView`, `DiveSiteConditions`, `RegularsSummary`). Create segment shows no elevation, since its state has none.
- **`segments/path-media`** has no screen requirement; the trail's official photo and description rows are untouched.

## Decisions

**1. The dive site page's head matches the segment page.**
- **Order:** the map (the ring and centre, framed as today), the eyebrow, the name, the figures card, the two leader cards, the strip card, then "Dives here".
- **Eyebrow:** "Dive site · Active", or the status for a site that isn't active ("Dive site · Proposed"), from `DiveSitePageTexts.eyebrow(site)` in `:feature-divesite-api`, as `SegmentPageTexts` does for a segment.
- **Figures:** `DiveSitePageTexts.figures(site, conditions, units)`: Radius ("100 m"), Dives (the conditions' dive count, left out with no conditions) and Deepest (left out with no depth), as Stat Blocks in thirds (`AppStat` in a row; iOS `StatBlock` in `EqualColumns`).
- **Leader cards:** Top regular ("31 dives", Bob, opening the regulars board) and Your dives ("6", "#4"), side by side, from `RegularsSummary.leader` and `.viewer`, drawn with the segment page's leader card (`LeaderCard` in `RankBoards.kt`; iOS `LeaderCardView`). With no viewer entry the second card reads "None yet". A site that isn't active has no leader cards, as today.
- **Wide:** one centred column at the segment page's width; the figures card and the two leader cards share one row.
- *Alternative:* conditions as the figures, with a month chart in the profile's place. Rejected in the round: the user chose the summary.

**2. The strip card.**
- **Conditions:** title "Conditions", summary "26.5 °C water · 25 m visibility · 18 m typical depth" in the viewer's units (`DiveSitePageTexts.conditionsSummary`). Open: "From 42 dives", then a row per month (month, water, visibility, dives) when more than one month has dives, else the range lines. With no conditions the strip reads "No conditions yet" and doesn't open.
- **Names:** title "Names", summary the current name and the open proposals' count ("Blue Hole · 2 proposals to vote on", "Blue Hole · Propose a name" when the viewer may and none are open; `PlaceNameTexts.summary`). Open: the names section as it is today (`PlaceNameFields`, `PlaceNamesSection`), its sheet and alerts unchanged.
- **About:** title "About", summary "By @alice.test · Data licence CC0-1.0", or the OpenStreetMap credit for an imported site. Open: "Within 100 m of its centre", the creator, the credit link, the licence, and for a site that isn't active its status with what it means and Open the original for a duplicate.
- **One open at a time,** none open on arrival. The open strip is kept in the presenter (`DiveSiteState.openStrip`, `DiveSiteEvent.ToggleStrip`), retained but not saved, so a return keeps it and a new visit starts closed. A failed vote or proposal opens Names.
- **Drawing:** `AppStripCard` of `AppSummaryStrip`s with `AppStripDivider`; iOS a grouped `Section` of `DisclosureGroup`s with `StripLabel`, opened from the state.

**3. The create forms are strips with a publish bar.**
- **Map card:** the map in a card at the top: the ring and centre for a site; the route with the chosen stretch in amber for a segment. Create segment's card shows the stretch's Length and Start ("starts 0.40 km in") as Stat Blocks under the map (`CreateSegmentTexts.figures`).
- **Strips:**
  - Create dive site: Radius (trailing "100 m"; open, the slider and "Divers within it count as diving here"), Name (summary the name, or "Not named yet"; open, the field), Who sees it (summary "Public: the ring, its centre and the name"; open, the existing public notice and whether the dive is named).
  - Create segment: Stretch (trailing the length; open, the two-thumb slider and what the stretch is or why it can't be a segment, in red when it can't), Name (label "Name · Ride"; open, the field), Who sees it (summary "Public, whatever this activity's visibility").
  - Radius and Stretch start open; an error opens its own strip.
- **Notices above the strips:** duplicates to open, the allowance reached, a failed check or publish, each as the shared notice card, never inside a strip.
- **The publish bar:** the Save bar's form for a create form (`AppSaveBar` with a publish label; iOS `SaveBar`): "Publishes the site" over "Ring, centre, name · for anyone to reuse", or "Publishes the segment" over "Line and name · public whatever this activity's visibility", and a filled Publish, unavailable with the line saying why ("Name the site to publish") until `canPublish`, with progress while publishing. The top bar keeps only Back. On a phone it sits at the bottom; wide, atop a 400dp pane beside the map card, as Edit activity.
- **The texts:** `CreateDiveSiteTexts` and `CreateSegmentTexts` in their `-api` modules: each strip's summary, the bar's two lines and why Publish is unavailable.
- *Alternative:* the map over one card holding the figures, slider and Publish. Rejected in the round.

**4. Trail reports as strips.**
- **Headings:** "Last 14 days · 5 reports" and "Older · 3", each over one card of report strips; the older card's text is muted, as today.
- **A report strip:** the author's avatar, their name and age ("Maya Chen · 2 days ago"), a summary of its tags and photo count ("Muddy, Downed tree · 2 photos"; `TrailReportTexts.summary`), and the menu (Report and Block, or Delete). Open: the note and the photo tiles, a tile opening the photo viewer.
- **Open on arrival:** the newest report; one open at a time (`TrailReportsState.openReport`, kept as Dive site's is).
- **Paging and states** follow `ui/content-loading` as today (`LoadMoreAtEnd`, `PagedList` on iOS).

**5. Trail photos takes the media gallery's look.**
- Black ground, the pager and counter as today, the bar over the photo.
- The caption: the person row (avatar, name, age), the tags and the alt text, and See report and See segment as text buttons, on a dark scrim at the bottom, not a grey card.
- The menu is unchanged.

**6. Rules stay in Kotlin.** Every summary, figure, eyebrow and bar line is an `AppText` from a `Texts` object in the feature's `-api`, read by Compose and Swift alike (`dev/shared-display-text`). A condition both UIs ask (a strip offered, why Publish is unavailable) is a getter on the state.

## Risks / Trade-offs

- **[Conditions are one tap further]** → The Conditions summary carries the three figures divers ask for, so the closed strip still answers the question.
- **[Strip state across the page's loads]** → Kept in the presenter, so a refresh or a return doesn't close what the athlete opened.
- **[The publish bar is a new use of the Save bar]** → Same component and placement, with a publish label in place of a change count; recorded in DESIGN.md's Save bar section once the user approves it.
- **[iOS form strips inside a `Form`]** → `DisclosureGroup` rows in a grouped `Section`, as Edit profile does, with the slider and field inside the open group.

## Migration Plan

UI only, no data or server change. Screenshots and snapshots are updated with each screen.
