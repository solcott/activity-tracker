## ADDED Requirements

### Requirement: The web app works from the keyboard
Beyond its focus rings, the web app SHALL meet `ui/accessibility`'s keyboard requirement on every page: Tab reaches the header, the page's controls in reading order and the footer, Enter and Space act, and Escape closes what is open.

#### Scenario: Tabbing a page
- **WHEN** someone signed in presses Tab repeatedly from the top of the feed
- **THEN** focus moves through the header, each card's controls in reading order and the footer, ringed each time
