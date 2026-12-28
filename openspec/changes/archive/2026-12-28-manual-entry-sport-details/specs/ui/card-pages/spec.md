## MODIFIED Requirements

### Requirement: One activity form
Saving a recording, adding an activity by hand and importing one file SHALL use one activity form. In order: a card of the map and figures (figures only with no route); a card of the sport and the strips it brings; the photos, with a way to add one up to the activity's limit; then strips for the title and description, the gear and who sees it. Each strip SHALL summarise its value on one line. The same details SHALL be in the same place in each.

#### Scenario: Adding a ride by hand
- **WHEN** an athlete adds a ride by hand
- **THEN** the form shows the ride's figures, a card with the sport alone, Photos with Add, and the title and description, gear and who sees it strips

#### Scenario: Adding a climb by hand
- **WHEN** an athlete adds a climb by hand
- **THEN** Crag, Routes and Venue are in the sport's card, above Photos

#### Scenario: Importing a file
- **WHEN** an athlete imports one ride file
- **THEN** the form shows the same anatomy with the ride's map, under a note of the file and device it came from

#### Scenario: Importing a dive
- **WHEN** an athlete imports one dive from a dive computer
- **THEN** Dive site is a strip of its own under the sport, and not in Title and description
