# Spec Delta

## ADDED Requirements

### Requirement: Pool length and lengths may be typed
A pool swim's pool length and number of lengths SHALL be allowed to come from its athlete, with no recorded lengths behind them, and SHALL be as visible as the activity. A swim with a typed number SHALL show no lengths table and no lengths picture.

#### Scenario: Typed swim's page
- **WHEN** bob opens alice's Public swim typed as 64 lengths of 25 yd
- **THEN** its stats show a 25 yd pool and 64 lengths, with no lengths table and no lengths picture

### Requirement: Swim page shows the number of lengths
A pool swim's page SHALL show its number of lengths beside its pool length, to viewers the activity admits, whenever the activity holds one.

#### Scenario: Imported swim
- **WHEN** a viewer opens an imported swim of 40 lengths and two rests in a 25 m pool
- **THEN** its stats show a 25 m pool and 40 lengths

### Requirement: Recorded lengths decide the number
When a swim has recorded lengths, its number of lengths SHALL be counted from them, rests left out. With none, saving the swim or changing who sees it SHALL keep the number it has.

#### Scenario: Typed number and a new audience
- **WHEN** alice changes a swim with a typed number of 64 from Public to Followers
- **THEN** a follower's page still shows 64 lengths

#### Scenario: Recorded swim trimmed
- **WHEN** alice trims the last 4 of 40 recorded lengths off a swim
- **THEN** its page shows 36 lengths

### Requirement: Changed lengths drop the old picture
Changing the number of lengths or the pool length of a manual entry that holds a lengths picture SHALL remove that picture.

#### Scenario: Copy from an invite
- **WHEN** bob corrects the number of lengths on his copy of alice's recorded swim, which shows her lengths picture
- **THEN** his copy shows the new number and no lengths picture
