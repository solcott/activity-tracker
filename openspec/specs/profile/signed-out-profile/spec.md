# profile/signed-out-profile Specification

## Purpose

What an athlete's profile shows on the web to a visitor who isn't signed in: who they are, their counts, and their Public activities and posts, with every act asking to sign in.

## Requirements

### Requirement: A profile opens signed out on the web
On the web, a visitor who isn't signed in and opens a link to a profile (`/profile/{actor}`, by DID or handle) SHALL see that profile's page when the AppView serves the profile to a viewer who isn't signed in. Its other pages (follow lists, goals, climbing) SHALL keep waiting for sign-in.

#### Scenario: Shared profile
- **WHEN** a visitor who isn't signed in opens `/profile/alice.test` on the web
- **THEN** alice's profile page shows, with no sign-in form in front of it

#### Scenario: Followers list
- **WHEN** the visitor opens a link to alice's followers list
- **THEN** the front page shows with the shared-link notice

### Requirement: The signed-out header shows who the athlete is
The signed-out profile's header SHALL be the portrait (`profile/profile-page`) and SHALL show the athlete's photo, name, handle, outside verification, bio, the About details served at Public, their sports and join date, and the activity, follower and following counts the AppView serves a viewer who isn't signed in. It SHALL show no Follows you, follow request, inbox, own-visibility or edit controls, and no week summary, goals card or climbing card.

#### Scenario: Header
- **WHEN** a visitor opens alice's profile, whose bio is Public and whose city is Followers
- **THEN** the header shows her portrait with her name and handle, her bio and counts, and no city and no placeholder for it

#### Scenario: Own tools absent
- **WHEN** a visitor opens alice's profile
- **THEN** no Edit profile, week summary, goals card or More menu shows

### Requirement: The signed-out profile lists Public activities and posts
The signed-out profile SHALL offer the Activities and Posts tabs only, each listing, newest first and paged, what the AppView serves a viewer who isn't signed in: the athlete's Public activities as cards and their Public posts, drawn as on the signed-in page.

#### Scenario: Mixed visibility
- **WHEN** alice has three Public runs and one Followers ride
- **THEN** the Activities tab lists the three runs and nothing hints at the ride

#### Scenario: Posts
- **WHEN** the visitor chooses Posts
- **THEN** alice's Public posts list, newest first

#### Scenario: No Public activities
- **WHEN** an athlete has no Public activity
- **THEN** the Activities tab shows the same empty state a signed-in stranger sees

### Requirement: Follow on a signed-out profile asks to sign in
The signed-out header SHALL offer Follow, outlined, since the card's Sign in is the page's one filled button. Follow, a count, an activity or post card, and every other link on the page SHALL ask to sign in by the signed-out pages' pattern; Follow's ask SHALL read "Sign in to follow {name}".

#### Scenario: Follow
- **WHEN** the visitor chooses Follow on alice's profile
- **THEN** the front page's sky reads "Sign in to follow Alice Rivera", nothing is followed, and back returns to her profile

#### Scenario: An activity card
- **WHEN** the visitor chooses one of alice's Public runs in the list
- **THEN** the run's signed-out page opens, as its own link would

### Requirement: The profile's sign-in card
The signed-out profile SHALL show one sign-in card after the header's counts, titled "See more from {name}", saying that signing in lets them follow {name} and see who they follow and that Activity Tracker keeps their training in an account they own, with Sign in and Create an account as on the activity page's card.

#### Scenario: Wide window
- **WHEN** a visitor opens alice's profile in a 1440dp window
- **THEN** the card sits in the header pane under the counts, with Sign in filled and Create an account beside it

#### Scenario: Narrow window
- **WHEN** the window is 400dp wide
- **THEN** the card sits under the counts, above the tabs, with Create an account a link under Sign in

### Requirement: A profile that can't show signed out asks to sign in as before
A link to a profile the AppView doesn't serve to a viewer who isn't signed in (opted out, taken down, an account that isn't served, or unknown) SHALL show the front page with the shared-link notice, the same for every reason.

#### Scenario: Opted out
- **WHEN** bob has turned off showing to people who aren't signed in and a visitor opens his profile's link
- **THEN** the front page shows "Someone shared a profile with you", the same as for a handle that doesn't exist
