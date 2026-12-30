# Spec Delta

## ADDED Requirements

### Requirement: Correcting a member's lengths rebuilds its combined activity
Edit activity SHALL NOT offer Lengths on a combined activity, and SHALL offer it on its members. Correcting a member's lengths or pool SHALL change the member and rebuild the combined activity, with a connection. Both SHALL change or neither SHALL. A later rebuild SHALL keep the member's corrected lengths, and the combined activity SHALL say its lengths were edited while it shows corrected ones.

#### Scenario: Swim and heart rate strap
- **WHEN** alice splits a length of the watch swim in a swim combined from her watch and a heart rate strap
- **THEN** the watch swim and the combined swim both have one more length

#### Scenario: Rebuilt later
- **WHEN** she then adds a third recording that has no lengths
- **THEN** the combined swim still has the corrected lengths
