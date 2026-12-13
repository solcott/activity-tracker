## MODIFIED Requirements

### Requirement: Sites are created from one's own dives
The app SHALL offer to create a site only on the signed-in athlete's own activity of a sport a kind athletes may create admits (a dive, a board session or an open-water swim) that has a track position and no visit to a live site of that kind. The site's centre SHALL be the dive's or swim's entry position, or for a board session the median of its track's latitudes and longitudes. A track that can't be read SHALL make creation say it couldn't load the position and offer to try again.

#### Scenario: Own dive at a new place
- **WHEN** an athlete opens their own dive that has an entry position and no site
- **THEN** the app offers to create a site from it

#### Scenario: Dive already at a site
- **WHEN** an athlete opens their own dive that visits an active site
- **THEN** the app doesn't offer to create a site

#### Scenario: Surf session at a new break
- **WHEN** an athlete creates a spot from a surf session whose positions lie around a lineup 400 m off the beach
- **THEN** the spot's centre is the median of the session's positions, in the lineup, not the beach where it started

### Requirement: A site's centre stays outside the athlete's privacy zones
The app SHALL NOT offer creation when the site's centre lies inside one of the athlete's privacy zones or within their hidden start distance of the activity's start or end, and SHALL say why. It SHALL NOT offer creation while it can't read the zones.

#### Scenario: Entry inside a zone
- **WHEN** an athlete's shore dive starts inside their home privacy zone
- **THEN** creation isn't offered, and the app says the entry is inside a privacy zone

#### Scenario: Break in front of home
- **WHEN** a surf session's median position lies 150 m from its start and the athlete hides 200 m around starts
- **THEN** creation isn't offered, and the app says the spot would show where the session starts

### Requirement: The athlete names the site and chooses its radius
The athlete SHALL give the site a name of at most 100 graphemes and choose a radius within its kind's bounds, starting at its kind's default (a dive site 25 m to 500 m from 100 m; a surf spot 50 m to 3000 m from 300 m; a swim spot 25 m to 500 m from 150 m), seeing it on a map. The app SHALL prefill the name from the dive's own site name, if any, and a surf spot's sports from the session's sport.

#### Scenario: Prefilled name
- **WHEN** an athlete creates a site from a dive whose logbook named the site "Ras Mohammed"
- **THEN** the name field starts as "Ras Mohammed"

#### Scenario: Kite spot
- **WHEN** an athlete adds a spot from a Kiteboard session
- **THEN** the radius starts at 300 m and the queued spot's sports are kite

### Requirement: A created site is queued like other writes
Publishing SHALL queue a `feed.site` of the kind being created, with `source` `athlete` and `license` `CC0-1.0`, through the outbox, naming its source activity only when the activity and its Map category are both Public. The app SHALL return to the activity and confirm the site will appear once processed.

#### Scenario: Site from an Only me dive
- **WHEN** an athlete publishes a site from an Only me dive
- **THEN** the queued record names no source dive

#### Scenario: Spot from a swim
- **WHEN** an athlete publishes a spot from a Public open-water swim whose Map is Public
- **THEN** the queued record is of kind `swim` and names the swim as its source
