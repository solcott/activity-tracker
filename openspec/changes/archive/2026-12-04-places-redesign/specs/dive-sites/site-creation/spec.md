## ADDED Requirements

### Requirement: The site form is strips with a publish bar
On Android, iOS and desktop the form SHALL show the site's ring on a map in a card, then strips for Radius (open at first, with its slider), Name and Who sees it, and a bar at the bottom (wide, atop a pane beside the map) saying what Publish will make public, with the one Publish. Duplicates, the allowance reached and a failed check or publish SHALL sit above the strips; the top bar SHALL keep only Back.

#### Scenario: Ready to publish
- **WHEN** alice has named the site Ras Mohammed
- **THEN** the bar reads "Publishes the site" over "Ring, centre, name · for anyone to reuse", with Publish available

#### Scenario: Not named
- **WHEN** the name is empty
- **THEN** Publish is unavailable and the bar says to name the site

## MODIFIED Requirements

### Requirement: Creating a site is native on iOS
On iOS creating a dive site SHALL be drawn natively as the shared form is: the site's outline on a map with no start or end marked, the Radius, Name and Who sees it strips as disclosure rows, the notices above them, and Publish in the bottom bar, enabled only when a named site can be made and nothing is pending, with progress while publishing. When no site can be made from the dive it SHALL say why instead. Its loading SHALL follow `ui/content-loading`.

#### Scenario: Moving the radius
- **WHEN** alice drags the radius slider to 200 m
- **THEN** the Radius strip reads 200 m and the outline on the map grows

#### Scenario: Inside a privacy zone
- **WHEN** the dive's entry lies inside one of alice's privacy zones
- **THEN** the page says so and offers no form
