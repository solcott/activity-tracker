# segments/official-trail-status Specification

## Purpose

Shows riders whether a trail's land manager says it is open or closed right now, read live from the manager's published layer and never shown once that feed goes quiet.

## Requirements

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

### Requirement: The AppView polls status-bearing datasets
The AppView SHALL poll each status-bearing dataset in its configured datasets directory once per its interval, with one request (or one per page) asking only for each feature's key and status field, no geometry. On a failed poll it SHALL back off, doubling the wait up to 4 intervals, and keep the states it last read. Without a configured directory it SHALL poll nothing.

#### Scenario: Poll Draper
- **WHEN** Draper's dataset is configured with a 15-minute interval
- **THEN** the AppView reads every Draper feature's `ID` and `Condition` once every 15 minutes, without geometry

#### Scenario: Service down
- **WHEN** Draper's layer returns errors for an hour
- **THEN** the AppView retries after 30 and then 60 minutes, and keeps the states it last read

### Requirement: The AppView keeps when each feature's state changed
For each polled feature the AppView SHALL keep its current state, when a poll first saw that state, and when its dataset was last read successfully. A feature missing from a successful poll SHALL become `unknown`. These SHALL be stored only in the AppView, never in a repo or space.

#### Scenario: Closed after rain
- **WHEN** Oak Vista Trail reads `Open` at 08:00 and `Closed` at 08:15
- **THEN** its state is `closed` since 08:15

#### Scenario: First poll
- **WHEN** the AppView first polls Draper and Oak Vista Trail reads `Closed`
- **THEN** its state is `closed` with no known start

### Requirement: A segment or path's status comes from the features it lies along
A segment or path SHALL be officially `closed` when any feature its record lies along is `closed`, and officially `open` when every one of them is `open`. Otherwise, and when its record lies along no status-bearing feature, it SHALL have no official status. Only the segment importer's records' features count.

#### Scenario: One closed stretch
- **WHEN** a segment lies along Draper features `TC_5`, which is `open`, and `TC_7`, which is `closed`
- **THEN** it is officially `closed`

#### Scenario: Not city maintained
- **WHEN** a segment lies along a feature that is `unknown` and one that is `open`
- **THEN** it has no official status

#### Scenario: Athlete's segment
- **WHEN** an athlete's own `feed.segment` names Draper features
- **THEN** it has no official status

### Requirement: A segment or path's status has a start
A closed segment or path's start SHALL be the earliest start among its closed features, and an open one's the latest start among its features. A feature whose state predates the first poll has an unknown start, which makes a closed start unknown and is passed over for an open one.

#### Scenario: Closed start
- **WHEN** a segment lies along `TC_5`, closed since 07:00, and `TC_7`, closed since 08:15
- **THEN** it is officially `closed` since 07:00

#### Scenario: Open start
- **WHEN** a segment lies along `TC_5`, open since before the first poll, and `TC_7`, open since 10:00
- **THEN** it is officially `open` since 10:00

### Requirement: A stale feed shows no status
A segment or path SHALL have no official status while any dataset its status comes from has not been read successfully for three of its intervals.

#### Scenario: Feed gone quiet
- **WHEN** Draper's layer has failed every poll for 50 minutes on a 15-minute interval
- **THEN** no Draper-derived segment or path view carries an official status

#### Scenario: Feed back
- **WHEN** a poll of Draper succeeds again
- **THEN** its segments' and paths' official statuses are served again from that poll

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

### Requirement: Official status names its organization
When a dataset's mapping names an organization DID that is a verified organization, the view's `officialStatus` SHALL carry that organization. Otherwise it SHALL carry only the plain-text name of who sets it.

#### Scenario: Dataset linked to its organization
- **WHEN** Draper's mapping names Draper City's DID and Draper City is a verified organization
- **THEN** the view's `officialStatus` carries Draper City's organization, and the app opens its page from "set by Draper City"

#### Scenario: Named organization not verified
- **WHEN** the mapping names a DID whose domain doesn't verify
- **THEN** the view carries "set by Draper City" as plain text and no organization
