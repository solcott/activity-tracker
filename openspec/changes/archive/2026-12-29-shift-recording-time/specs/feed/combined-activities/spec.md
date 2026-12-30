# Spec Delta

## ADDED Requirements

### Requirement: Moving a member rebuilds its combined activity
Correcting the time or time zone of a recording that is a member of a combined activity SHALL change the member and rebuild the combined activity from its members at their new times. Both SHALL change or neither SHALL. While any member's start is moved, the combined activity SHALL say its time was edited, and SHALL NOT offer to restore it.

#### Scenario: Two clocks lined up
- **WHEN** alice combined her watch's ride with her bike computer's, whose clock was 3 minutes behind, and moves the bike computer's 3 minutes later
- **THEN** the combined ride's heart rate and power line up, and its page says its time was edited

#### Scenario: Can't be rebuilt now
- **WHEN** she saves that with no connection
- **THEN** nothing is saved, and the form stays open and says why
