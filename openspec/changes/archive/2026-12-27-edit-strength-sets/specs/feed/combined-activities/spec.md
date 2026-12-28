# Spec Delta

## ADDED Requirements

### Requirement: A combined activity keeps the sets its athlete edited
Editing a combined activity's sets SHALL change the combined activity only, not its members. Once edited, a rebuild SHALL keep its sets, including when the athlete removed them all, rather than take its members' again. Recorded starts SHALL move with the activity's start. Whether its sets were edited SHALL be stored where the sets are, so only viewers the Sets detail admits can tell.

#### Scenario: Edited, then rebuilt
- **WHEN** alice corrects a weight on her combined workout and then adds a third recording to it
- **THEN** the combined workout keeps her corrected sets, and each member keeps the sets it recorded

#### Scenario: Not edited
- **WHEN** alice adds a recording to a combined workout whose sets she never edited
- **THEN** its sets come from its members by rank, as before

#### Scenario: All removed
- **WHEN** alice removes every set of a combined workout and later changes which recording its heart rate comes from
- **THEN** the combined workout still has no sets
