# Spec Delta

## ADDED Requirements

### Requirement: The site page lists what's nearby
When a site has amenities near it (`places/amenities`), its page SHALL show a card of them nearest first before the Names and About strips: "Dive centres nearby" on a dive site, "Nearby" on a summit, pass or crag. Its map SHALL draw their marks and share the card's selection. A site with none SHALL have no card, and the sheet's lead card SHALL be unchanged. iOS SHALL draw it natively.

#### Scenario: Dive site with three nearby
- **WHEN** a viewer using miles opens a dive site with dive centres 6.2 mi and 7.0 mi away and a slipway 6.8 mi away
- **THEN** a "Dive centres nearby · 3" card lists them nearest first, each trailing its distance over "mi away", before the Names and About strips

#### Scenario: Crag with a trailhead
- **WHEN** a viewer opens a crag with a trailhead and its car park within 3 km
- **THEN** a "Nearby · 2" card lists the trailhead and the parking, and the Conditions card still leads

#### Scenario: Remote site
- **WHEN** a viewer opens a dive site with no amenities within its reach
- **THEN** the page has no nearby card and lays out as before

#### Scenario: Selecting a dive centre
- **WHEN** the viewer selects a dive centre row
- **THEN** the map frames its mark and the row opens with its opening hours, phone, website, source and Directions
