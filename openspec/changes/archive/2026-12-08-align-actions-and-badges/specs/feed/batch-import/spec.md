## ADDED Requirements

### Requirement: Choose files leads the import screen
Before any file is picked, Import activity SHALL show Choose files as the screen's one filled button, with the formats it reads as the explanation under it. Once files are picked, Choose other files SHALL be an outlined button, so Save stays the screen's one filled action.

#### Scenario: Opening Import activity
- **WHEN** alice opens Import activity from the feed
- **THEN** Choose files is a filled button at the top, with the list of formats under it

#### Scenario: After picking
- **WHEN** alice has picked a GPX file and its form shows
- **THEN** Choose other files is outlined and Save is the only filled action
