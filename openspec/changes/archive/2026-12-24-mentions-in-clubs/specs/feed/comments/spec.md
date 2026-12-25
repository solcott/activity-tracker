## MODIFIED Requirements

### Requirement: A comment may mention people and places
The field for a comment or a reply on an activity, a post or a club thread SHALL take mentions (`feed/mentions`), and the comment SHALL be saved with them where any other comment for its audience is stored. A comment SHALL hold at most 20.

#### Scenario: On a non-public activity
- **WHEN** alice mentions bob in a comment on Carol's Followers ride
- **THEN** the comment and its mention are in alice's `interactions` space, and her repo gains nothing

#### Scenario: Twenty mentions
- **WHEN** a draft already holds 20 mentions and she types @
- **THEN** no list opens, and the comment can still be sent

#### Scenario: A comment from before mentions
- **WHEN** a comment written before this change is listed
- **THEN** it reads as it did

#### Scenario: On a club thread
- **WHEN** bob, a member, picks alice in a comment on a thread and sends it
- **THEN** the comment and its mention are in bob's copy of the club's discussion space, and members read "@alice.test" as a link

## REMOVED Requirements

### Requirement: Club threads don't take mentions yet
**Reason**: Club threads and the comments on them take mentions from this change on.
**Migration**: None. A mention that another app wrote in such a comment before is judged by the same rule as a new one.
