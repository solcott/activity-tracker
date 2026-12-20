# Spec Delta

## ADDED Requirements

### Requirement: A card's photos are announced by their descriptions
Each photo in an activity card's mosaic SHALL be read by a screen reader by its description, or, without one, by its place among the activity's photos and the activity's title ("Photo 1 of 3 of Morning ride"). The tile showing how many more photos there are SHALL add that count after its label.

#### Scenario: Described card photo
- **WHEN** a screen reader reaches the first photo on alice's ride card, described "Summit cairn at dusk"
- **THEN** it reads "Summit cairn at dusk"

#### Scenario: Last tile
- **WHEN** it reaches the second photo of four, which shows "+2", with no description
- **THEN** it reads "Photo 2 of 4 of Morning ride" and then that there are 2 more
