# Spec Delta

## ADDED Requirements

### Requirement: Heart rate figures in the tiles
The figures a tile can show SHALL include heart rate, average heart rate, maximum heart rate and the current lap's heart rate. A heart rate tile without a current reading SHALL show a dash.

#### Scenario: Choosing a heart rate tile
- **WHEN** alice chooses average heart rate for a run tile
- **THEN** that tile shows her average heart rate so far on her runs

#### Scenario: No reading
- **WHEN** alice's strap is lost during a run with a heart rate tile
- **THEN** the tile shows a dash until it reads again

### Requirement: A connected sensor shows in the default tiles
While a heart rate sensor is connected, a sport showing its default figures SHALL show heart rate in place of maximum speed. A sport whose tiles the athlete chose SHALL keep them.

#### Scenario: First ride with a strap
- **GIVEN** alice never chose tiles for rides
- **WHEN** she records a ride with her strap connected
- **THEN** a tile shows her heart rate where maximum speed was

#### Scenario: Chosen tiles stay
- **GIVEN** alice chose her run tiles without heart rate
- **WHEN** she records a run with her strap connected
- **THEN** her tiles stay as she chose them, and the pill shows her heart rate
