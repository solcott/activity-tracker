# Spec Delta

## ADDED Requirements

### Requirement: A spot report's note may mention people and places
The note on a spot report SHALL take mentions and show them as a crag report's does (`sites/crags`): stored in the report and public with it, links in the list of reports, and coloured on the Conditions card.

#### Scenario: A note that names another spot
- **WHEN** alice reports Clean on Ala Moana Bowls with the note "Better than Canoes today", with Canoes picked from the list
- **THEN** her report holds the mention, and "Canoes" opens that spot's page from the list of reports

### Requirement: The list of a spot's reports names the water
A spot's reports SHALL be listed as a crag's are (`sites/crags`, The list of a site's reports), each with its water temperature after its tags, in the viewer's units.

#### Scenario: Water temperature
- **WHEN** alice's report on Ala Moana Bowls names Clean and 16.0 °C, and a viewer who uses miles lists its reports
- **THEN** her report reads "Clean, Water 61 °F"
