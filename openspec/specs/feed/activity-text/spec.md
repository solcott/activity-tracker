# feed/activity-text Specification

## Purpose

How long an activity's title and description may be, and how the forms, the records clients publish and the AppView keep to those limits.

## Requirements

### Requirement: Activity forms count the title and description
The edit, import, manual-entry and Record forms SHALL count the title against 100 characters and the description against 1000, as each would be saved (trimmed), on every platform. Once either reaches nine tenths of its limit its field SHALL show how long it is of how long it may be, in the error colour past the limit, and while either is past it Save (Record's Finish & save) SHALL be held back. No form SHALL refuse typing past a limit.

#### Scenario: Near the limit
- **WHEN** alice's description on manual entry reaches 900 characters
- **THEN** "900/1,000" shows under it, and Save is still enabled

#### Scenario: Past the limit
- **WHEN** alice's description reaches 1,005 characters
- **THEN** the counter shows in the error colour and Save is disabled, until she shortens it to 1,000

#### Scenario: An imported file's long notes
- **WHEN** alice imports a GPX file whose description is 1,200 characters
- **THEN** the import form shows it whole, past its limit, and she can shorten it to save

### Requirement: Published titles and descriptions keep to the lexicon
Every activity record a client publishes or rewrites SHALL trim its title and description, leave out one that is blank, and cut one past its limit to its first 100 or 1000 characters, never splitting a character, with the description's mentions kept on their words as `feed/mentions` says. Characters SHALL be counted as code points, so text within a limit is within the lexicon's `maxGraphemes` and `maxLength`.

#### Scenario: Batch import from an export
- **WHEN** alice imports a Strava export whose CSV gives one activity a 150-character name
- **THEN** that activity is saved with its first 100 characters as its title

### Requirement: The AppView keeps titles and descriptions to their limits
The AppView SHALL cut an indexed activity's title to 100 characters and its description to 1000, never splitting a character, before storing and serving it, whatever client wrote the record.

#### Scenario: A record from another client
- **WHEN** another client publishes an activity with a 1,200-emoji description
- **THEN** the AppView serves its first 1,000 emoji as its description

### Requirement: A folded Title and description strip opens past a limit
Where an activity form folds the title and description into a strip, the strip SHALL open itself while either is past its limit and SHALL stay open until both fit, showing the counter in the error colour.

#### Scenario: Folded past the limit
- **WHEN** alice's description on Edit reaches 1,005 characters and she taps the Title and description strip to close it
- **THEN** the strip stays open, showing the counter in the error colour

#### Scenario: Back under the limit
- **WHEN** she shortens it to 1,000 characters
- **THEN** the strip can be closed again, and its summary shows the title and the description's start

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
