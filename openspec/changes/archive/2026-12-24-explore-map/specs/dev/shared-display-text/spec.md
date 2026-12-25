# dev/shared-display-text Specification

## ADDED Requirements

### Requirement: Find athletes and Explore read the same in both UIs
Find athletes' title, prompt and no-match message (naming the trimmed query), and Explore's kinds, filters, heading, rows, card and messages SHALL be chosen once in shared code and resolved by each UI.

#### Scenario: A blank query
- **WHEN** Find athletes is open with nothing typed
- **THEN** both UIs show the prompt and no empty message

#### Scenario: No match
- **WHEN** the query is "  zzz " and nothing matched
- **THEN** both UIs read No athletes match “zzz”.

## REMOVED Requirements

### Requirement: The Search tab reads the same in both UIs
**Reason**: The Search tab's modes are gone.
**Migration**: See "Find athletes and Explore read the same in both UIs".
