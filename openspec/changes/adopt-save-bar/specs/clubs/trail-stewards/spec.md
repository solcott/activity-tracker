## ADDED Requirements

### Requirement: The stewardship application submits from its bar
The stewardship application SHALL submit from the form's bar (`ui/card-pages`), reading what it sends over the trails or area applied for, and why it can't yet when it can't: no trail or area chosen, or the club not signed in.

#### Scenario: Nothing chosen
- **WHEN** an admin opens the application and has chosen no trail or area
- **THEN** the bar says to choose at least one trail and Submit is unavailable
