# Spec Delta

## ADDED Requirements

### Requirement: A bio may mention people and places
The bio's field on Edit profile SHALL take mentions (`feed/mentions`), saved in the public profile record beside the bio and always together with it. The bio that onboarding starts from the athlete's Bluesky profile SHALL be plain text.

#### Scenario: Naming a home trail
- **WHEN** erin writes "Mostly on Wiggly Woods", with the trail picked from the list, and saves
- **THEN** the trail is a link in the bio on their profile, for everyone who may open it

#### Scenario: Only the name changes
- **WHEN** erin changes their display name and saves
- **THEN** the bio's mentions are as they were

#### Scenario: Two devices
- **WHEN** erin's phone, offline since before the bio was rewritten on their desktop, sends a change to their photo
- **THEN** the bio and its mentions stay as the desktop saved them

## MODIFIED Requirements

### Requirement: The header says who the athlete is
The profile header SHALL show the athlete's avatar beside their display name, with their handle under it when they have a display name, followed by the labels' notices, their bio, with its mentions as links, and the sports they list. It SHALL show "Follows you" when the athlete effectively follows the viewer, never on the viewer's own profile, and "Approves followers" when the athlete's follow policy is approve.

#### Scenario: A mutual's profile
- **WHEN** bob opens alice's profile and alice follows bob back
- **THEN** the header shows "Follows you" under alice's name

#### Scenario: Own profile
- **WHEN** alice opens her own profile
- **THEN** the header shows no "Follows you" badge

#### Scenario: Sports listed
- **WHEN** alice's profile record lists run and ride
- **THEN** her header shows a Run chip and a Ride chip, in that order

#### Scenario: Signed out
- **WHEN** someone who isn't signed in reads erin's bio on the web, which mentions bob, who hides their profile from people who aren't
- **THEN** "@bob.test" is plain text for them
