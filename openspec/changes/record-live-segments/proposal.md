# Proposal

## Why

The redesigned Record screen (`record-import-redesign`) can show segments while you ride:
- one that's coming up,
- the one you're on, with elapsed time and the gap to your best,
- those done on this ride,
- each one's time when you finish it.

Today segments are matched only by the AppView, after the activity is uploaded, so the phone knows nothing about them mid-ride. This change was split out of the redesign because matching on the device is new behaviour, not layout.

## What Changes

- Before and during a recording, fetch the public segments near the athlete's position for their sport group. Include the athlete's own best times, and the Mayor's or leader's best where the segment shows one.
- Match the live track against them on the phone: when a segment is ahead, when the athlete enters it, how far along they are, and when they finish it.
- Show this on Record as the mockups have it:
  - a line when a segment is coming up,
  - a segment card in the sheet,
  - a Segments group when the sheet is up,
  - a short "Segment done" card at the end of one.
- The segment's stretch is amber on the map, as a selected segment is (`DESIGN.md`'s Amber Is Kudos Rule).
- Live results are only for the athlete. The phone writes no effort, and the AppView's matching after upload stays the only source of efforts, ranks and leaderboards.
- Live segments follow the athlete's segment matching choice (`actor.segmentPrefs`). With matching off, Record shows none.

## Capabilities

### New Capabilities
- `record/live-segments`: which segments the phone loads, how it matches them live, what it shows, and that it never writes efforts.

### Modified Capabilities
- `segments/segment-browse`: if fetching segments near a position needs a query or limit that browse doesn't offer.
- `segments/segment-efforts`: states that live results are never efforts. This is spec text only; the server doesn't change.

## Impact

- A device-side matcher. `design.md` must decide whether to share the AppView's matching rules (`SegmentMatcher`) through a common module or keep a simpler live version, and how close the live time must be to the posted effort.
- Segment queries from the client, with offline caching for areas without signal.
- `ActivityRecorder`, the Record contract, the native and Compose Record UIs, samples, screenshots and snapshots.

Depends on the Record layout from `record-import-redesign`.
