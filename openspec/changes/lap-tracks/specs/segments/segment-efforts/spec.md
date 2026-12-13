# Spec Delta

## MODIFIED Requirements

### Requirement: An athlete's efforts on a segment are listed
`feed.getSegmentEfforts` SHALL list one athlete's efforts on a segment that the viewer may see, fastest first, with a cursor; on a ranked track by best lap, and on any other track newest first. Each SHALL name the activity it came from, its elapsed time, and the activity's date, and a track effort its laps and best lap as `segments/lap-tracks` serves them.

#### Scenario: Own history
- **WHEN** an athlete opens a segment they've run five times
- **THEN** they see all five efforts, fastest first

#### Scenario: Another athlete's efforts
- **WHEN** a viewer asks for a stranger's efforts on a segment, and two of the stranger's three efforts are on Public activities
- **THEN** they see those two only

#### Scenario: Sessions on a short track
- **WHEN** an athlete opens a 400 m running track they've run on three days
- **THEN** they see the three sessions, newest first, each with its laps and time on the track

## ADDED Requirements

### Requirement: A track gives one effort per activity
Unlike other segments, a `track` SHALL give an activity at most one effort, from its laps or its time on the track (`segments/lap-tracks`), however many times it goes round.

#### Scenario: Laps of a track
- **WHEN** a ride does 12 laps of a cycle circuit of kind `track`
- **THEN** the ride gets one effort on it, with 12 laps

### Requirement: Track efforts stay out of the segments section
The activity page's segments section SHALL leave out efforts on tracks, which show only in the Tracks card (`segments/lap-tracks`).

#### Scenario: Track session only
- **WHEN** a viewer opens a run whose only effort is on a running track
- **THEN** the page shows no segments section, and the track in its Tracks card
