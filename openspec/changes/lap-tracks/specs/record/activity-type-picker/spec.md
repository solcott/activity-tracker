# Spec Delta

## ADDED Requirements

### Requirement: Karting and car track days are activity types
The catalogue SHALL know Karting (`karting`) and Car track day (`carTrackDay`), each a speed sport with no sub-sports, listed under Motorsports after Motorcycle. Both SHALL be offered wherever an activity type is chosen, with their own icons, and SHALL map to the `motor` segment sport group (`segments/segment-records`).

#### Scenario: Picking karting
- **WHEN** the athlete opens the type list and searches "kart"
- **THEN** Karting is listed under Motorsports, and choosing it shows speed, not pace

#### Scenario: Motorsports in order
- **WHEN** the athlete opens the Motorsports category
- **THEN** it lists Motorcycle, Karting, Car track day, Motocross, ATV and Overland
