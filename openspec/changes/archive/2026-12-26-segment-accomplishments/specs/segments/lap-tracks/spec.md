# Spec Delta

## MODIFIED Requirements

### Requirement: A ranked track lists the viewer's best laps
On a ranked track, the efforts part SHALL list the viewer's own sessions by best lap, fastest first, each with its date, its best lap to the tenth, its lap count, Best on the fastest, PR on any other that was one (`segments/personal-marks`), badged as a segment's page badges them (`segments/segment-efforts`), and its rank when in the top 10.

#### Scenario: Two sessions on a cycle circuit
- **WHEN** an athlete with best laps of 2:58.1 (18 laps) and 3:02.4 (12 laps) opens a ranked cycle circuit
- **THEN** the efforts part lists 2:58.1 with Best first, then 3:02.4, each with its date and laps

### Requirement: A track's row on the activity page
A Tracks card row SHALL show the track's swatch, its name, and its kind with its lap count (time on the track instead for a `pump` or `bmx` track). It SHALL trail the best lap to the tenth over "best lap", on a ranked track or a circuit, and the time on the track over "on track" otherwise. A ranked track's personal mark, time gained and rank SHALL show under its name as an effort row's do (`segments/segment-efforts`).

#### Scenario: Kart session
- **WHEN** a viewer opens a karting activity with 15 laps of Thunder Kart Circuit, best 56.2
- **THEN** the row reads "Thunder Kart Circuit", "Circuit · 15 laps · 14:31 on track", and "56.2" over "best lap", with no PR or rank

#### Scenario: Running track session
- **WHEN** a viewer opens a run with 24 laps of a 400 m running track
- **THEN** the row reads "Running track · 24 laps" and trails "38:20" over "on track"
