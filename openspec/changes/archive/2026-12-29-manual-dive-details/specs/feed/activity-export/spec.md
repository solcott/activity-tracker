# Spec Delta

## MODIFIED Requirements

### Requirement: Formats offered follow the data stored
Export SHALL offer GPX when the activity has a stored track of at least two points, and TCX and FIT when it has a stored track or streams. A dive SHALL also offer UDDF whenever it offers TCX; no other activity SHALL offer UDDF. An activity with a stored or queued original file SHALL also offer it, first. An activity with none of these SHALL NOT offer Export, except a typed dive.

#### Scenario: Outdoor GPS activity
- **WHEN** an athlete exports an activity with a track and streams
- **THEN** GPX, TCX and FIT are offered

#### Scenario: Indoor activity with streams
- **WHEN** an athlete exports an indoor ride with heart rate and power streams and no track
- **THEN** TCX and FIT are offered, and GPX is not

#### Scenario: Manual entry
- **WHEN** an athlete opens their own manual entry with no track and no streams
- **THEN** no Export is offered

#### Scenario: Dive with a depth profile
- **WHEN** an athlete exports a dive with depth streams and an entry and exit track
- **THEN** GPX, TCX, FIT and UDDF are offered

#### Scenario: Dive with streams and no track
- **WHEN** an athlete exports a dive with depth streams and no stored track
- **THEN** TCX, FIT and UDDF are offered, and GPX is not

#### Scenario: Run
- **WHEN** an athlete exports a run with a track and streams
- **THEN** UDDF is not offered

#### Scenario: Imported activity
- **WHEN** an athlete exports a ride imported from a FIT file
- **THEN** the original file is offered first, then GPX, TCX and FIT

#### Scenario: Imported file with only a summary
- **WHEN** an athlete opens their own activity imported from a file that gave neither a track nor streams
- **THEN** Export is offered, with only the original file

#### Scenario: Recorded in the app
- **WHEN** an athlete exports a run they recorded in the app
- **THEN** no original file is offered

## ADDED Requirements

### Requirement: A typed dive offers UDDF and FIT
A dive with neither a track nor streams SHALL offer UDDF and FIT alone when its record holds a dive figure other than its site.

#### Scenario: Typed dive
- **WHEN** an athlete opens their own typed dive with a max depth and a tank
- **THEN** Export offers UDDF and FIT, and neither GPX nor TCX

#### Scenario: Typed dive with only a site
- **WHEN** an athlete opens their own typed dive with a site name and no other dive figure
- **THEN** no Export is offered

### Requirement: A typed dive exports without a profile
A UDDF or FIT export of a dive with no samples SHALL hold the dive's start, duration, summary, gases and tanks and no depth profile, and SHALL NOT invent one. Importing the UDDF SHALL give back the same figures, gases and tanks, except bottom time, water type and air use, which it leaves out. Importing the FIT SHALL give back the same figures, gases and tank pressures, with the temperature in whole degrees and without the site, visibility, air use and each tank's size and gas.

#### Scenario: Round trip of a typed dive
- **WHEN** an athlete exports as UDDF a typed dive with a max depth of 30.2 m, visibility of 25 m and two tanks, and imports the file
- **THEN** the imported dive has the same start, duration, depth, visibility, gases and tanks, and no depth chart

#### Scenario: Typed dive as FIT
- **WHEN** an athlete exports a typed dive as FIT
- **THEN** the file passes Garmin's FIT SDK integrity check and holds the dive summary, gases and tanks, and no records
