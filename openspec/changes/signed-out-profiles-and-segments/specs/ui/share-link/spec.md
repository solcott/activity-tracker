# Spec Delta

## ADDED Requirements

### Requirement: Profiles, segments and trails offer Share
A profile's page, a segment's page and a trail's page SHALL offer Share to every viewer who can see the page, signed in or not, the athlete's own profile included, by each platform's own way and with the canonical https link, as activities and posts do.

#### Scenario: Own profile
- **WHEN** alice opens her own profile on Android
- **THEN** its top bar offers Share, which opens the system share sheet with `https://<appview host>/profile/<alice's DID>`

#### Scenario: Signed-out segment
- **WHEN** a visitor who isn't signed in chooses Copy link on a segment's signed-out page
- **THEN** the clipboard holds the segment's canonical link and "Link copied" shows briefly

#### Scenario: Trail on iPhone
- **WHEN** an athlete taps Share on a Trail page on an iPhone
- **THEN** the system share sheet opens with the trail's link
