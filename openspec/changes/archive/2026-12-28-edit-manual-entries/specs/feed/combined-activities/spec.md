# Spec Delta

## ADDED Requirements

### Requirement: Editing a manual entry rebuilds its combined activity
Changing the date or figures of a manual entry (`record/manual-entry`) that is a member of a combined activity SHALL change the member and rebuild the combined activity from its members, keeping its title, description, photos, chosen sources, edited sets and detail visibilities. Both SHALL change or neither SHALL.

#### Scenario: Corrected distance
- **WHEN** alice combined a typed 5 km warm-up with a recorded race, and corrects the warm-up to 3 km
- **THEN** the warm-up shows 3 km and the combined run's distance is 2 km less

#### Scenario: Can't be rebuilt now
- **WHEN** alice saves that correction with no connection
- **THEN** nothing is saved, and the form stays open and says why

### Requirement: A combined activity's own figures aren't edited
Edit activity SHALL NOT offer When or Figures on a combined activity, even when every member is a manual entry. Its figures SHALL come from its members.

#### Scenario: Two typed halves
- **WHEN** alice opens Edit on a combined activity made of two manual entries
- **THEN** it offers no When or Figures, and Edit on either member offers both
