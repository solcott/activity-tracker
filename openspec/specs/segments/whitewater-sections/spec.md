# whitewater-sections Specification

## Purpose
Whitewater river sections as paddle paths: a named stretch of river from put-in to take-out, run downstream, linked to a public USGS flow gauge whose readings the AppView polls, keeps and serves with a trend, so a paddler can tell whether it runs today.

## Requirements

### Requirement: A section is a river path
A whitewater section SHALL be a `feed.path` of kind `river`: open to the `paddle` sport group alone and run downstream, from its put-in to its take-out. `river` SHALL be a known value of `feed.defs#pathKind`. An AppView that doesn't know a path's kind SHALL not index it, as for any kind.

#### Scenario: Section indexed
- **WHEN** the importer publishes Westwater Canyon as a path of kind `river` with sports `paddle`
- **THEN** the AppView indexes it, and its view has kind `river`

#### Scenario: Older client
- **WHEN** a client that doesn't know `river` opens Westwater Canyon
- **THEN** it shows it as a paddle trail

### Requirement: Whitewater activities match paddle segments
A whitewater activity SHALL match segments of the `paddle` group, as kayak, canoe and SUP activities do, and SHALL have its own `whitewater` board on a paddle segment.

#### Scenario: Running a section
- **WHEN** an athlete saves a whitewater activity that runs the length of Westwater Canyon's segment
- **THEN** the activity gets an effort on it, ranked on its `whitewater` board

### Requirement: A gauge mapping file links sections to gauges
The importer SHALL read a region's gauge mapping file, whose entries each name a section by its OpenStreetMap element, the USGS monitoring location that measures its flow, and optionally a runnable range (a low and a high flow in cfs or m³/s, the low below the high) with the public source it came from. An entry naming no imported section, or a range whose low isn't below its high, SHALL be refused with why, and the rest kept.

#### Scenario: Section with a range
- **WHEN** the Utah file links relation r123 (Westwater Canyon) to `USGS-09163500` with a range of 1,500 to 12,000 cfs
- **THEN** Westwater Canyon is linked to that gauge with that range

#### Scenario: Range upside down
- **WHEN** an entry's range runs from 3,000 down to 800 cfs
- **THEN** the importer refuses the range, says why, and keeps the gauge link

### Requirement: A section's record carries its gauge
A `river` path's record SHALL carry its gauge, when it has one, as the USGS monitoring location's id and its runnable range in whole litres per second, both public. Republishing a region SHALL update a changed gauge or range and remove one the file no longer gives.

#### Scenario: Range changed
- **WHEN** the operator raises Westwater Canyon's high to 14,000 cfs and republishes the region's paths
- **THEN** its record's range ends at 396,436 litres per second

### Requirement: The AppView polls linked gauges
The AppView SHALL poll each USGS gauge linked to an indexed `river` path for its latest discharge about every 15 minutes, many gauges to a request and one request at a time, and SHALL read each gauge's name when it first sees it and about daily after. It SHALL poll no gauge that no indexed path links.

#### Scenario: New section
- **WHEN** Westwater Canyon is indexed with gauge `USGS-09163500`
- **THEN** the AppView reads that gauge's name and latest flow within its next poll, and every 15 minutes after

#### Scenario: Section removed
- **WHEN** the only path linking a gauge is deleted
- **THEN** the AppView stops polling that gauge

### Requirement: A failed gauge poll backs off
On a failed or refused request the AppView SHALL keep the readings it has and wait longer before asking again, doubling the wait up to four intervals and never asking before a `Retry-After` it was given.

#### Scenario: USGS down
- **WHEN** USGS returns errors for an hour
- **THEN** the AppView retries after 30 and then 60 minutes, and serves the readings it last had

### Requirement: The AppView keeps a day of readings
The AppView SHALL keep each gauge's readings of the last 24 hours, each as its observed time and its flow in whole litres per second, and only in the AppView, never in a repo or space. It SHALL keep nothing about who looked at a section.

#### Scenario: Old reading
- **WHEN** a reading of Westwater Canyon's gauge is 25 hours old
- **THEN** the AppView no longer has it

### Requirement: Viewers never reach USGS
No query a viewer makes SHALL cause a request to USGS; only the AppView's own schedule SHALL. Clients SHALL never request USGS's data themselves.

#### Scenario: Opening a section
- **WHEN** a viewer opens Westwater Canyon
- **THEN** the AppView serves its stored reading and makes no request to USGS for it

### Requirement: A river path's view carries its flow
A `river` path's view SHALL carry, when it has a gauge, the gauge's id and name, its runnable range when known, and its latest reading's flow and observed time when there is one. `feed.getPath` SHALL also carry how many rapids lie along it. It SHALL be public, the same for every viewer, signed out included.

#### Scenario: Signed out
- **WHEN** a signed-out viewer opens Westwater Canyon, whose gauge read 137,620 litres per second 25 minutes ago
- **THEN** its view carries that flow, its observed time, the gauge's name and the range

#### Scenario: Not read yet
- **WHEN** a viewer opens a section whose gauge hasn't been read yet
- **THEN** its view carries the gauge and range and no reading

### Requirement: A reading has a trend
A path's flow SHALL carry a trend: rising when the latest reading is at least 10% above the reading nearest six hours before it, falling when at least 10% below, and steady otherwise. It SHALL have no trend with fewer than two readings in those six hours.

#### Scenario: Release from a dam
- **WHEN** the gauge read 3,960 cfs six hours ago and reads 4,860 cfs now
- **THEN** the flow is rising

#### Scenario: One reading
- **WHEN** the gauge has a single reading in the last six hours
- **THEN** the flow has no trend

### Requirement: A fresh reading in range says low, runnable or high
A section SHALL read low when its latest reading is below its range, high when above, and runnable otherwise, only when it has a range and that reading is under three hours old. Otherwise it SHALL say neither.

#### Scenario: Below the range
- **WHEN** Westwater Canyon reads 1,120 cfs 20 minutes ago, with a range of 1,500 to 12,000 cfs
- **THEN** it reads low

#### Scenario: Stale
- **WHEN** its latest reading is 7 hours old
- **THEN** it reads neither low, runnable nor high

#### Scenario: No range
- **WHEN** a section's gauge reads 4,860 cfs and its mapping gives no range
- **THEN** it reads neither
