## ADDED Requirements

### Requirement: Add activity offers what the sport brings
Add activity SHALL offer, in one card with Sport and under the rules Edit activity follows: Crag for a climb, Routes for a climb that isn't indoors, Venue for a sport some venue facility admits, Dive site for a dive, and Sets for a workout. All SHALL be optional. A sport that brings none SHALL show Sport alone.

#### Scenario: A climb
- **WHEN** alice picks Climb in Add activity
- **THEN** Crag, Routes and Venue appear under Sport, each reading "None"

#### Scenario: An indoor climb
- **WHEN** alice picks Indoor Climb
- **THEN** the card offers Crag and Venue, and no Routes

#### Scenario: A pool swim
- **WHEN** alice picks a pool swim
- **THEN** the card offers Venue

#### Scenario: A dive
- **WHEN** alice picks a dive and enters "Ginnie Springs" as its site
- **THEN** the saved dive's page names Ginnie Springs

#### Scenario: A run
- **WHEN** alice picks Trail Run
- **THEN** the card holds Sport alone

### Requirement: Changing the sport keeps what was picked
Changing the sport SHALL hide the strips the new one doesn't bring and SHALL NOT save what they held. Changing back before saving SHALL show them as they were.

#### Scenario: Changed and changed back
- **WHEN** alice picks Left Flank on a climb, changes the sport to Hike, then back to Climb
- **THEN** Crag reads "Left Flank · your pick"

#### Scenario: Saved as another sport
- **WHEN** alice picks Left Flank, changes the sport to Hike and saves
- **THEN** the hike has no crag, and Who sees it had stopped offering Map

### Requirement: Places and routes are saved with the entry
Saving SHALL store the crag, venue, routes and dive site with the activity, the crag and venue at Map's visibility and the routes at Ticks'. Picking the first one in a category SHALL offer that category under Who sees it, starting from the athlete's default. None SHALL store no pick.

#### Scenario: Private map
- **WHEN** alice, whose Map default is Only me, adds a Public climb at Left Flank with no routes
- **THEN** Who sees it offers Map at Only me, and no other viewer is served the crag

#### Scenario: Saved offline
- **WHEN** alice saves a climb with a crag and two routes while offline
- **THEN** the activity, crag and routes reach her PDS once she is back online, with nothing more for her to do

### Requirement: A private map hides the crag pick, not a ticked route's crag
Map's visibility SHALL cover the crag pick and the visit it makes, not the crag a ticked route names: a route is a public record under its crag, so a tick is served with its route's crag to whoever Ticks admits (`climbing/route-ticks`).

#### Scenario: Private map with public ticks
- **WHEN** alice adds a Public climb at Left Flank with Map at Only me, Ticks at Public and a tick of Bathtub Mary
- **THEN** no other viewer is served her crag pick or her visit, and the tick still names Bathtub Mary's crag

#### Scenario: Private map and private ticks
- **WHEN** alice sets both Map and Ticks to Only me on that climb
- **THEN** no other viewer is served the crag or the route

### Requirement: Nothing typed is lost to another page
Opening another page from Add or Edit activity and coming back SHALL keep everything entered in the form, saved or not: the figures, title, description, photos, sport, places, routes, sets, gear and who sees it.

#### Scenario: Adding a missing route
- **WHEN** alice has typed a description, added two photos and set the audience to Followers, then adds a missing route and returns
- **THEN** all three are as she left them, and the new route's tick sheet is open

#### Scenario: Backing out of the route
- **WHEN** alice opens Add a missing route from Edit activity with an unsaved description, and goes back without adding one
- **THEN** her description is still there, and the save bar still counts it
