# ui/share-link Specification

## Purpose
Lets anyone looking at an activity or a post hand its link on: the platform's share sheet on phones and Copy link on desktop and web, always the page's canonical https link, which opens for whoever may see the page and previews where anyone may.

## Requirements

### Requirement: Activities and posts offer Share
An activity's page and a post's page SHALL offer Share in the page's top bar to every viewer who can see the page, the owner included, whatever its visibility.

#### Scenario: Someone else's Public run
- **WHEN** bob opens alice's Public run
- **THEN** the run's top bar offers Share

#### Scenario: Own Only me activity
- **WHEN** alice opens her own Only me ride
- **THEN** its top bar offers Share

### Requirement: Share uses each platform's own way
On Android and iOS, Share SHALL open the system share sheet with the page's link. On desktop and web it SHALL be Copy link, which puts the link on the clipboard and says briefly "Link copied".

#### Scenario: iPhone
- **WHEN** alice taps Share on her run on an iPhone
- **THEN** the system share sheet opens with the run's link

#### Scenario: Web
- **WHEN** alice chooses Copy link on her run in the web app
- **THEN** the clipboard holds the run's link and "Link copied" shows briefly

### Requirement: The shared link is the canonical https link
The link Share hands on SHALL be the page's canonical path on the AppView's public host (ui/deep-links), never a custom-scheme link or the web app's own origin, and SHALL carry nothing about how the page was reached.

#### Scenario: Shared from the web app
- **WHEN** alice copies the link of her run while the web app's address bar shows its own origin
- **THEN** the copied link is `https://<appview host>/profile/<alice's DID>/activity/<rkey>`

#### Scenario: Non-public activity
- **WHEN** alice shares her Followers ride
- **THEN** the link is the same canonical link, it opens for anyone who may see the ride, and its preview is the site's card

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

### Requirement: A Public activity's owner gets a Share menu
For the owner of a Public activity, Share in the activity's top bar SHALL open a menu instead of acting at once: the platform's usual Share (the share sheet on Android and iOS, Copy link on desktop and web), then Post to Bluesky, or "Posted to Bluesky" once the activity names its post (feed/bluesky-cross-post). Every other viewer, and the owner of an activity that isn't Public, SHALL get Share as before.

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
