# dev/atproto-guidelines Specification

## Purpose
Keeps the app following the atproto product guidelines as it changes: the build checks the guidelines a machine can check, and one written rule and a review skill cover the rest.

## ADDED Requirements

### Requirement: People are shown by name or handle, never by DID
The app SHALL show an account by its display name or handle. When it has neither (no display name, and a handle that doesn't resolve back to the account or isn't known), the app SHALL show "Unknown account", with no handle line, and never the account's DID or the placeholder `handle.invalid`. The one place that shows a DID is the athlete's own, in the Account page's folded technical details.

#### Scenario: A join request from an account the AppView can't name
- **WHEN** someone the AppView has no profile for asks to join a club, and their DID resolves to a verified handle
- **THEN** the club's owner sees the request under that handle

#### Scenario: A join request with no handle to show
- **WHEN** the requester has no profile and no verified handle
- **THEN** the request reads "Unknown account", and Approve and Decline still act on that requester

#### Scenario: A display name with a broken handle
- **WHEN** an account has a display name and its handle doesn't resolve back to it
- **THEN** the app shows the display name and no handle line

#### Scenario: The athlete's own DID
- **WHEN** the athlete opens Technical details on the Account page
- **THEN** their DID is shown and can be copied

### Requirement: The build fails on a DID shown as text
`./gradlew check` SHALL fail, naming the file and line, when code recognisably shows a DID as text or stores one as a handle, in the shared UI, in the display text both UIs share and, on macOS, in the iOS app's views. A deliberate use SHALL be allowed only by name and with a reason, and no baseline SHALL hold an exception. A DID used as a key, an event argument, a comparison or an avatar's seed SHALL pass.

#### Scenario: A new screen falls back to a DID
- **WHEN** a change shows an account's display name, or its DID when there is none
- **THEN** the check fails and says to use the name or handle

#### Scenario: A DID put in a handle
- **WHEN** a change builds a handle from a DID's text
- **THEN** the check fails at that line

#### Scenario: A DID as a list key
- **WHEN** a list uses each person's DID as its key and in the event a tap sends
- **THEN** the check passes

### Requirement: One rule states every guideline as it applies here
The repository SHALL hold one agent rule that states each guideline the app follows, the code that meets it, and either the check that enforces it or that only review does. It SHALL cover: signing in with OAuth and a handle; names and handles shown, DIDs stored; the narrowest permissions; reusing, extending, then defining lexicons; open unions and unknown fields; edits, deletes and account events; alt text; contrast and keyboard use; moderation and who answers reports; and the athlete's AI preference. It SHALL load when an agent works on lexicons, the atproto client, sign-in, profiles or the AppView's index. It SHALL link the guides it relies on and not copy their text.

#### Scenario: An agent edits a lexicon
- **WHEN** an agent opens a file under `lexicons/`
- **THEN** the rule loads and names the checks that apply to it

#### Scenario: A named check is removed
- **WHEN** a change deletes or renames a check the rule names
- **THEN** `./gradlew check` fails, naming the missing check

### Requirement: Every guide the rule relies on is watched
Each guide the rule links SHALL be one the upstream watch tracks, so that a changed guideline appears in the weekly report. `./gradlew check` SHALL fail for a linked guide the watch doesn't track.

#### Scenario: A guide changes upstream
- **WHEN** the product guidelines change
- **THEN** the weekly report lists the change, and the rule is updated by hand

#### Scenario: The rule cites an unwatched guide
- **WHEN** a change adds a link to an atproto guide that has no watch entry
- **THEN** the check fails, naming the guide

### Requirement: A review skill reports departures
The repository SHALL hold a review skill that compares a diff, or named modules, with the rule and reports each departure with its file and line, the guideline and a suggested fix. It SHALL change no file. It SHALL say which guidelines it checked and found nothing against, and leave to the build what the build already checks.

#### Scenario: Reviewing a change
- **WHEN** the skill runs on a branch that adds a screen with an image and no alt text
- **THEN** it reports the image's file and line under the alt text guideline and edits nothing

#### Scenario: Nothing found
- **WHEN** the change departs from no guideline
- **THEN** the report says so and lists the guidelines it checked

### Requirement: An existing lexicon is looked for first
The steps for adding a record or field SHALL start by looking for an existing lexicon that fits (Lexicon Community, for-my.space, Atmosphere Groups, Bluesky, and a public lexicon directory), then extending one, and only then defining our own. The lexicon audit SHALL report a new record whose reuse note (dev/lexicon-reuse) names no lexicon it was weighed against and doesn't say that none exists, and a new field that repeats what a vendored lexicon already defines.

#### Scenario: A field a community lexicon already defines
- **WHEN** a change adds a location object of our own beside the vendored community one
- **THEN** the lexicon audit reports it, naming the community lexicon
