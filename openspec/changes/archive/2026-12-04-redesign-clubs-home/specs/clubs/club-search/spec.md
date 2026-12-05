## ADDED Requirements

### Requirement: Search is the Clubs tab's Discover view
Club search SHALL be drawn as the Clubs tab's Discover view, and also as a page of its own for links to it, with one presenter for both. It SHALL show the field, choice chips for Near me and each sport group, then the results under a heading with their count: "Near you" with Near me and no query, else "Clubs". Near me SHALL start on when the app knows where the athlete goes. Each result SHALL be a club row that opens the club, with no join button.

#### Scenario: Discover with no query
- **WHEN** an athlete in Draper opens Discover
- **THEN** Near me is on, and nearby public clubs list under "Near you" with their distance

#### Scenario: Typing a query
- **WHEN** the athlete types "nordic"
- **THEN** the results list under "Clubs" with their count, replacing Near you
