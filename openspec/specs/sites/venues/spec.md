# sites/venues Specification

## Purpose

Indoor venues (climbing gyms, pools, ice rinks and indoor tracks) as sites: their import, their facilities and sports, the athlete's venue pick with its one-time location ask, and the venue page.

## Requirements

### Requirement: Venues are a site kind
`venue` SHALL be a site kind with a radius of 15 m to 500 m (60 m by default), a 40 m duplicate distance, the matcher's count of athletes to become active, 180 days to archive, and no athlete creation. Its visits SHALL come only from the athlete's pick, never from a track.

#### Scenario: Track through a venue
- **WHEN** a run's track passes through a venue's radius and the athlete picked no venue
- **THEN** the run has no venue visit

#### Scenario: Creating a venue
- **WHEN** an athlete opens Create site from a pool swim
- **THEN** the form doesn't offer kind `venue`

### Requirement: A venue carries its facilities
A venue's record SHALL list its facilities, each one of `climbing`, `bouldering`, `pool`, `iceRink` or `indoorTrack` (an open enum), one to five, and MAY carry a pool length in whole centimetres. The record SHALL be public and served whole.

#### Scenario: Rec centre record
- **WHEN** the importer publishes a centre with a 50 m pool and a rink
- **THEN** `feed.getSite` serves its record with facilities `pool` and `iceRink` and a pool length of 5000

### Requirement: A venue admits the sports its facilities admit
A venue SHALL admit an activity when one of its facilities admits the activity's sport: climbing walls and bouldering admit Climb; a pool admits Swim (Pool or no sub-sport), Water fitness and pool Dive sessions (Pool, Pool apnea); a rink admits Ice skate, Curling and Ice hockey; an indoor track admits Run (Indoor track or no sub-sport). The apps and the AppView SHALL share this table.

#### Scenario: Hockey at a rec centre
- **WHEN** an athlete picks a centre with a pool and a rink for an Ice hockey game
- **THEN** the pick is admitted

#### Scenario: Open-water swim
- **WHEN** an athlete picks a pool venue for an open-water swim
- **THEN** the pick gives no visit

### Requirement: The athlete may pick the venue
An activity of a sport some facility admits SHALL be able to carry the athlete's venue pick, a venue or none, in the Map detail category. The visit it gives SHALL be visible at the narrowest of the activity's and Map's tiers, and recomputed when the pick changes.

#### Scenario: Map narrower than the activity
- **WHEN** a Public swim's Map is Only me and the athlete picks a venue
- **THEN** the public record carries no pick, and only the athlete sees the visit

### Requirement: A picked venue gives a visit when it fits
A pick SHALL give one venue visit when the venue is live, admits the activity's sport, the athlete's segment matching is on, and, when the activity has a usable track, its centre is within 2 km of it. A pick of None, or one failing these, SHALL give no venue visit.

#### Scenario: Pool swim from a watch
- **WHEN** an athlete with matching on picks Northwest Aquatics for a pool swim with no track
- **THEN** the swim visits Northwest Aquatics

#### Scenario: Pick far from the track
- **WHEN** an athlete whose indoor-track run has a track in Salt Lake City picks a venue in Denver
- **THEN** the run has no venue visit

#### Scenario: Matching off
- **WHEN** an athlete with segment matching off picks a venue
- **THEN** the pick is saved and gives no visit until matching is on

### Requirement: A track's start only suggests a venue
When an activity's usable track starts inside a live venue's radius and the venue admits its sport, the athlete's venue list SHALL offer that venue first, marked as where the track starts. It SHALL give no visit until the athlete picks it. A start inside one of the athlete's privacy zones SHALL suggest nothing.

#### Scenario: Indoor track run with GPS
- **WHEN** the owner opens Venue on a run whose track starts inside the Olympic Oval's radius
- **THEN** the strip lists the Olympic Oval first as "Your track starts here", and the run has no venue visit until it's picked

#### Scenario: Start in a privacy zone
- **WHEN** a track's start inside a venue lies in the athlete's privacy zone
- **THEN** the strip suggests no venue

### Requirement: The athlete's venues are listed to them alone
The AppView SHALL serve, to an activity's athlete alone, up to 10 live venues they have a venue visit at, at any visibility, that admit the activity's sport, each with their number of visits there, most first, and the track-start suggestion. Any other viewer SHALL be refused. For an activity not saved yet, it SHALL serve a signed-in athlete the same list of their own venues for the sport they name, with no suggestion.

#### Scenario: Another viewer
- **WHEN** bob asks for the venues of alice's swim
- **THEN** the AppView refuses

#### Scenario: Not saved yet
- **WHEN** alice asks for her venues for a pool swim, naming no activity
- **THEN** she is served her pools with her sessions at each, no climbing gym, and nothing of anyone else's

#### Scenario: Neither named
- **WHEN** a request names neither an activity nor a sport
- **THEN** the AppView refuses it as invalid

### Requirement: Edit activity offers a Venue strip
Edit activity SHALL show a Venue strip in its About card, after Title, for an activity of a sport some facility admits, showing Map's audience on its row. Closed, it SHALL read the chosen venue and "your pick", or "None"; with segment matching off it SHALL add that it counts once matching is on. Saving SHALL name the change ("Venue") and write the pick under the Map tier.

#### Scenario: Not a venue sport
- **WHEN** the owner edits a road ride
- **THEN** there is no Venue strip

### Requirement: The open Venue strip lists your venues first
Open, the strip SHALL list inline: the track-start suggestion, Your venues with each one's facilities and session count, the Nearby row where the platform has a location, None, and a name search finding venues that admit the sport.

#### Scenario: Opening the strip
- **WHEN** the owner opens Venue on a pool swim, having swum at Northwest Aquatics 14 times and County Ice & Aquatic Center 3 times
- **THEN** the strip lists Northwest Aquatics ("Pool · 14 sessions"), County Ice & Aquatic Center, the Nearby row, None and Search venues

#### Scenario: Search by name
- **WHEN** the owner searches "momentum" from a bouldering session
- **THEN** the results list climbing venues named Momentum, and no rink of that name

### Requirement: The location is asked once and never kept
The Nearby row SHALL say what it does before any system prompt: "Find pools near you" (the sport's noun: pools, climbing gyms, rinks, tracks) over "Uses your location once to list venues. It isn't saved or shared.", with Use my location. Only tapping it SHALL ask the platform for the location. The app SHALL take one fix, ask for venues in a box 25 km each way around it rounded to about 1 km, and list them nearest first with their distance.

#### Scenario: Asking
- **WHEN** the owner taps Use my location and allows it once
- **THEN** the strip lists the pools near them under "Near you", nearest first, in the viewer's distance units

### Requirement: The location fix is never kept
The fix SHALL be kept only while the strip is open, never written to any record, queue or store or sent anywhere but the nearby query, and the AppView SHALL NOT log that query's box.

#### Scenario: Nothing kept
- **WHEN** the owner lists nearby venues, picks one and saves
- **THEN** neither the activity's records nor the outbox hold the fix

### Requirement: A refused location isn't asked again
A refusal or a missing fix SHALL leave one line, "Location is off. Search by name below.", with no second ask while the editor is open. With no venue in the box the row SHALL read "No pools mapped near you. Search by name below." Where the platform has no location (web), there SHALL be no Nearby row.

#### Scenario: Refusing
- **WHEN** the owner refuses the system prompt
- **THEN** the row reads "Location is off. Search by name below." and tapping it again asks nothing

#### Scenario: Web
- **WHEN** the owner opens Venue on the web app
- **THEN** the strip has no Nearby row

### Requirement: The venue sign
A venue's sign SHALL be the steel board (`#2C4757`, ink `#EAF1F5`, muted `#B4C8D3`, each at least 4.5:1) with faint horizontal lines, its tile the roof glyph over "Venue", the kicker "Indoor venue", the name, the facility chips, and the figures Visits, This year and Athletes, each left out when zero or unknown.

#### Scenario: A venue nobody has visited
- **WHEN** a viewer opens a newly imported venue with no visits
- **THEN** the sign shows the roof tile, "Indoor venue", the name and its chips, and no figures

### Requirement: The venue sign's facility chips
Under the name the sign SHALL show one chip per facility, in the tile's colours, with its glyph and word ("Climbing walls", "Bouldering", "Pool" or "Pool 50 m", "Ice rink", "Indoor track"), wrapping. A pool length SHALL read in yards when it is a whole number of yards.

#### Scenario: Rec centre sign
- **WHEN** a viewer opens County Ice & Aquatic Center, with a 50 m pool and a rink
- **THEN** the sign reads "Indoor venue", the name, then the chips "Pool 50 m" and "Ice rink"

#### Scenario: Yard pool
- **WHEN** a venue's pool length is 2286 cm
- **THEN** its chip reads "Pool 25 yd"

### Requirement: The venue page
The venue page SHALL show, under the sign: Your sessions here (the viewer's visits, first, latest, and their first this year) as the sheet's lead, absent when they have none; Sports here; Regulars; and the activities the viewer may see, newest first. It SHALL show no leaderboards.

#### Scenario: No sessions of one's own
- **WHEN** a viewer with no visits opens a venue
- **THEN** Sports here leads the sheet

### Requirement: Sports here narrows the page
Sports here SHALL list one row per sport with visits counted under the Regulars rule, each with its facility and count, most first. A sport choice of All and each of those sports (for two to four, filter chips on Android, desktop and web and the segmented control on iOS; a menu for more; none for one) SHALL narrow Regulars and Activities to that sport.

#### Scenario: Rec centre, hockey chosen
- **WHEN** a viewer chooses Ice hockey on County Ice & Aquatic Center
- **THEN** Regulars and Activities show only hockey games

#### Scenario: One-sport gym
- **WHEN** a viewer opens a climbing gym whose visits are all climbs
- **THEN** Sports here has one row and there is no sport choice

### Requirement: Venues in place rows
A venue SHALL show in place rows with the steel swatch holding its lead facility's glyph (a hold for climbing or bouldering, waves for a pool, a skate for a rink, an oval for an indoor track), its name, and its facilities as the line.

#### Scenario: Search results
- **WHEN** a name search lists Momentum Millcreek and Momentum Ice Arena
- **THEN** the first row's swatch holds the hold glyph over "Climbing walls · Bouldering", the second the skate over "Ice rink"

### Requirement: The venue look is native on iOS
The iOS app SHALL draw the venue sign, page, rows, Venue card, story and card line, and the Venue strip in SwiftUI with the same content and states as the Compose app, the strip as a disclosure row with an inline picker.

#### Scenario: iOS strip
- **WHEN** the owner opens Venue in Edit activity on iOS
- **THEN** the row discloses Your venues, the Nearby row, None and the search field inline

### Requirement: Add activity offers a Venue strip
Add activity SHALL show the Venue strip Edit activity has, for a sport some facility admits, with the athlete's venues, the Nearby row, None and the search, and no track-start suggestion. The Nearby row SHALL be offered whatever the entry's date, under the same rules for asking for and keeping the location.

#### Scenario: Yesterday's swim
- **WHEN** alice, who has swum at Northwest Aquatics 14 times, opens Venue on a pool swim dated yesterday
- **THEN** the strip lists Northwest Aquatics ("Pool · 14 sessions"), the Nearby row, None and Search venues, and no location is asked for

#### Scenario: Nothing kept
- **WHEN** alice taps Use my location, picks a pool near her and saves
- **THEN** neither the activity's records nor the outbox hold the location

#### Scenario: Another facility's sport
- **WHEN** alice picks a pool, then changes the sport to ice skating
- **THEN** Venue lists her rinks, and the pool isn't saved with the skate
