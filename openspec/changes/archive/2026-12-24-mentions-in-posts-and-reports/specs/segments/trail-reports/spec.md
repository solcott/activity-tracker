# Spec Delta

## MODIFIED Requirements

### Requirement: A trail report is a public record
A trail report SHALL be a `feed.trailReport` in its author's repo naming a segment by strong reference, with any of: condition tags, a note of at most 300 graphemes, which may mention people and places (`feed/mentions`), and at most 4 photos. The AppView SHALL ignore one in any space, one naming a segment it hasn't indexed, and one with neither a known tag nor a photo.

#### Scenario: Report written
- **WHEN** alice reports Muddy and Downed tree on Wiggly Woods with a note and one photo
- **THEN** her repo gains a `feed.trailReport` naming the segment, the tags `muddy` and `downedTree`, the note and the photo

#### Scenario: Photos only
- **WHEN** alice posts a report on Wiggly Woods with two photos and no tags
- **THEN** the AppView accepts it as a report with photos and no conditions

#### Scenario: Nothing to report
- **WHEN** a report names only the unknown tag `sunny` and has no photo
- **THEN** the AppView ignores it

#### Scenario: Report in a space
- **WHEN** a `feed.trailReport` appears in an athlete's `interactions` space
- **THEN** the AppView ignores it

#### Scenario: A note with a mention
- **WHEN** alice's note reads "@bob.test the big log is gone", with bob picked from the list
- **THEN** her report holds the note and bob's mention, both public

#### Scenario: A note alone
- **WHEN** a report holds only a note that mentions bob
- **THEN** the AppView ignores it, and bob isn't told of it

### Requirement: The Segment page shows a Conditions card
The Segment page SHALL show a Conditions card when the segment has reports or the viewer may report. It SHALL show the lead tag and its riders and date, the other current tags with counts, the newest note with its author and its mentions coloured, not links, and a strip of the newest photos with the total. Tapping the card SHALL open the reports list; a photo SHALL open the viewer.

#### Scenario: Muddy segment
- **WHEN** a viewer opens Wiggly Woods with the Muddy summary and 16 photos
- **THEN** the card reads "Muddy", "3 riders · latest 2 days ago", "Downed tree · 2", Maya's note, and shows three photos and "+13"

#### Scenario: No reports, no ride
- **WHEN** a viewer who hasn't ridden a segment opens it, and it has no reports
- **THEN** the page shows no Conditions card

### Requirement: The reports list
The reports list SHALL show the segment's reports newest first in a card of strips under "Last 14 days" with their count, then "Older" with older reports shown muted. Each strip SHALL show its author, age, and its tags and photo count, opening in place, one at a time, to its note and photos, with the newest open at first, or the one it was opened at, its note's mentions as links, and a menu offering Report and Block for others' reports and Delete for the viewer's own.

#### Scenario: Own report
- **WHEN** alice opens the menu on her report
- **THEN** it offers Delete and not Report

#### Scenario: Opening another report
- **WHEN** a viewer taps Sam Ortiz's report while Maya Chen's is open
- **THEN** Sam's note shows and Maya's closes to "Muddy, Downed tree · 2 photos"

#### Scenario: Opened at a report
- **WHEN** the list is opened at a report that isn't on its first page
- **THEN** it shows that report open once the pages before it have loaded

#### Scenario: Opened at a report that is gone
- **WHEN** the report it was opened at has been deleted
- **THEN** the list shows as usual, with the newest open
