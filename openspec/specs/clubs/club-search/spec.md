# clubs/club-search Specification

## Purpose

Defines how athletes find clubs: which clubs search lists to whom, how it matches and filters, and how results are ordered.

## Requirements

### Requirement: Only public clubs are listed
`club.searchClubs` SHALL list only clubs that are Public: `meta` readable by anyone and the club profile not `unlisted`. It SHALL NOT list:
- unlisted, private, limited or unavailable clubs
- clubs taken down by a label
- clubs a block separates from the viewer: with the club's account or any of its owners

A viewer's own clubs SHALL be listed in My clubs, not added to search results.

#### Scenario: Unlisted
- **WHEN** a search matches an unlisted club's name exactly
- **THEN** the club isn't in the results

#### Scenario: Block
- **WHEN** one of a club's owners has blocked the viewer
- **THEN** that club is left out of the viewer's results

### Requirement: Matching and filters
Search SHALL match a query against club names and handles, ignoring case and accents. It SHALL filter by one or more sport groups, and SHALL be able to rank by distance from a point. Without a query, it SHALL list clubs near the point, or failing that the largest clubs. Results SHALL be paged.

#### Scenario: Near me, ride
- **WHEN** an athlete in Salt Lake City filters Ride with Near me and no query
- **THEN** results are public ride clubs ordered nearest first

### Requirement: Results carry what a row shows
Each result SHALL carry:
- the club's avatar, name and handle
- its sports and place
- its distance, when ranked by distance
- its member count
- its join policy

#### Scenario: Row
- **WHEN** a result is an approval club 4 km away with 37 members
- **THEN** its row shows those facts and no Join button

### Requirement: Search is the Clubs tab's Discover view
Club search SHALL be drawn as the Clubs tab's Discover view, and also as a page of its own for links to it, with one presenter for both. It SHALL show the field, choice chips for Near me and each sport group, then the results under a heading with their count: "Near you" with Near me and no query, else "Clubs". Near me SHALL start on when the app knows where the athlete goes. Each result SHALL be a club row that opens the club, with no join button.

#### Scenario: Discover with no query
- **WHEN** an athlete in Draper opens Discover
- **THEN** Near me is on, and nearby public clubs list under "Near you" with their distance

#### Scenario: Typing a query
- **WHEN** the athlete types "nordic"
- **THEN** the results list under "Clubs" with their count, replacing Near you
