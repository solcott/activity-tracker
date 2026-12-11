# Spec Delta

## MODIFIED Requirements

### Requirement: A mapping may declare a live status field
A mapped dataset's mapping MAY name a status field, who sets it (at most 100 graphemes, such as "Draper City"), the land manager's organization DID, a table from its values to `open`, `closed` or `unknown`, and a poll interval between 5 minutes and 24 hours. Values SHALL be matched ignoring case and surrounding spaces. A value the table doesn't list, and a blank, SHALL be `unknown`.

#### Scenario: Draper's condition
- **WHEN** Draper's mapping names `Condition`, set by "Draper City", with `Open` as `open`, `Closed` as `closed` and `Not City Maintained` as `unknown`, every 15 minutes
- **THEN** a Draper feature whose `Condition` is `Closed` is `closed`

#### Scenario: Unlisted value
- **WHEN** a Draper feature's `Condition` reads `Seasonal`
- **THEN** it is `unknown`

#### Scenario: Interval out of range
- **WHEN** a mapping asks for a status poll every minute
- **THEN** the AppView refuses that dataset's status at startup, logs why, and polls its other datasets

#### Scenario: Mapping names its organization
- **WHEN** Draper's mapping names Draper City's organization DID
- **THEN** statuses from that dataset are attributed to that organization

### Requirement: Views carry the official status
Every segment view and path view SHALL carry `officialStatus` when it has one, holding its state (`open` or `closed`), its start when known, when the dataset was last read, and who sets it. When an approved steward or land manager has set a status (`segments/trail-updates`), the view SHALL also carry that status: its state, reopening date, when it was set, and the club. All SHALL be carried when several exist. It SHALL be public, the same for every viewer.

#### Scenario: Closed segment served
- **WHEN** a viewer opens a segment officially closed by Draper City since 08:15, last read at 09:00
- **THEN** its view carries `officialStatus` `closed`, since 08:15, checked 09:00, set by "Draper City"

#### Scenario: Signed out
- **WHEN** a signed-out viewer opens the same segment
- **THEN** its view carries the same `officialStatus`

#### Scenario: Steward status served
- **WHEN** a viewer opens a segment Draper Trail Alliance closed until May 3, with no dataset status
- **THEN** its view carries the steward's status `closed`, reopening May 3, set by Draper Trail Alliance

## ADDED Requirements

### Requirement: Official status names its organization
When a dataset's mapping names an organization DID that is a verified organization, the view's `officialStatus` SHALL carry that organization. Otherwise it SHALL carry only the plain-text name of who sets it.

#### Scenario: Dataset linked to its organization
- **WHEN** Draper's mapping names Draper City's DID and Draper City is a verified organization
- **THEN** the view's `officialStatus` carries Draper City's organization, and the app opens its page from "set by Draper City"

#### Scenario: Named organization not verified
- **WHEN** the mapping names a DID whose domain doesn't verify
- **THEN** the view carries "set by Draper City" as plain text and no organization
