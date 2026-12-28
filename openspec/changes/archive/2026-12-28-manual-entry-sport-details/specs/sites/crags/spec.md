## ADDED Requirements

### Requirement: The athlete's crags are listed to them alone
The AppView SHALL serve a signed-in athlete, and nobody else, up to 10 live crags they have a crag visit at, at any visibility, each with their number of visits there, most first. It SHALL NOT need an activity, and SHALL take the athlete from who is asking alone.

#### Scenario: Most visited first
- **WHEN** alice has 12 climbs at Left Flank, some Only me, and 3 at Drive-By Crag
- **THEN** she is listed Left Flank with 12 visits, then Drive-By Crag with 3

#### Scenario: Another athlete
- **WHEN** bob asks for his crags
- **THEN** none of alice's visits are counted or listed

#### Scenario: Signed out
- **WHEN** a request comes from nobody signed in
- **THEN** the AppView refuses

### Requirement: Add activity offers a Crag strip
Add activity SHALL show the Crag strip Edit activity has, for a sport that admits crags. Closed, it SHALL read the chosen crag and "your pick", or "None". Open, it SHALL list the athlete's crags, None and the search.

#### Scenario: Yesterday's climb
- **WHEN** alice opens Crag on a climb she is adding and picks Left Flank
- **THEN** the strip reads "Left Flank · your pick", and once saved, with matching on, the climb visits Left Flank

#### Scenario: Never been to a crag
- **WHEN** an athlete with no crag visits opens Crag
- **THEN** the strip offers None and Search crags only

## MODIFIED Requirements

### Requirement: The open Crag strip lists the track's crags
Open, the strip SHALL list the crags within 2 km of the activity's usable track, nearest first, each with how it relates to the track ("Most of your track · 40 m", "On your track · 310 m"), marking the track's choice when there's no pick, then None, then a search finding any crag by name. With no such crag it SHALL list the athlete's own crags under "Your crags", most visited first with their visits, in their place.

#### Scenario: No GPS
- **WHEN** the owner, who has climbed at Left Flank 12 times, opens Crag on a climb with no track
- **THEN** the strip lists Left Flank ("12 visits") under Your crags, then None and Search crags

#### Scenario: A track with crags
- **WHEN** the owner opens Crag on a climb whose track passed Drive-By Crag
- **THEN** the strip lists the track's crags and no Your crags
