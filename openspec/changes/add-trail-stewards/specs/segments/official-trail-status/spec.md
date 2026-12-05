## MODIFIED Requirements

### Requirement: Views carry the official status
Every segment view and path view SHALL carry `officialStatus` when it has one, holding its state (`open` or `closed`), its start when known, when the dataset was last read, and who sets it. When an approved steward has set a status (`segments/trail-updates`), the view SHALL also carry the steward's status: its state, reopening date, when it was set, and the club. Both SHALL be carried when both exist. It SHALL be public, the same for every viewer.

#### Scenario: Closed segment served
- **WHEN** a viewer opens a segment officially closed by Draper City since 08:15, last read at 09:00
- **THEN** its view carries `officialStatus` `closed`, since 08:15, checked 09:00, set by "Draper City"

#### Scenario: Signed out
- **WHEN** a signed-out viewer opens the same segment
- **THEN** its view carries the same `officialStatus`

#### Scenario: Steward status served
- **WHEN** a viewer opens a segment Draper Trail Alliance closed until May 3, with no dataset status
- **THEN** its view carries the steward's status `closed`, reopening May 3, set by Draper Trail Alliance
