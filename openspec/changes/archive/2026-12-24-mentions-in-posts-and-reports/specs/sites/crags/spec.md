# Spec Delta

## ADDED Requirements

### Requirement: A crag report's note may mention people and places
The note on a crag report SHALL take mentions (`feed/mentions`), stored in the report beside it and public with it. A note alone SHALL still not make a report.

#### Scenario: Thanking a climber
- **WHEN** alice reports Dry on Left Flank with the note "Thanks @bob.test for the brushing", with bob picked from the list
- **THEN** her report holds the note and bob's mention, and bob's Inbox lists it

#### Scenario: A note alone
- **WHEN** a crag report holds only a note that mentions bob
- **THEN** the AppView ignores it, and bob isn't told of it

### Requirement: The list of a site's reports
A crag or water spot SHALL have a page of its reports, laid out as a segment's is (`segments/trail-reports`, The reports list): newest first under "Last 14 days" with their count, then "Older" muted, a page at a time, one open at a time to its tags, note and photos with the newest open at first, and a menu offering Report and Block for others' reports and Delete for the viewer's own. A note's mentions SHALL be links there.

#### Scenario: From the card
- **WHEN** a viewer opens the Conditions title on Left Flank, which has five reports
- **THEN** the five are listed newest first, the newest open

#### Scenario: A note that names a climber
- **WHEN** a listed report's note reads "Thanks @bob.test for the brushing" with bob mentioned
- **THEN** choosing "@bob.test" there opens bob's profile

#### Scenario: Own report
- **WHEN** alice deletes her report from the list
- **THEN** it leaves the list at once

#### Scenario: A photo
- **WHEN** a viewer opens a photo on that list or on the Conditions card
- **THEN** it shows full screen with its author, age and tags, and See report opens the list at its report

### Requirement: A site's reports have links
The list of a site's reports SHALL have a link of its own, the site's followed by `/reports`, and one for each report on it. Opened at a report, it SHALL read on until that one is listed and show it open, or open as usual when it is gone.

#### Scenario: Opened at a report
- **WHEN** a link names a report on Left Flank that is on the list's third page
- **THEN** the list shows with that report open

#### Scenario: Opened at a report that is gone
- **WHEN** the report a link names has been deleted
- **THEN** the list shows as usual, with the newest open

## MODIFIED Requirements

### Requirement: The crag Conditions card
The crag page's Conditions card SHALL show:
- the lead tag large, who it's from ("From 2 climbers") and how recent the newest is;
- the other tags, and the latest note with its author, its mentions coloured and not links;
- Report on its title row, for a viewer who may report.

With no current report it SHALL read "No recent reports", with the last report's date and tags when there is one. Opening the title SHALL list every report, and a photo SHALL open full screen.

#### Scenario: Dry today
- **WHEN** three climbers reported Dry today and none reported otherwise
- **THEN** the card reads Dry, "From 3 climbers · latest 2 hours ago"

#### Scenario: Nothing recent
- **WHEN** the newest report on a crag is 40 days old
- **THEN** the card reads "No recent reports" with that report's date and tags

#### Scenario: No reports
- **WHEN** a viewer who may report opens a crag nobody has reported on
- **THEN** the card offers Report, and its title opens nothing
