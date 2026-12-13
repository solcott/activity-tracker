# sites/site-creation Specification

## Purpose

How an athlete publishes a dive site from one of their own dives in the app, keeping the site's point outside their privacy zones.

## Requirements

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

### Requirement: Duplicates and the allowance are checked first
Before publishing, the app SHALL warn that the site's position and name will be public, then ask `feed.checkSite`. When the position duplicates a site it SHALL show that site and not publish; when no allowance is left it SHALL say so and not publish; when the check fails it SHALL not publish and let the athlete retry.

#### Scenario: Duplicate found
- **WHEN** the check returns an active site 20 m away
- **THEN** the app shows that site, lets the athlete open it, and doesn't publish

### Requirement: A created site is queued like other writes
Publishing SHALL queue a `feed.site` of the kind being created, with `source` `athlete` and `license` `CC0-1.0`, through the outbox, naming its source activity only when the activity and its Map category are both Public. The app SHALL return to the activity and confirm the site will appear once processed.

#### Scenario: Site from an Only me dive
- **WHEN** an athlete publishes a site from an Only me dive
- **THEN** the queued record names no source dive

#### Scenario: Spot from a swim
- **WHEN** an athlete publishes a spot from a Public open-water swim whose Map is Public
- **THEN** the queued record is of kind `swim` and names the swim as its source

### Requirement: Creating a site is native on iOS
On iOS creating a dive site SHALL be drawn natively as the shared form is: the site's outline on a map with no start or end marked, the Radius, Name and Who sees it strips as disclosure rows, the notices above them, and Publish in the bottom bar, enabled only when a named site can be made and nothing is pending, with progress while publishing. When no site can be made from the dive it SHALL say why instead. Its loading SHALL follow `ui/content-loading`.

#### Scenario: Moving the radius
- **WHEN** alice drags the radius slider to 200 m
- **THEN** the Radius strip reads 200 m and the outline on the map grows

#### Scenario: Inside a privacy zone
- **WHEN** the dive's entry lies inside one of alice's privacy zones
- **THEN** the page says so and offers no form

### Requirement: The site form is strips with a publish bar
On Android, iOS and desktop the form SHALL show the site's ring on a map in a card, then strips for Radius (open at first, with its slider), Name and Who sees it, and a bar at the bottom (wide, atop a pane beside the map) saying what Publish will make public, with the one Publish. Duplicates, the allowance reached and a failed check or publish SHALL sit above the strips; the top bar SHALL keep only Back.

#### Scenario: Ready to publish
- **WHEN** alice has named the site Ras Mohammed
- **THEN** the bar reads "Publishes the site" over "Ring, centre, name · for anyone to reuse", with Publish available

#### Scenario: Not named
- **WHEN** the name is empty
- **THEN** Publish is unavailable and the bar says to name the site
