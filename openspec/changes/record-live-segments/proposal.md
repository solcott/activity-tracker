# Proposal

## Why

The redesigned Record screen (`record-import-redesign`) can show segments while you ride:
- the one you're on, with elapsed time and the gap to your best,
- those done on this ride,
- each one's time when you finish it.

Today segments are matched only by the AppView, after the activity is uploaded, so the phone knows nothing about them mid-ride. This change was split out of the redesign because matching on the device is new behaviour, not layout.

## What Changes

- From Ready and while recording, fetch the live segments near the athlete's position for their sport group, with the athlete's own best time on each (`segmentView.viewer.best`), and keep them on the device for 7 days, so a ride without signal still has them.
- Match the live track against them on the phone with the AppView's own pass rules: when the athlete enters a segment, how far along they are, and when they finish it.
- Show this on Record as the mockups have it:
  - a segment card in the sheet while on a segment: how far along, elapsed, and the gap to your best,
  - a Segments group when the sheet is up, with those done on this ride and their times,
  - a short "Segment done" card at the end of one.
- The segment's line is amber on the map while you're on it, as a selected segment is (`DESIGN.md`'s Amber Is Kudos Rule).
- Live results are only for the athlete. The phone writes no effort, and the AppView's matching after upload stays the only source of efforts, ranks and leaderboards.
- Live segments follow the athlete's segment matching choice (`actor.segmentPrefs`). With matching off, Record shows none.

Not in this change, decided with the user on 2026-12-04:
- No "segment coming up" line and no list of what's next: an athlete who has starred or ridden a segment already knows it's coming.
- No leader's or Mayor's time: the card compares only with the athlete's own best.
- Nothing outside the app: no notification or lock-screen result. A segment finished while Record isn't on screen shows in the Segments group when the athlete looks.

## Capabilities

### New Capabilities
- `record/live-segments`: which segments the phone loads and keeps, how it matches them live, what Record shows, and that it never writes efforts.

### Modified Capabilities
- `segments/segment-efforts`: states that live results are never efforts. This is spec text only; the server doesn't change.

`segments/segment-browse` is unchanged: its bounding-box search with a sport group already serves what Record needs.

## Impact

- A device-side matcher over `core/location`'s `SegmentGeometry`, the pass detection the AppView already uses, so a live time agrees with the posted effort.
- A Room table for fetched segments (schema 15), read and refreshed by a session-scoped repository in `core/data`.
- The Record contract and presenter, the native and Compose Record UIs, samples, screenshots and snapshots.

Depends on the Record layout from `record-import-redesign`.
