# Spec Delta

## ADDED Requirements

### Requirement: One activity form
Saving a recording, adding an activity by hand and importing one file SHALL use one activity form. In order: a card of the activity's map and figures (figures only when it has no route), its photos with a way to add one up to the activity's limit, then strips for the sport, the title and description, the gear and who sees it, each summarising its value on one line. The same details SHALL be in the same place in each.

#### Scenario: Adding a ride by hand
- **WHEN** an athlete adds a ride by hand
- **THEN** the form shows the ride's figures, Photos with Add, and the sport, title and description, gear and who sees it strips

#### Scenario: Importing a file
- **WHEN** an athlete imports one ride file
- **THEN** the form shows the same anatomy with the ride's map, under a note of the file and device it came from
