# Spec Delta

## MODIFIED Requirements

### Requirement: Optional figures
Add activity SHALL offer distance, elevation gain and temperature, and, under More figures, average and max heart rate, average power and calories. All SHALL be optional, and an empty one SHALL store nothing. A distance or elevation gain of 0 SHALL store nothing. For a dive, the temperature SHALL be the Dive strip's water temperature instead, and distance and elevation gain SHALL be left out while empty (`feed/dive-editor`).

#### Scenario: Gym bike
- **WHEN** alice opens More figures on a 40-minute indoor ride and enters 142 average heart rate and 380 calories
- **THEN** the saved ride shows both, and no distance, elevation or power

#### Scenario: Left closed
- **WHEN** alice saves without opening More figures
- **THEN** the activity has no heart rate, power or calories

#### Scenario: Temperature typed before the sport
- **WHEN** alice enters a temperature of 26 °C and then picks a dive as the sport
- **THEN** the Dive strip's water temperature reads 26, and the figures no longer show a temperature

#### Scenario: Distance on a dive
- **WHEN** alice enters a distance of 0.4 km and then picks a dive
- **THEN** the distance stays in the figures, and elevation gain is left out

### Requirement: Add activity offers what the sport brings
Add activity SHALL offer, in one card with Sport and under the rules Edit activity follows: Crag for a climb, Routes for a climb that isn't indoors, Venue for a sport some venue facility admits, Dive site and Dive for a dive, and Sets for a workout. All SHALL be optional. A sport that brings none SHALL show Sport alone.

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
