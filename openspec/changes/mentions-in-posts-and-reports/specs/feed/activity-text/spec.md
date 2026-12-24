# Spec Delta

## ADDED Requirements

### Requirement: An activity's description may mention people and places
The description SHALL take mentions (`feed/mentions`) on every form that writes it: Edit, manual entry, an import of one activity and Record's finish. They SHALL be stored in the activity's record beside the description, at the activity's own visibility, and SHALL move with it when that changes. A new combined activity SHALL take them with the description it takes.

#### Scenario: A Followers ride
- **WHEN** alice mentions bob in the description of a ride she saves for Followers
- **THEN** the description and its mention are in her `followers` space, and her repo gains nothing

#### Scenario: Narrowed later
- **WHEN** she then changes the ride to Only me
- **THEN** the mention moves with the description, and only she sees either

#### Scenario: A whole record served
- **WHEN** another athlete reads alice's Public ride, and bob doesn't admit her mentions
- **THEN** nothing the AppView serves them names bob's account, in the record or beside it

#### Scenario: Combined
- **WHEN** she combines that ride with her watch's recording of it, starting from the ride's description
- **THEN** the combined activity's description holds the same mentions

### Requirement: A picked name counts as typing
A name picked from the list SHALL count toward the description's limit as typed text does: one that takes it past the limit SHALL be put in, with the counter in the error colour and Save held back.

#### Scenario: A name past the limit
- **WHEN** alice's description is 995 characters long and she picks "@carol.example.com"
- **THEN** the name is put in, the counter shows in the error colour and Save is disabled until she shortens the text

## MODIFIED Requirements

### Requirement: Published titles and descriptions keep to the lexicon
Every activity record a client publishes or rewrites SHALL trim its title and description, leave out one that is blank, and cut one past its limit to its first 100 or 1000 characters, never splitting a character, with the description's mentions kept on their words as `feed/mentions` says. Characters SHALL be counted as code points, so text within a limit is within the lexicon's `maxGraphemes` and `maxLength`.

#### Scenario: Batch import from an export
- **WHEN** alice imports a Strava export whose CSV gives one activity a 150-character name
- **THEN** that activity is saved with its first 100 characters as its title
