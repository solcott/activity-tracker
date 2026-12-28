## ADDED Requirements

### Requirement: Add activity offers the Routes strip
Add activity SHALL show the Routes strip and tick sheet Edit activity has, under Crag, for a climb that isn't indoors. Add route SHALL list the routes of the crag picked in the form, or open on the search alone with none picked. The ticks SHALL be saved with the activity.

#### Scenario: Logged in one go
- **WHEN** alice adds a climb at Left Flank, ticks Breakfast Burrito as a redpoint and saves
- **THEN** the climb's page shows the redpoint without her opening Edit

#### Scenario: Crag changed after ticking
- **WHEN** alice ticks a route at Left Flank, then picks Drive-By Crag
- **THEN** the tick stays, and Add route lists Drive-By Crag's routes

### Requirement: A tick waits for a route not sent yet
A tick of a route the athlete has just added SHALL be written only once the route has been, and SHALL always name the route as written. Until then the activity SHALL be saved without holding back, and its ticks SHALL follow with nothing more for the athlete to do. A route the athlete discards SHALL take its tick with it.

#### Scenario: Route added online
- **WHEN** alice adds a missing route from Add activity, ticks it and saves with a connection
- **THEN** the saved climb lists the tick

#### Scenario: Route added offline
- **WHEN** alice loses her connection before the new route is sent, and saves the climb
- **THEN** once she is back online the route, the climb and its ticks are all in her PDS

#### Scenario: Route refused
- **WHEN** her PDS refuses the new route and alice discards it
- **THEN** the climb keeps its other ticks, and that one is gone
