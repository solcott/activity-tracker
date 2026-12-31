# segments/lap-tracks

## ADDED Requirements

### Requirement: The viewer's best on a ranked track is their best lap
On a ranked track, the viewer's own best effort that `feed.getSegment` serves SHALL be their session with the fastest best lap, not the one with the least time on the track. A session with no counted lap SHALL come after every session with one.

#### Scenario: A short session with slower laps
- **WHEN** the viewer rode ten laps of a ranked track with a best of 56.2, and on another day two laps with a best of 1:01.0
- **THEN** `feed.getSegment` serves the ten-lap session as their best
