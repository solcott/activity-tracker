# Design

## Context

See proposal.md for why. What shapes the approach:

- `EntryEditor` holds a manual entry's figures, and `FiguresChange` carries an edit's, offline included. `manual-dive-details` adds a strip and a part of `FiguresChange` in the same places.
- `feed.activity` has `poolLength` in centimeters and `lengthCount`. Both are core, so as visible as the activity.
- `CardPreviewData` rebuilds `lengthCount` from recorded lengths as an activity is saved (`summarized`) and as its visibility changes (`withCore`). With no recorded lengths it writes none, so **a typed count would be wiped by both**.
- The page shows the pool length but never the number of lengths. The lengths picture needs `lengthTimes`, so a count alone draws none.
- A venue may have a pool length, but the importer keeps only the longest pool of each venue.
- Export isn't offered on a manual entry with no samples.

## Goals / Non-Goals

**Goals:**
- What the swimmer counted is what is stored and read back, to the length.
- Distance has one source at a time, and the form says which.

**Non-Goals:**
- Showing swim distances in yards across the app. The strip says yards for a yard pool; the page keeps the viewer's units.
- A combined activity takes its lengths from recordings, as today. A typed count stays on its own member.
- Knowing every pool of a venue.

## Decisions

### 1. A Pool strip

Chosen Dec 29, 2026 from three layouts (`.impeccable/mocks/decision/manual-pool-options.html`).

The strip follows Venue, in Add and in Edit. Closed, it reads "64 × 25 yd", "25 yd pool" with no lengths, or "None". Open:

1. The pool: 25 m, 50 m, 25 yd, or Other with a length in meters or yards.
2. Lengths.
3. "64 × 25 yd = 1,600 yd (1.46 km)", or in miles for an imperial form.

While there are lengths, Distance shows what they come to and can't be typed, with "Distance is from your lengths" under the figures. Clearing the lengths brings back the distance that was there before.

Alternatives: lengths in Distance's place (the top card would change when a sport is picked below it), and the pool alone (the swimmer multiplies, which is the problem to solve).

### 2. The count is stored, not worked out

Saving writes `lengthCount` as typed, `poolLength`, and `distance` as count × pool length, rounded to a whole meter.

Working the count out from the distance would read back right for any pool over a meter long, but couldn't tell a counted swim from a typed 1,500 m that happens to divide evenly, and would have the form lock a distance somebody typed.

`CardPreviewData` keeps the record's own count when the streams hold no lengths. When they do, they decide it, as today.

A changed count or pool length also drops `lengthTimes` and `lengthRests`, which an invite's copy may hold: they would draw the old swim.

### 3. Which pool the strip starts from

The first of these that is known:

1. The pool of the athlete's latest swim at the picked venue.
2. The venue's own pool length.
3. The pool of their latest pool swim anywhere.

Their own swims come before the venue's length because a center with a 50 m and a 25 yd pool is listed as 50 m. The swims are the ones the device holds, as the set editor's recent exercises are, so nothing is asked of the AppView and it works offline.

The start is a suggestion until it is used:
- It is stored only once lengths are entered or a pool is picked. Until then the closed strip reads "None".
- The open strip says where it came from: "From your last swim at Kearns Aquatic Center".
- It follows the venue until lengths are entered or a pool is picked, so a distance already on screen never changes by itself.

`VenueOption` gains the venue's pool length for this.

### 4. Where the strip is offered

- In Add: for Swim and Pool Swim, the swims a venue's pool admits. Not for open water.
- In Edit: on a manual entry of those sports, or one that holds a pool length or a count, so they can still be cleared after the sport was changed.

Changing the sport in Add hides the strip and saves nothing of it. Distance is then the typed one again.

### 5. Limits

Pool length 5 to 100 m (or the same in yards), up to two decimals, so a hotel pool and a 33.33 m one both fit. Lengths 1 to 10,000. Lengths with no pool chosen ask for one, and Save waits. Stored values outside a limit stay until changed.

The three named pools are 2,500, 5,000 and 2,286 cm. Any other stored length shows under Other, in yards when it is whole yards (`PoolLengths`), else in meters.

### 6. Saving an edit

`FiguresChange` gains the pool length and the count. The editor sends the distance they give with them, so an edit laid over the record needs no arithmetic and the speed follows as it does for any new distance. The save bar names it "Pool", and doesn't also count "Figures" for the distance that followed.

### 7. The page

The number of lengths joins the pool length among the page's stats, for every swim that has a count. That includes imported ones, whose count is already on the record at the same visibility. A typed swim shows no lengths table and no lengths picture.

### 8. No export

A typed pool swim offers no export, as every typed activity without samples except a dive. A FIT file could hold the pool and the count, but a typed run has no file either, and nobody has asked for one.

## Risks / Trade-offs

- **The suggested pool could be wrong and go unseen** → it is stored only with lengths typed right under it, and the line spells the sum out.
- **A fresh device holds few of the athlete's swims** → the venue's length, or nothing picked.
- **33⅓ yd reads as "30 m" on the page**, as an imported one does today → accepted. The form shows it exactly and the distance is right.
- **Changing `CardPreviewData` touches every save** → the rule only applies with no recorded lengths, and its tests for recorded swims must pass unchanged.
- **Built beside `manual-dive-details`, the two would collide** in `EntryEditor`, `FiguresChange` and both forms → one at a time, in either order. No requirement is modified by both.

## Migration Plan

No migration or rewrite. The lexicon changes only in a description, so the AppView and clients can ship in any order.
