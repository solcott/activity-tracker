# Spec Delta

## ADDED Requirements

### Requirement: A Public activity's owner gets a Share menu
For the owner of a Public activity, Share in the activity's top bar SHALL open a menu instead of acting at once: the platform's usual Share (the share sheet on Android and iOS, Copy link on desktop and web), then Post to Bluesky, or "Posted to Bluesky" once the activity names its post (feed/bluesky-cross-post). An activity card's own menu SHALL offer the same Bluesky row to its owner. Every other viewer, and the owner of an activity that isn't Public, SHALL get Share as before.

#### Scenario: Owner on iPhone
- **WHEN** alice taps Share on her own Public run on an iPhone
- **THEN** a menu offers Share… and Post to Bluesky

#### Scenario: Owner on the web
- **WHEN** alice opens Share on her own Public run in the web app
- **THEN** a menu offers Copy link and Post to Bluesky

#### Scenario: Already posted
- **WHEN** alice opens Share on her run she posted to Bluesky
- **THEN** the menu's second row is "Posted to Bluesky", which opens the post

#### Scenario: Viewer
- **WHEN** bob taps Share on alice's Public run
- **THEN** the share sheet opens at once, as before
