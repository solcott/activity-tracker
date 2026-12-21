# Spec Delta

## ADDED Requirements

### Requirement: Profiles, segments and trails open signed out too
Besides an activity's and a post's own pages, a profile's, a segment's and a trail's own pages SHALL open on the web for a visitor who isn't signed in (profile/signed-out-profile, segments/signed-out-segment-pages). Every other page, and every page under or beside those five, SHALL keep waiting for sign-in.

#### Scenario: Club
- **WHEN** a visitor who isn't signed in opens a link to a club's page
- **THEN** the front page shows "Someone shared a club with you", as before this change

#### Scenario: Site
- **WHEN** the visitor opens a link to a dive site's page
- **THEN** the front page shows "Someone shared a place with you"

### Requirement: A link on a signed-out page to a page that opens signed out opens it
On any signed-out page, a link to a page that itself opens signed out (an activity or post card on a profile, a segment row on a trail, a trail named in a segment's heading, the author on an activity or post page) SHALL open that page's signed-out view, and back SHALL return. Any other link SHALL ask to sign in.

#### Scenario: Author
- **WHEN** a visitor on alice's shared ride chooses her name
- **THEN** alice's signed-out profile opens, and back returns to the ride

#### Scenario: Comment author
- **WHEN** the visitor chooses a commenter's name
- **THEN** that commenter's signed-out profile opens

## MODIFIED Requirements

### Requirement: Acting or leaving the page asks to sign in, naming why
On a signed-out page, Like, Comment, Repost, Quote, a count, and every link to a page that doesn't open signed out SHALL open the web's front page, whose sky names what was asked ("Sign in to like this activity", "Sign in to comment", "Sign in to see more from alice"), with a notice saying the shared page opens again once signed in. Back SHALL return to the shared page.

#### Scenario: Like
- **WHEN** the visitor chooses Like on alice's ride
- **THEN** the front page's sky reads "Sign in to like this activity", the address bar keeps the ride's path, and nothing is liked

#### Scenario: Back
- **WHEN** the visitor then goes back in the browser
- **THEN** the ride's page shows again

#### Scenario: Signs in
- **WHEN** the visitor signs in from there
- **THEN** the ride's page opens signed in, and the like is not made for them

### Requirement: Signed-out pages answer crawlers with their preview
The link to an activity, post, profile, segment or trail this capability shows signed out SHALL answer a link-preview crawler with that page's preview (feed/link-previews), built from the same signed-out answer the page shows, and a browser opening it SHALL reach the same signed-out page as before.

#### Scenario: Public run shared to Bluesky
- **WHEN** alice posts her Public run's link to Bluesky
- **THEN** Bluesky's card shows the run's title, description and image, and a visitor who taps it sees the signed-out activity page

#### Scenario: Trail shared to Bluesky
- **WHEN** a steward posts their trail's link to Bluesky
- **THEN** Bluesky's card shows the trail's preview, and a visitor who taps it sees the signed-out Trail page

#### Scenario: Link that can't show signed out
- **WHEN** a crawler fetches a link this capability can't show signed out
- **THEN** it gets the site's card, as the page shows the front page with the shared-link notice
