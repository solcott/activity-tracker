# Richer starred segments

## Why

Starred segments are the ones an athlete cares about most, and the list shows each as a name, a sport and a length. Nothing tells two climbs apart or says how the athlete is doing on them.

## What Changes

- Each starred row leads with a tile drawing the segment's line, in its difficulty colour where it is rated.
- Each ends with the athlete's own best time, or says they have no time yet. The time shows to the athlete alone, on this private list.
- The length moves under the name.
- On a ranked lap track the best is the fastest lap. The AppView picks the wrong session there today, so that is fixed.
- Unstarring, a segment that is gone, and sessions that must sign in again keep working as they do.

Out of scope: sorting or grouping stars, notes, sharing the list, leaderboard places, and place rows elsewhere in the app.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `segments/segment-favorites`: what a starred row shows, shared and on iOS
- `segments/lap-tracks`: which session is the viewer's best on a ranked track
- `dev/shared-display-text`: the starred row's words

## Impact

- **Shared:** `StarredSegmentsTexts` gives the length, the best time and its label; `RouteShape` learns to read a segment's line.
- **Compose:** `StarredSegmentsUi`. **iOS:** `StarredSegmentsView`, `RouteSketch`.
- **AppView:** `SegmentViews.segment` orders the viewer's efforts by best lap on a ranked track. No new field, table or migration.
- **Privacy:** stars stay in the athlete's self space, and the AppView still never stores or serves them. The best effort is the viewer's own, as served today.
- No lexicon, database or permission change.
- **Design:** the starred row becomes a named difference from the place row in DESIGN.md.
