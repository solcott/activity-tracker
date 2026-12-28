# Design

## Context

See proposal.md for why. What shapes the approach:

- `ActivityForm` (and `ActivityFormSections` on iOS) is one form for Add activity, the Save step and a one-file import. Its order today is figures, Photos, then one card of strips starting with Sport.
- The strips' drawing and their fields are already shared (`app/common/ui`, `app/common/api`). Only their presenters (`EditCrag`, `EditVenue`, `EditTicks`, `VenueNearbyHolder`, `VenueOptions`) are in `feature/edit`, and each is offered only for a loaded activity.
- `getActivityVenues` lists the athlete's own venues, but only for an activity that is already saved. No query lists their crags.
- A tick names its route by URI and CID. A route just added has a blank CID until it is sent, which `ActivityMoves` fills in when it sends an edit. A new activity's record is written once, as it is queued.
- "Add a missing route" opens another page over the form.

## Goals / Non-Goals

**Goals:**
- The same strips, rules and words in Add as in Edit, from one implementation.
- One save, with nothing at a wider visibility than its detail.
- Nothing typed is lost on the way to another page and back.

**Non-Goals:**
- Place strips on Record's Save step or on import.
- Suggesting a place from the entry's date, title or photos.
- Listing the athlete's own dive sites. Dive site stays the text field it is in Edit.

## Decisions

### 1. What and where

Chosen from three layouts (`.impeccable/mocks/decision/manual-sport-options.html`). The form's order, everywhere it is used:

1. Figures, or the map and figures.
2. **Sport, and what it brings**: Crag, Routes, Venue, Dive site, Sets, in the order Edit lists them. For a run the card holds Sport alone.
3. Photos.
4. Title and description, Gear, Who sees it.

Opening Sport and picking Climb makes the new strips appear where the athlete is already looking. Save stays in its bar at the bottom, so the longer form doesn't move it.

- One strip is open at a time across both cards.
- Edit keeps its own order. It groups by what is being changed, and its sport is rarely touched.
- Join activity passes no sport, so it has no such card.

Alternatives: as in Edit (the strips land below Photos, away from the sport that brought them), and sport first (the date moves off the first screen, which is how yesterday's climb lands on today).

### 2. Which strips a sport brings

Edit's rules, unchanged:

| Sport | Strips |
|---|---|
| Climb, Bouldering | Crag, Routes, Venue |
| Indoor Climb | Crag, Venue |
| Pool swim, skating, indoor run and others a venue admits | Venue |
| Dive | Dive site, and Venue for a pool dive |
| Workouts | Sets |

A plain Climb offers Venue because many athletes log gym sessions as Climb. The mockups left Venue out of the climb; the rule wins, so that the same activity doesn't gain a strip when it is reopened in Edit.

### 3. The editors move and take a seed

The five presenters move to `app/common/presenter`. In place of "the activity shown" each takes what it needs: whether it is offered, a key, the stored pick or ticks, and where its lists come from. Edit passes the activity's. Add passes empty ones.

The save differs, so it stays with the caller: Edit makes `CragChange`, `VenueChange` and `TicksChange`; Add puts the pick on the draft.

Alternative: a second set for Add. Three editors with the same rules would drift apart.

### 4. The lists come from the queries that exist

`feed.getActivityVenues`:
- `activity` becomes optional, and `sport` and `subSport` are added.
- With an activity, nothing changes. Without one, `sport` is required and the answer is `yours` alone, for the caller.

`feed.getActivityCrags`:
- `activity` becomes optional.
- The answer gains `yours`: up to 10 live crags the caller has a crag visit at, at any visibility, each with its number of visits, most first, then by name. `crags` is empty without an activity.

Both list only the caller's own places, taken from who is signed in and never from a parameter. Making a required parameter optional breaks no client.

Alternative: a new query. It would be a clearer name, but a new method joins the permission set, and everyone would have to sign in again for it.

The Crag strip shows Your crags only when the track has none to offer, so Edit's strip for a recorded climb doesn't change.

### 5. Saving

`ActivityDraft` gains `crag`, `venue` and `ticks`, and `toRecord` writes them. The rest follows from what exists: `heldCategories` finds Map and Ticks from the record's fields, Who sees it offers them at the athlete's defaults, and `ActivityLayout.split` puts each at its tier.

- Only strips the chosen sport offers are read when saving. The editors keep their picks while the form is open, so changing back restores them.
- None is the absence of a pick. Edit still stores None, where it can overrule a track.
- A dive's site is written on `dive`, which is core today. `manual-dive-details` decides whether that changes.

### 6. A tick of a route that hasn't been sent

Before queueing, `publish` asks for the CIDs it lacks, as a move does. Online that answers at once and the ticks are on the record.

If a route is still waiting, the activity is queued with no ticks, followed by a move that carries all of them. The move waits for the route as it does today, and drops the tick if the athlete discards the refused route. Until then the activity simply has no routes.

A blank CID is never written. A test covers it.

Alternatives: hold the whole activity until the route is sent (one refused route would block a day's log), and work out the CID on the device (a hand-written encoder for one case).

### 7. What survives another page

A page under another keeps only what is retained or saveable. The title, figures, sport, gear and sets are. **The description, photos and who sees it are not:** `rememberDetailsForm` and `rememberNewActivityVisibility` use plain `remember`. They become retained. So does which strip is open, so the athlete returns to Routes.

A retained object may not hold what ends with the screen, such as a coroutine scope, so the mention picker and flights stay remembered over the retained text.

From reading the code, Edit has a worse form of this today: coming back refills the form from the stored activity (`holdersFilled` is remembered, not retained), which would drop an unsaved description, photos, sport and audience. This change fixes it with the same holders, after a test shows it.

The route comes back through `RoutePicks`, taken only by a form whose crag matches, and opens its tick sheet.

### 8. Location

`VenueNearbyHolder` moves as it is. One fix, on a tap, rounded, dropped when the strip closes. It isn't tied to the entry's date: an athlete logging yesterday's swim at home is still near their pool, and one who isn't has the search.

### 9. Words

The Crag strip reads "Left Flank · your pick", as its spec and the Venue strip do. The app says "chosen" there now, so the string changes. Your crags reads "Your crags", with "12 visits" per row.

## Risks / Trade-offs

- **The lists need segment matching.** Visits exist only while it is on, so an athlete without it sees None and the search. The Venue strip already says a pick counts once matching is on → no change here.
- **An entry still waiting to upload isn't counted** in Your crags or Your venues → accepted. The counts order a list, nothing more.
- **Offline, the lists are empty and the search finds nothing** → the entry still saves without a place, and Edit can add it later.
- **The Save step and import change order too** → that is what keeps them one form. Their screenshots change.
- **Moving the editors could change Edit** → its presenter tests stay as they are and must pass before Add uses them.
- **A climb brings three strips** → each is one folded line, and Save doesn't move.

## Migration Plan

No migration or rewrite. Deploy the AppView before the clients: an old one refuses the two queries without an activity, and the strips would then show only None and the search.
