# Spec Delta

## ADDED Requirements

### Requirement: Completing a member dive rebuilds its combined dive
Edit activity SHALL NOT offer Dive on a combined activity, and SHALL offer it on its members. Changing a member's dive figures SHALL change the member and rebuild the combined activity, with a connection. Both SHALL change or neither SHALL. A later rebuild SHALL keep them.

#### Scenario: Two computers on one dive
- **WHEN** alice adds a visibility of 25 m to the first-ranked of two recordings combined into one dive
- **THEN** that recording and the combined dive both show 25 m

#### Scenario: The other computer
- **WHEN** she adds it to the other recording instead
- **THEN** only that recording shows it
