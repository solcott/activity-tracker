## MODIFIED Requirements

### Requirement: The reports list
The reports list SHALL show the segment's reports newest first in a card of strips under "Last 14 days" with their count, then "Older" with older reports shown muted. Each strip SHALL show its author, age, and its tags and photo count, opening in place, one at a time, to its note and photos, with the newest open at first, and a menu offering Report and Block for others' reports and Delete for the viewer's own.

#### Scenario: Own report
- **WHEN** alice opens the menu on her report
- **THEN** it offers Delete and not Report

#### Scenario: Opening another report
- **WHEN** a viewer taps Sam Ortiz's report while Maya Chen's is open
- **THEN** Sam's note shows and Maya's closes to "Muddy, Downed tree · 2 photos"

### Requirement: The photo viewer
A photo SHALL open full screen on black with its author, age, alt text and tags, and links to its report and its segment, paging through the list it was opened from. Its menu SHALL offer Report and Block for others' photos and Remove from trail for the viewer's own.

#### Scenario: Opening from the strip
- **WHEN** a viewer taps the first photo in Wiggly Woods' strip
- **THEN** the viewer opens "1 of 16" with Maya Chen's name and the photo's alt text
