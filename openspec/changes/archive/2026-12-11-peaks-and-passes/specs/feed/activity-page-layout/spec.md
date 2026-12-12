# Spec Delta

## ADDED Requirements

### Requirement: Summits and passes card
An activity whose view lists summits or passes (`sites/summits`) SHALL show a Summits and passes card after its segments section, or where that section would be. It SHALL list them in the order reached as place rows: the granite swatch with the kind's glyph, the current name, a muted line of its kind and how long into the activity it was reached, and the elevation trailing as value over unit. Tapping a row SHALL open the site. With none, the card SHALL be absent.

#### Scenario: A ridge hike
- **WHEN** a viewer opens a hike whose view lists Timpanogos Saddle, reached 1h 31m in at 3,337 m, then Mount Timpanogos, 1h 52m in at 3,582 m
- **THEN** the card lists the saddle as "Pass · 1h 31m in" with 3,337 m, then the summit as "Summit · 1h 52m in" with 3,582 m

#### Scenario: No summits
- **WHEN** a viewer opens a run whose view lists no summits or passes
- **THEN** the page has no Summits and passes card

#### Scenario: Opening a summit
- **WHEN** the viewer taps Mount Timpanogos in the card
- **THEN** the summit's page opens
