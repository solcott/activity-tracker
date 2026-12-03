## ADDED Requirements

### Requirement: Edit shows each detail's audience on its row
On Edit activity each detail category offered SHALL be a row of Who sees it showing the category's name and its audience mark, opening in place to its choices as the activity form lists them. A choice wider than the activity's SHALL be listed dimmed with why. Narrowing the activity SHALL update every row it narrows before saving.

#### Scenario: Narrowing drags a row
- **WHEN** alice sets her Public ride to Followers on Edit while its Power is Public
- **THEN** the Power row's mark reads "Followers" at once

#### Scenario: Wider choice dimmed
- **WHEN** alice opens Heart rate on her Followers ride
- **THEN** Public is listed dimmed, saying it's wider than who sees the activity
