# segments/lap-tracks Specification

## Purpose

Closed laps (running tracks, velodromes and cycle circuits, pump and BMX tracks, and motor circuits) are segments of kind `track`, imported from OpenStreetMap and published only by the segment importer. An activity gets one effort per track: its laps, its best lap and its time on the track. Long running and cycling tracks rank best laps; short tracks only count laps and time, and circuits show a best lap but are never ranked.

## Requirements

### Requirement: A lap track is a segment of kind track
A lap track SHALL be a `feed.segment` of kind `track`: a closed loop whose line starts and ends at its start line, drawn in the direction athletes go round it. It SHALL name its track type, one of `running`, `cycling`, `pump`, `bmx` or `circuit`. A `running` track SHALL be of sport group `run`; a `cycling`, `pump` or `bmx` track of `ride`; a `circuit` of `motor`. The AppView SHALL NOT index a track of any other pairing, and SHALL read an unknown or missing track type as no track.

#### Scenario: Running track
- **WHEN** the importer publishes a `run` segment of kind `track` and type `running`
- **THEN** the AppView indexes it as a running track

#### Scenario: Circuit in the ride group
- **WHEN** a `feed.segment` of kind `track` and type `circuit` names the sport group `ride`
- **THEN** the AppView doesn't index it

#### Scenario: Track without a type
- **WHEN** a `feed.segment` of kind `track` names no track type
- **THEN** the AppView doesn't index it

### Requirement: Only the importer publishes lap tracks
The AppView SHALL index a segment of kind `track` only from the account it is configured to accept as the segment importer, and SHALL drop one from any other account. An operator MAY pin a track's status or name as a run's (`segments/segment-pins`); a `duplicate` pin on a track SHALL name another track.

#### Scenario: Athlete-written track
- **WHEN** an athlete writes a `feed.segment` of kind `track` straight to their PDS
- **THEN** the AppView doesn't index it

#### Scenario: Track pinned duplicate of a run segment
- **WHEN** an operator pins a track `duplicate` of a run segment
- **THEN** the pin is refused

### Requirement: A track is ranked only when it is long enough and timed fairly
A track SHALL be ranked only when it is of type `running` or `cycling` and its computed lap length is at least the AppView's ranked-track length, 800 m unless configured otherwise. A change to that length SHALL apply when boards are next read, without rematching.

#### Scenario: Cycle circuit
- **WHEN** an athlete rides a 2.1 km `cycling` track
- **THEN** their best lap can be ranked on its leaderboard

#### Scenario: Length lowered
- **WHEN** an operator lowers the ranked-track length to 300 m
- **THEN** a 333 m `cycling` track's board lists its riders' best laps the next time it is read

### Requirement: Unranked tracks are recognised only
An effort on a track that isn't ranked (a shorter one, a `pump` or `bmx` track, any `circuit`) SHALL be recorded and listed, but never marked as the athlete's fastest, never ranked, never given a reason for not being ranked, and never on a leaderboard or Mayors board.

#### Scenario: Running track
- **WHEN** an athlete runs 24 laps of a 400 m running track
- **THEN** their effort is listed with 24 laps and no fastest mark, rank or board

#### Scenario: Long circuit
- **WHEN** a karter drives 15 laps of a 1.12 km `circuit`
- **THEN** the effort is listed with its laps and best lap, and is on no board

### Requirement: A track effort counts laps from line to line
A lap SHALL be the time from one forward crossing of a track's start line to the next, while the segment track follows the loop in order and within the segment corridor (`segments/segment-efforts`) all the way round. Each crossing SHALL be timed as an effort's start is, interpolated to the millisecond. Laps SHALL NOT span two pieces of the segment track. A lap whose average speed is above the sport group's cap SHALL still be counted but SHALL NOT be a best lap.

#### Scenario: Laps counted
- **WHEN** a ride crosses a 2.1 km cycle circuit's start line, goes round six times and leaves after the sixth crossing
- **THEN** its effort has 6 laps

#### Scenario: Cut across the infield
- **WHEN** a run leaves a 400 m track's line by more than 30 m across the infield in the middle of a lap
- **THEN** that lap isn't counted, and the laps before and after it are

#### Scenario: Wrong way round
- **WHEN** a runner goes clockwise round a counterclockwise running track
- **THEN** their activity has no effort on it

### Requirement: An activity has one effort per track
An activity SHALL have at most one effort on a track, holding its lap count, its best lap in milliseconds (the fastest counted lap within the cap), when it began (the first lap's start, in whole seconds from the activity's start) and its time on the track: for each piece of the segment track, from its first lap's start to its last lap's end, summed, in whole seconds. An activity with no counted lap SHALL have no effort on the track.

#### Scenario: One session
- **WHEN** a karter's activity has 15 laps of a circuit, the fastest 56.21 s, from 4 min to 18 min 31 s in
- **THEN** the activity has one effort on the circuit: 15 laps, best lap 56 210 ms, starting 240 s in, 871 s on the track

#### Scenario: A break between sessions
- **WHEN** a recording is paused for 20 minutes between two 10-lap sessions on the same track
- **THEN** the activity has one effort of 20 laps, its time on the track the two sessions' times added

#### Scenario: Partial lap only
- **WHEN** a ride crosses a circuit's start line and leaves the track halfway round
- **THEN** the activity has no effort on the circuit

### Requirement: Pump and BMX tracks count time on the track
On a `pump` or `bmx` track an effort SHALL count no laps and give no best lap. It SHALL be recorded when the segment track stays within the corridor of the track's line, in either direction, for at least 60 seconds of one piece; its time on the track SHALL be the time it spends within the corridor, summed over the pieces, in whole seconds, and it SHALL begin when it first enters the corridor.

#### Scenario: Pump track session
- **WHEN** a rider spends 25 minutes riding the lines of a pump track, every way round
- **THEN** their activity has one effort on it with 25 minutes on the track and no laps

#### Scenario: Riding past
- **WHEN** a ride passes along the edge of a pump track for 20 seconds
- **THEN** the activity has no effort on it

### Requirement: Short tracks never show a lap time
The AppView SHALL serve a track effort's best lap only on a ranked track or a `circuit`. On any other track it SHALL serve the lap count and time on the track only, to every viewer, the effort's own athlete included.

#### Scenario: Own running track session
- **WHEN** an athlete opens their own run with 24 laps of a 400 m track
- **THEN** the effort carries 24 laps and the time on the track, and no lap time

#### Scenario: Circuit
- **WHEN** a follower opens a karter's Public activity on a 1.12 km circuit
- **THEN** the effort carries its laps, time on the track and best lap

### Requirement: Lap tracks take no name proposals
A track SHALL take no name proposals or votes (`segments/segment-names`); its name SHALL be the record's, or an operator's pin.

#### Scenario: Proposing a name
- **WHEN** an athlete with sessions on 12 days proposes a name for a running track
- **THEN** the proposal is dropped

### Requirement: Segment views describe their track
Every segment view of a track, in full or in brief, SHALL give its track type and whether it is ranked.

#### Scenario: Short running track
- **WHEN** a viewer gets a 400 m running track's view
- **THEN** it reads kind `track`, type `running`, not ranked

### Requirement: A track's sign shows its surface
A track's page SHALL be the segment page (`segments/segment-page`) headed by its track's sign: tartan for a `running` track; asphalt with a kerb band for a `cycling` track or a `circuit`; park brown for a `pump` or `bmx` track, or the asphalt sign when it is paved. The sign's tile SHALL show a lap oval over the lap length.

#### Scenario: Running track's sign
- **WHEN** a viewer opens Highland High Track, a 400 m running track
- **THEN** the sign is tartan and its tile reads "400 m" under the lap oval

#### Scenario: Paved pump track
- **WHEN** a viewer opens a pump track whose surface is asphalt
- **THEN** the sign is the asphalt one

### Requirement: A track's sign names its kind and lap
A track sign's kicker SHALL be the track's kind, then its sport group: "Running track", "Velodrome" (a `cycling` track under the ranked-track length), "Cycle circuit", "Pump track", "BMX track" or "Circuit", then "Run", "Ride" or "Motor". Its figures SHALL be the lap, then the gain when it has one.

#### Scenario: Running track's kicker
- **WHEN** a viewer opens Highland High Track
- **THEN** the kicker reads "Running track · Run" and the figures "400 m Lap"

#### Scenario: Circuit's sign
- **WHEN** a viewer opens Miller East Course, a 3.6 km circuit with 14 m of gain
- **THEN** the sign has the kerb band and reads "Circuit · Motor", "3.60 km Lap" and "14 m Gain"

### Requirement: A ranked track lists the viewer's best laps
On a ranked track, the efforts part SHALL list the viewer's own sessions by best lap, fastest first, each with its date, its best lap to the tenth, its lap count, Best on the fastest, PR on any other that was one (`segments/personal-marks`), badged as a segment's page badges them (`segments/segment-efforts`), and its rank when in the top 10.

#### Scenario: Two sessions on a cycle circuit
- **WHEN** an athlete with best laps of 2:58.1 (18 laps) and 3:02.4 (12 laps) opens a ranked cycle circuit
- **THEN** the efforts part lists 2:58.1 with Best first, then 3:02.4, each with its date and laps

### Requirement: An unranked track lists the viewer's sessions
On an unranked track, the efforts part SHALL be headed "Your sessions" and list the viewer's own sessions newest first, each with its date, its lap count (none on a `pump` or `bmx` track) and its time on the track, with the best lap on a `circuit`, and no PR or rank.

#### Scenario: Short running track
- **WHEN** an athlete with two sessions opens a 400 m running track
- **THEN** "Your sessions" lists Dec 9 (24 laps, 38:20 on track) then Dec 2 (16 laps, 25:51)

### Requirement: An unranked track says why
An unranked track's efforts part SHALL end with one muted line: "Laps on tracks under 800 m aren't ranked: GPS can't time them fairly." on a `running` or `cycling` track, with the configured length in the viewer's units; "Circuit laps aren't ranked." on a circuit; "Pump track sessions aren't ranked." or "BMX track sessions aren't ranked." on those. The line SHALL stand alone when there are no sessions.

#### Scenario: Short-track line
- **WHEN** an athlete opens a 400 m running track with sessions on it
- **THEN** its sessions end with "Laps on tracks under 800 m aren't ranked: GPS can't time them fairly."

#### Scenario: No sessions on a circuit
- **WHEN** a viewer with no sessions opens a circuit
- **THEN** its efforts part shows only "Circuit laps aren't ranked."

### Requirement: The activity page lists its tracks
The activity page SHALL show the activity's track efforts that the viewer is given in a Tracks card after its segments, one row per track, each opening the track's page. An activity with no track efforts SHALL show no Tracks card.

#### Scenario: Track run beside segments
- **WHEN** a viewer opens a run with an effort on a canal path segment and 24 laps of a running track
- **THEN** the segments section lists the canal path, and the Tracks card lists the running track

### Requirement: A track's row on the activity page
A Tracks card row SHALL show the track's swatch, its name, and its kind with its lap count (time on the track instead for a `pump` or `bmx` track). It SHALL trail the best lap to the tenth over "best lap", on a ranked track or a circuit, and the time on the track over "on track" otherwise. A ranked track's personal mark, time gained and rank SHALL show under its name as an effort row's do (`segments/segment-efforts`).

#### Scenario: Kart session
- **WHEN** a viewer opens a karting activity with 15 laps of Thunder Kart Circuit, best 56.2
- **THEN** the row reads "Thunder Kart Circuit", "Circuit · 15 laps · 14:31 on track", and "56.2" over "best lap", with no PR or rank

#### Scenario: Running track session
- **WHEN** a viewer opens a run with 24 laps of a 400 m running track
- **THEN** the row reads "Running track · 24 laps" and trails "38:20" over "on track"

### Requirement: The track's page and card are native on iOS
On iOS the track's sign, its sessions and the activity's Tracks card SHALL be drawn natively with the system's own list and rows, in the shared page's order and words.

#### Scenario: Tracks on iOS
- **WHEN** a viewer opens the kart activity on iOS
- **THEN** a "Tracks" section lists Thunder Kart Circuit with its swatch, laps and best lap, opening the native track page

### Requirement: The viewer's best on a ranked track is their best lap
On a ranked track, the viewer's own best effort that `feed.getSegment` serves SHALL be their session with the fastest best lap, not the one with the least time on the track. A session with no counted lap SHALL come after every session with one.

#### Scenario: A short session with slower laps
- **WHEN** the viewer rode ten laps of a ranked track with a best of 56.2, and on another day two laps with a best of 1:01.0
- **THEN** `feed.getSegment` serves the ten-lap session as their best
