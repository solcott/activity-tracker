# dive-sites/site-creation Specification

## Purpose

How an athlete publishes a dive site from one of their own dives in the app, keeping the site's point outside their privacy zones.

## Requirements

### Requirement: Sites are created from one's own dives
The app SHALL offer to create a site only on the signed-in athlete's own dive that has a track position and no visit to a live site. The site's centre SHALL be the dive's entry position. A track that can't be read SHALL make creation say it couldn't load the position and offer to try again.

#### Scenario: Own dive at a new place
- **WHEN** an athlete opens their own dive that has an entry position and no site
- **THEN** the app offers to create a site from it

#### Scenario: Dive already at a site
- **WHEN** an athlete opens their own dive that visits an active site
- **THEN** the app doesn't offer to create a site

### Requirement: A site's centre stays outside the athlete's privacy zones
The app SHALL NOT offer creation when the entry position lies inside one of the athlete's privacy zones or within their hidden start distance, and SHALL say why. It SHALL NOT offer creation while it can't read the zones.

#### Scenario: Entry inside a zone
- **WHEN** an athlete's shore dive starts inside their home privacy zone
- **THEN** creation isn't offered, and the app says the entry is inside a privacy zone

### Requirement: The athlete names the site and chooses its radius
The athlete SHALL give the site a name of at most 100 graphemes and choose a radius between 25 m and 500 m, 100 m by default, seeing it on a map. The app SHALL prefill the name from the dive's own site name, if any.

#### Scenario: Prefilled name
- **WHEN** an athlete creates a site from a dive whose logbook named the site "Ras Mohammed"
- **THEN** the name field starts as "Ras Mohammed"

### Requirement: Duplicates and the allowance are checked first
Before publishing, the app SHALL warn that the site's position and name will be public, then ask `feed.checkDiveSite`. When the position duplicates a site it SHALL show that site and not publish; when no allowance is left it SHALL say so and not publish; when the check fails it SHALL not publish and let the athlete retry.

#### Scenario: Duplicate found
- **WHEN** the check returns an active site 20 m away
- **THEN** the app shows that site, lets the athlete open it, and doesn't publish

### Requirement: A created site is queued like other writes
Publishing SHALL queue the `feed.diveSite`, with `source` `athlete` and `license` `CC0-1.0`, through the outbox, naming its source dive only when the dive and its Map category are both Public. The app SHALL return to the dive and confirm the site will appear once processed.

#### Scenario: Site from an Only me dive
- **WHEN** an athlete publishes a site from an Only me dive
- **THEN** the queued record names no source dive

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
