# record/live-segments Specification

## Purpose

Segments matched on the phone while recording: which segments Record loads and keeps on the device, how it matches the live track against them, what it shows the athlete, and that none of it ever becomes an effort.

## Requirements

### Requirement: Live segments follow segment matching
Record SHALL load and match segments only while the athlete's segment matching choice (`actor.segmentPrefs`) is on, as last read on this device. With matching off, or never chosen, Record SHALL load none and show no segment.

#### Scenario: Matching off
- **GIVEN** alice turned segment matching off
- **WHEN** she records a ride over a segment she has ridden before
- **THEN** Record shows no segment card, no Segments group and no Segment done card, and fetches no segments

#### Scenario: Turned back on
- **GIVEN** alice turns segment matching on in Settings
- **WHEN** she next opens Record
- **THEN** segments near her are loaded and matched

### Requirement: Record loads the live segments near the athlete
From Ready, once there's a fix and a sport that can match segments, Record SHALL load the segments the AppView would match for that sport's group: proposed or active, not lifts or tracks, the ones the athlete may find by searching. It SHALL cover at least 1 km around the athlete's position in every direction, loading more as the athlete moves.

#### Scenario: Ride near home
- **GIVEN** alice is on Ready with Ride chosen and a fix
- **WHEN** segments of the ride group run within 1 km of her
- **THEN** they are loaded, and run and hike segments are not

#### Scenario: Sport without segments
- **WHEN** alice chooses a sport that matches no segment group
- **THEN** no segments are loaded or shown

#### Scenario: Riding out of the area
- **WHEN** alice rides 6 km from where she started
- **THEN** the segments within 1 km of where she is now are loaded

#### Scenario: Running track nearby
- **GIVEN** alice is on Ready with Run chosen beside a running track
- **WHEN** the track and a run segment are within 1 km of her
- **THEN** only the run segment is loaded

### Requirement: Loaded segments carry the athlete's best
Each loaded segment SHALL carry the athlete's own fastest effort on it as the AppView serves it to them when loaded, or none. Record SHALL NOT load anyone else's time.

#### Scenario: Best on a segment
- **GIVEN** alice's fastest effort the AppView serves her on Corner Canyon Climb is 6:43
- **WHEN** the segment is loaded
- **THEN** Record compares her with 6:43 on it

#### Scenario: Never ridden
- **WHEN** a loaded segment has no effort of alice's
- **THEN** Record shows no comparison for it

### Requirement: Loaded segments are kept on the device for 7 days
Loaded segments SHALL be kept on the device, for the signed-in account only, for 7 days after they were loaded. Without a connection Record SHALL use what is kept for the area. An area loaded in the last day SHALL NOT be loaded again. Kept segments older than 7 days SHALL be deleted.

#### Scenario: No signal at the trailhead
- **GIVEN** alice's phone loaded the segments around a trailhead 3 days ago
- **WHEN** she records there without a connection
- **THEN** Record matches those segments

#### Scenario: Stale area
- **GIVEN** segments around a trailhead were loaded 8 days ago
- **WHEN** alice records there without a connection
- **THEN** Record has no segments there and shows none

#### Scenario: Another account
- **WHEN** bob signs in on alice's phone and records where alice loaded segments
- **THEN** Record uses none of alice's kept segments or bests

### Requirement: A live segment is timed by the AppView's pass rules
Record SHALL match the recorded track with the same rules the AppView uses for efforts (`segments/segment-efforts`): the start and end circles and corridor for the segment's group and kind, crossing times at its start and end lines, and stops at either end not timed. It SHALL match the track as its segment track would hold it, without what the athlete's privacy zones hide.

#### Scenario: Live time agrees
- **WHEN** alice finishes Corner Canyon Climb and Record shows 6:31
- **THEN** the effort the AppView gives her for that pass after upload is 6:31, give or take a second

#### Scenario: Through a privacy zone
- **GIVEN** a segment's line runs through alice's privacy zone
- **WHEN** she rides it
- **THEN** Record shows it neither as live nor as done

### Requirement: Record shows the segment the athlete is on
While the athlete is on a segment, Record SHALL show its card in the sheet: its name, how far along out of its length, the time since its start, and the gap to their best estimated at that point by distance, or the distance to go without a best. With more than one, it SHALL show the one with the least distance to go. Its line SHALL be amber on the map.

#### Scenario: On a segment
- **GIVEN** alice's best on Corner Canyon Climb (2.0 km) is 6:43
- **WHEN** she is 1.2 km into it after 4:02
- **THEN** the card shows "1.2 of 2.0 km", 4:02 elapsed, and −0:00 vs her best estimated at 1.2 km, and the segment is amber on the map

#### Scenario: Leaving the line
- **WHEN** alice turns off the segment's line beyond its corridor
- **THEN** the card goes and nothing is listed as done

#### Scenario: Two at once
- **WHEN** alice is on a long climb and a short one inside it
- **THEN** the card shows the one with less distance to go

### Requirement: Record says when a segment is done
When a segment is finished while Record is on screen, Record SHALL show a Segment done card for a few seconds: the time leading, the name, and how it compares with the athlete's best (faster, slower or equal by the seconds between), or nothing to compare without one.

#### Scenario: Faster than best
- **GIVEN** alice's best on Corner Canyon Climb is 6:43
- **WHEN** she finishes it in 6:31 with Record on screen
- **THEN** "Segment done", 6:31, Corner Canyon Climb and "12 s faster than your best" show, and go after a few seconds

#### Scenario: Screen off
- **WHEN** alice finishes a segment with the phone in her pocket and the screen off
- **THEN** no Segment done card shows when she next looks, and the segment is in the Segments group

### Requirement: The sheet pulled up lists the ride's segments
With the sheet up, Record SHALL show a Segments group: the card of the segment the athlete is on, then each segment done on this ride, newest first, with its time and how it compares with their best. A segment done twice SHALL be listed twice. Without any, the group SHALL NOT show.

#### Scenario: Two done and one live
- **WHEN** alice has done Lower Rush and Clark's to Ann's and is on Corner Canyon Climb, and pulls the sheet up
- **THEN** Segments shows Corner Canyon Climb's card, then Clark's to Ann's and Lower Rush with their times

#### Scenario: Recovered recording
- **WHEN** the app stopped mid-ride and alice resumes the recording
- **THEN** the segments done before it stopped are listed again

### Requirement: Live results stay on the phone
Record SHALL NOT write, upload or publish a live result: no effort, record or other trace of a live segment beyond the kept segments themselves. The saved activity SHALL be what it would be without live segments.

#### Scenario: Saved ride
- **WHEN** alice saves a ride on which Record showed three segments done
- **THEN** the activity, its details and its segment track are the same as without live segments, and her efforts come only from the AppView's matching
