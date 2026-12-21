# profile/onboarding Specification

## Purpose

A short first run for a new athlete who already has a Bluesky account: their profile started from their Bluesky one, then the people they already follow there who use the app.

## Requirements

### Requirement: Onboarding opens once for a new athlete with a Bluesky profile
After sign-in, onboarding SHALL open full screen over the feed once per account on a device when the athlete's `app.bsky.actor.profile` exists and their app profile has no display name, description or avatar. It SHALL not open for an athlete without a Bluesky profile, nor once the app profile has any of the three, nor again on that device after it is finished or skipped.

#### Scenario: A new athlete from Bluesky
- **WHEN** alice signs in for the first time, has a Bluesky profile and an empty app profile
- **THEN** onboarding opens over her feed

#### Scenario: No Bluesky profile
- **WHEN** bob signs in for the first time and has no `app.bsky.actor.profile`
- **THEN** no onboarding opens and he lands on the feed

#### Scenario: Profile already filled
- **WHEN** carol signs in on a new phone and her app profile has a display name
- **THEN** no onboarding opens

#### Scenario: The Bluesky profile can't be read
- **WHEN** alice's PDS doesn't answer while the app decides
- **THEN** no onboarding opens this time, and it is decided again at the next sign-in or app start

### Requirement: The first screen is the profile from Bluesky
Onboarding's first screen, titled "Welcome", SHALL show the photo, display name and bio filled from the athlete's Bluesky profile, with the notice "We started your profile from Bluesky" saying they can change anything, and the edit profile limits applying. Each field SHALL be editable and clearable and the photo replaceable or removable. A field Bluesky leaves empty SHALL start empty.

#### Scenario: Prefilled
- **WHEN** alice's Bluesky profile has the name "Alice", a bio and an avatar
- **THEN** the screen shows them filled in, under the notice

#### Scenario: Too long
- **WHEN** alice's Bluesky bio is longer than the app's bio limit
- **THEN** the field shows it over the limit with the counter, and Continue waits until she shortens it

### Requirement: Continue saves the profile; Skip writes nothing
Continue SHALL save the shown fields to the athlete's app profile through the outbox, reusing the Bluesky avatar's blob when the photo wasn't changed, so nothing is uploaded again, and SHALL never write an `app.bsky.*` record. Skip SHALL write nothing and end onboarding. After either, the two profiles SHALL be independent.

#### Scenario: Continuing unchanged
- **WHEN** alice continues without changing anything
- **THEN** her `actor.profile` gets the name, bio and the same avatar blob, and her Bluesky profile is untouched

#### Scenario: Skipping
- **WHEN** alice skips
- **THEN** no record is written and the feed shows

#### Scenario: Later edits
- **WHEN** alice later changes her Bluesky name
- **THEN** her app profile keeps the name she saved

### Requirement: The second screen lists Bluesky follows who use the app
After the first screen, when any of the athlete's Bluesky follows use the app (`graph/bluesky-suggestions`), onboarding SHALL show "People you know", listing them as person rows, each with its own Follow button and no follow-everyone action, with Done ending onboarding. With none, or when they can't be read, onboarding SHALL end after the first screen. The step count ("1 of 2", "2 of 2") SHALL show only when both screens will show.

#### Scenario: Following two
- **WHEN** six of alice's Bluesky follows use the app and she taps Follow on two, then Done
- **THEN** she follows those two, and the feed shows

#### Scenario: None use the app
- **WHEN** none of alice's Bluesky follows use the app
- **THEN** onboarding ends when she continues, and the first screen shows no step count

### Requirement: Onboarding reads as a page of its own
Onboarding SHALL be a full-screen flow with its title and step count at the top, Skip in its bar, and its action (Continue, Done) in a bar at the foot, laid out as one centred readable column on wide windows, and native on iOS.

#### Scenario: On a desktop window
- **WHEN** alice opens the app on a wide desktop window
- **THEN** onboarding shows as one centred column with Skip at the top and Continue at the foot
