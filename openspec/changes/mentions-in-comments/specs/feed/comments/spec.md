# Spec Delta

## ADDED Requirements

### Requirement: A comment may mention people and places
The field for a comment or a reply on an activity or a post SHALL take mentions (`feed/mentions`), and the comment SHALL be saved with them where any other comment for its audience is stored. A comment SHALL hold at most 20.

#### Scenario: On a non-public activity
- **WHEN** alice mentions bob in a comment on Carol's Followers ride
- **THEN** the comment and its mention are in alice's `interactions` space, and her repo gains nothing

#### Scenario: Twenty mentions
- **WHEN** a draft already holds 20 mentions and she types @
- **THEN** no list opens, and the comment can still be sent

#### Scenario: A comment from before mentions
- **WHEN** a comment written before this change is listed
- **THEN** it reads as it did

### Requirement: A sent comment shows its mentions at once
A comment SHALL show its mentions as links as soon as it's sent, before the AppView lists it. When a send is refused and its text is put back in the field, its mentions SHALL come back with it.

#### Scenario: Just sent
- **WHEN** alice sends "@bob.test nice"
- **THEN** it is listed at once with `@bob.test` as a link to bob's profile

#### Scenario: Refused
- **WHEN** her session can't write the comment and the text returns to the field
- **THEN** `@bob.test` in the field is still a mention

### Requirement: The preview colours mentions without linking them
In a subject's comments preview, a mention SHALL be coloured as a link is, and choosing any part of a comment there SHALL open the Comments screen.

#### Scenario: Tapping a name in the preview
- **WHEN** a viewer taps "@bob.test" in a comment on the activity's page
- **THEN** the Comments screen opens, not bob's profile

### Requirement: Club threads don't take mentions yet
A club discussion thread's comment field SHALL NOT offer mentions, and mentions in a comment on a thread SHALL read as plain text.

#### Scenario: In a thread
- **WHEN** a member types "@bo" in a club thread's field
- **THEN** no list opens
