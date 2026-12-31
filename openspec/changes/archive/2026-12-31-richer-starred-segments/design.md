# Design

## Context

The starred list draws each segment as a place row: a rating swatch, the name, the sport and the length. The state already holds the full `SegmentView` of each star, with its line (`record.line`) and the viewer's own best effort (`viewer.best`).

On Dec 30, 2026 the user chose A, "Rows with the line", over full-width panels (B) and a grid (C). Sketch: `.impeccable/mocks/decision/starred-options.html`.

## Goals / Non-Goals

**Goals:**
- Two segments can be told apart by shape, and the athlete sees how they are doing on each.
- The list stays quick to scan, with five or more rows on a phone.

**Non-Goals:**
- Changing place rows on Explore or anywhere else.
- A map or map images in the list.

## Decisions

### D1. The row
An 88dp tile (12dp corners; `#EEEEEE` light, `#201F23` dark, iOS the quaternary fill) with 8dp kept clear round the line; then the name (17sp semibold) over the muted type and the muted length; then the time (24sp bold, tabular figures) over its muted label; then the star. Hairlines between rows, no cards. When the time would leave the name less than about 100dp, or less than its longest word, the time goes under the length (100, not 120, so a time over an hour still fits beside a name at the default size). At accessibility sizes (in Compose from the app's large-text step, 1.3) the words go under the tile, across the row: beside it, "Flagstaff" broke apart at the largest size.

### D2. Drawing the line
The line is 3.5dp on a casing 2.5dp wider, both from `TrailRatingColors`, with an Extreme's white centre. White and black lines read on both themes because of the casing. No start or end markers: at this size they hide the shape.

`RouteShape` places the line on both platforms. A segment's line is encoded at precision 6 and `RouteShape.of` reads precision 5, so it gets a way to take a segment's line through `SegmentGeometry.decodePolyline`. Read at the wrong precision the shape looks right but its proportions are wrong, so a test checks them.

A line can hold thousands of points. The shape is worked out once per segment and tile size and remembered, never on each frame.

### D3. Which time
Shown only when the served effort is marked as the athlete's best (`EffortView.best`), which the AppView never sets on a lift, an unranked track or a snowmobile segment. `EffortTexts.time` writes it. With no effort, "No time yet" shows only where the segment is ranked, by the shared `isRanked` rule.

### D4. The AppView's best on a ranked track
`SegmentViews.segment` takes the effort with the least elapsed time. On a ranked track that can be a short session with slow laps, and it isn't marked best, so the row would show nothing. It takes the order `trackSessions` already uses: best lap, then id, with no lap last. `LiveSegmentStore` reads the same effort's elapsed time for live segments, so its use on tracks is checked with this change.

### D5. The star stays violet
The star is the one action in the row and keeps the primary colour. The time is ink: amber is for the podium and kudos.

## Risks / Trade-offs

- [The rating was a swatch with a shape as well as a colour] → the line keeps the colour, and the rating's name is read by screen readers and shown on the segment's page. If colour alone proves too little on the device, the swatch goes back before the name.
- [Rows are taller, so fewer fit] → about six on a phone, against ten.
- [A straight segment draws as a plain diagonal] → it is still its true direction.

## Open Questions

None.
