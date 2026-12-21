# feed/signed-out-pages Specification

## Purpose
Which shared pages open on the web for a visitor who isn't signed in, what they show (only what anyone may see), and when they fall back to sign-in.

## Requirements

### Requirement: A Public activity opens signed out on the web
On the web, a visitor who isn't signed in and opens a link to an activity's page (`/profile/{did}/activity/{rkey}`) SHALL see that activity's page when the AppView serves it to a viewer who isn't signed in. Links to an activity's other pages (All data, comments, likes) SHALL keep waiting for sign-in.

#### Scenario: Shared ride
- **WHEN** a visitor who isn't signed in opens a link to alice's Public ride on the web
- **THEN** the ride's page shows, with no sign-in form in front of it

#### Scenario: All data
- **WHEN** the visitor opens a link to that ride's All data page
- **THEN** the front page shows with the shared-link notice, as before this change

### Requirement: A Public post opens signed out on the web
On the web, a visitor who isn't signed in and opens a link to a post's page (`/profile/{did}/post/{rkey}`) SHALL see that post's page when the AppView serves it to a viewer who isn't signed in. Its quotes page SHALL keep waiting for sign-in.

#### Scenario: Shared post
- **WHEN** a visitor who isn't signed in opens a link to alice's Public post on the web
- **THEN** the post's card and its comments show

### Requirement: The page shows only what anyone may see
A signed-out page SHALL show only what the AppView serves a viewer who isn't signed in: the activity's Public fields, Public detail categories and streams, Public photos, its route with its hidden start and end and privacy zones left out, and the counts. Nothing SHALL hint at what is left out.

#### Scenario: Followers heart rate
- **WHEN** a visitor opens alice's Public ride whose Heart rate is Followers and Power Public
- **THEN** the page shows the power card and chart, and shows no heart rate card, figure or placeholder

#### Scenario: Hidden ends
- **WHEN** alice's ride starts inside her privacy zone
- **THEN** the route on the signed-out page leaves that part out, as it does for any viewer but alice

### Requirement: Counts and Public comments, nothing else of other people
A signed-out page SHALL show the like, repost and comment counts served to a viewer who isn't signed in, and the comments written for everyone by accounts that are served, unhidden and haven't opted out (`profile/signed-out-visibility`), read only. It SHALL NOT show who liked, reposted or quoted, Together with, or club names.

#### Scenario: A Followers comment
- **WHEN** alice's Public ride has a comment from ben for everyone and one from cleo for Followers
- **THEN** the visitor sees ben's comment, not cleo's, and the comment count counts the comments shown

#### Scenario: An opted-out commenter
- **WHEN** dan, who turned off showing to people who aren't signed in, commented for everyone on alice's ride
- **THEN** the visitor doesn't see dan's comment

#### Scenario: Likes
- **WHEN** the visitor chooses the like count
- **THEN** no list of likers opens; the sign-in prompt does

### Requirement: The sign-in card says what signing in adds
A signed-out page SHALL show one card after the social counts naming the author ("See more from alice"), saying that signing in lets them like, comment and follow and that Activity Tracker keeps their training in their own ATProto account, with Sign in and Create an account. Under 600dp, Create an account SHALL be a link under Sign in.

#### Scenario: Wide window
- **WHEN** a visitor opens a shared ride in a 1440dp window
- **THEN** the card sits in the side pane after the counts, with Sign in filled and Create an account beside it

#### Scenario: Sign in from the card
- **WHEN** the visitor chooses Sign in on the card
- **THEN** the front page opens with the handle field focused, and the ride opens again once they've signed in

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

### Requirement: A link that can't show signed out asks to sign in as before
A link to an activity or post the AppView doesn't serve to a viewer who isn't signed in (not Public, opted out, taken down, an account that isn't served, or gone) SHALL show the front page with the shared-link notice exactly as a link did before this change, so a visitor can't tell those cases apart.

#### Scenario: Followers ride
- **WHEN** a visitor opens a link to alice's Followers ride
- **THEN** the front page shows "Someone shared an activity with you", the same as for a link to a ride that doesn't exist

#### Scenario: Loading failed
- **WHEN** the AppView can't be reached while the page loads
- **THEN** the page shows the failure with a retry, under the sky, with the footer

### Requirement: Signed-out pages read without a session
A signed-out page SHALL read from the AppView without service auth and SHALL write nothing: no record, no outbox entry, no local database row. Signing in SHALL replace it with the signed-in page.

#### Scenario: No writes
- **WHEN** a visitor opens and scrolls a shared ride
- **THEN** no request carries an authorization header and nothing is stored on the device

### Requirement: The AppView serves a viewer who isn't signed in only what anyone may see
A query without a viewer SHALL be answered as for a stranger with no follows: Public rows only, no tier space, nothing of an account that isn't served or of a taken-down record, and nothing of an athlete who opted out (`profile/signed-out-visibility`). What a viewer who isn't signed in gets per feature SHALL be listed in the privacy catalogue.

#### Scenario: Activity query
- **WHEN** `getActivity` is called without service auth for alice's Public ride
- **THEN** it returns the ride with its Public fields and counts, and no Followers, Mutuals or Only me data

#### Scenario: Opted-out athlete
- **WHEN** `getActivity` is called without service auth for a Public ride of an athlete who opted out
- **THEN** the answer is `NotFound`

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
