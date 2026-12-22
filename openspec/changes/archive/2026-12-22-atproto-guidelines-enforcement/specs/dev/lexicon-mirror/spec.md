# dev/lexicon-mirror Specification

## ADDED Requirements

### Requirement: Our unions stay open
`./gradlew check` SHALL fail, naming the lexicon, def and field, when one of our own lexicons declares a closed union, so that a later version or another app can add a member. Vendored upstream lexicons SHALL be exempt.

#### Scenario: A closed union of ours
- **WHEN** a change adds `"closed": true` to a union in an `app.activitytracker` lexicon
- **THEN** the check fails, naming the lexicon, def and field

#### Scenario: A closed union upstream
- **WHEN** a vendored lexicon, such as `com.atproto.repo.applyWrites`, declares a closed union
- **THEN** the check passes

### Requirement: Our image fields carry alt text
`./gradlew check` SHALL fail, naming the lexicon, def and field, when an object or record in our own lexicons holds an image blob and has no `alt` text field beside it. A decorative image, such as an avatar or a cover, MAY be exempt only by an entry in the overrides file that gives its reason. An exemption that matches no image field without `alt` SHALL fail as stale.

#### Scenario: A new photo without alt text
- **WHEN** a change adds an object with an image blob and no `alt` field
- **THEN** the check fails, naming the object and field

#### Scenario: A photo that refers to the shared image def
- **WHEN** a record's photo refers to the activity image def, which has `alt`
- **THEN** the check passes with nothing declared on the record

#### Scenario: An avatar
- **WHEN** the profile's avatar has no `alt` field and is declared decorative with a reason
- **THEN** the check passes

#### Scenario: A stale exemption
- **WHEN** a field declared decorative is removed or gains an `alt` field
- **THEN** the check fails, naming the exemption
