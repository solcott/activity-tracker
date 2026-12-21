# profile/signed-out-visibility Specification

## Purpose
Lets an athlete keep their Public activities and posts from people who aren't signed in, by a switch in Privacy settings or by Bluesky's own `!no-unauthenticated` self-label.

## Requirements

### Requirement: Athletes choose whether people who aren't signed in see them
Settings' Privacy & sharing card SHALL hold a switch, "Show to people who aren't signed in", after Privacy zones, on by default. Its line SHALL say that Public activities and posts open from a link without an account, that off asks visitors to sign in first, and that Public records in the account stay readable by other apps.

#### Scenario: Default
- **WHEN** alice opens Settings having never changed the switch
- **THEN** "Show to people who aren't signed in" is on

#### Scenario: Turning it off
- **WHEN** alice turns the switch off
- **THEN** a visitor who isn't signed in opening a link to her Public ride sees the front page with the shared-link notice

### Requirement: The choice is kept on the athlete's public profile record
The choice SHALL be kept as a field on the athlete's `actor.profile` record, absent meaning shown, saying only whether they're shown to people who aren't signed in. It SHALL be written through the outbox like any profile change, and SHALL follow the athlete to any client.

#### Scenario: Another device
- **WHEN** alice turns the switch off on her phone and opens Settings on the web
- **THEN** the switch is off there too

### Requirement: Bluesky's no-unauthenticated label is honoured
An athlete whose Bluesky profile record carries the `!no-unauthenticated` self-label SHALL be treated as opted out, whatever the switch says. The switch SHALL say so when the label is set ("Your Bluesky settings also hide you from people who aren't signed in").

#### Scenario: Label set in Bluesky
- **WHEN** alice keeps the switch on but has turned on Bluesky's "Discourage apps from showing my account to logged-out users"
- **THEN** a visitor who isn't signed in can't open her Public ride, and her switch shows the Bluesky line

### Requirement: An opted-out athlete is hidden from every query without a viewer
The AppView SHALL serve nothing of an opted-out athlete to a query without a viewer: their activities, posts, comments, profile, their place in lists, and their place in sign-in suggestions. A change to the switch or the label SHALL apply within a minute of the record reaching the AppView. Signed-in viewers SHALL be unaffected.

#### Scenario: Comments elsewhere
- **WHEN** opted-out dan commented for everyone on alice's Public ride
- **THEN** `getComments` without a viewer leaves dan's comment out, and counts it out

#### Scenario: Signed in
- **WHEN** bob, signed in, opens dan's Public ride
- **THEN** he sees it as before

#### Scenario: Sign-in suggestions
- **WHEN** someone on the login screen types `dan`, and dan has opted out by the switch or Bluesky's label
- **THEN** the AppView's suggestions leave dan out

