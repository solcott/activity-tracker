## MODIFIED Requirements

### Requirement: The native feed picks its scope from a chip and its title
The native feed SHALL offer the scopes only from a chip leading the filter bar, since a large title shows no menu. Its title SHALL name the chosen scope and SHALL offer no menu, inline or large, so the scope is never offered in two places at once.

#### Scenario: Switching scope
- **WHEN** the athlete opens the native feed's scope chip on iOS and chooses Mine
- **THEN** the title and the chip read "Mine" and the list shows only their own activities

#### Scenario: Scrolled down
- **WHEN** the athlete scrolls the native feed until its title collapses inline
- **THEN** the title reads the scope with no menu, and the scope chip is back at the top of the list
