# feed/link-previews Specification

## Purpose
Makes a shared link to an activity, post, profile or segment read well wherever it lands: the AppView answers the link's path with a page whose Open Graph and Twitter card tags give a title, description and image built only from what a signed-out viewer may see, and anything else gets the site's own card.

## Requirements

### Requirement: Shareable paths answer with preview tags
The AppView SHALL answer a GET of a shareable path on its public host with an HTML page whose head carries `og:title`, `og:description`, `og:image`, `og:image:width`, `og:image:height`, `og:image:alt`, `og:url`, `og:site_name`, `og:type`, `twitter:card` (`summary_large_image`) and a canonical link. The shareable paths are an activity's, a post's, a profile's, a segment's and a trail's canonical paths (ui/deep-links).

#### Scenario: A crawler reads an activity link
- **WHEN** a link-preview crawler fetches `https://<appview host>/profile/did:plc:abc/activity/3kx` for a Public activity
- **THEN** the answer is HTML whose `og:title` is the activity's title, whose `og:url` and canonical link are that same URL, and whose `twitter:card` is `summary_large_image`

#### Scenario: A handle in the path
- **WHEN** a crawler fetches `/profile/alice.bsky.social/activity/3kx`
- **THEN** the handle is resolved and the tags are the activity's, with `og:url` written with alice's DID

#### Scenario: A trail link
- **WHEN** a crawler fetches `/trail/did:plc:abc/3kt` for a trail served signed out
- **THEN** the answer is HTML whose `og:title` is the trail's name

#### Scenario: Not a shareable path
- **WHEN** a crawler fetches a path that is a link but not one of the five kinds, such as a club's page
- **THEN** the answer carries the site's card

### Requirement: A preview shows only what a signed-out viewer sees
Every title, description and image in a preview SHALL come from the AppView's answer to a viewer who isn't signed in, so it SHALL show nothing that signed-out page would not. A subject that answer doesn't serve SHALL get the site's card, the same for every reason, so a preview never shows that a non-public, opted-out, taken-down, unserved or missing subject exists.

#### Scenario: Followers activity
- **WHEN** a crawler fetches the link to alice's Followers ride
- **THEN** the answer carries the site's card, identical to the answer for a ride that doesn't exist

#### Scenario: Opted out of signed-out viewing
- **WHEN** bob has turned on hiding from people who aren't signed in, or carries Bluesky's `!no-unauthenticated` self-label, and a crawler fetches his Public run's link or his profile's
- **THEN** the answer carries the site's card

#### Scenario: Taken down
- **WHEN** a moderator takes down a Public post and a crawler then fetches its link
- **THEN** the answer carries the site's card

#### Scenario: A detail narrower than the activity
- **WHEN** a Public activity keeps its heart rate at Only me
- **THEN** nothing in its preview mentions heart rate

### Requirement: Preview wording per page kind
Each kind SHALL be titled and described as follows, with the athlete's display name falling back to their handle. An activity: its title; "{name}'s {sport} · {distance} · {time} · {date}", each figure left out when the activity has none. A post: "{name} on Activity Tracker"; the post's text. A profile: "{name} (@{handle})"; the bio, or "{name}'s activities on Activity Tracker". A segment: its name; "{sport} segment · {distance} · {gain}". A trail: its name; "{sport} trail · {distance} · {segment count} segments", each figure left out when it has none.

#### Scenario: Activity description
- **WHEN** alice's Public run "Morning run on Lone Peak" covered 12.4 km in 1:02:15 on 20 December 2026
- **THEN** its description is "Alice Rivera's run · 12.4 km · 1:02:15 · 20 Dec 2026"

#### Scenario: Strength session
- **WHEN** a Public strength session has a time but no distance
- **THEN** its description names the sport, time and date and no distance

#### Scenario: Profile without a bio
- **WHEN** a profile has no bio
- **THEN** its description is "{name}'s activities on Activity Tracker"

#### Scenario: Trail
- **WHEN** "Ann's" is a 6.2 km hiking trail with 4 segments
- **THEN** its title is "Ann's" and its description is "Hike trail · 6.2 km · 4 segments"

#### Scenario: Long text
- **WHEN** a post's text or a bio is longer than 200 characters
- **THEN** the description is cut at the last word boundary before 200 characters and ends with an ellipsis

### Requirement: Preview figures are metric
A preview's figures SHALL be metric (kilometres, metres, a time as hours, minutes and seconds) whatever units the athlete or the visitor chose, since a crawler has no viewer and the athlete's unit choice isn't public.

#### Scenario: Athlete uses miles
- **WHEN** an athlete who chose imperial units shares a 10 km run
- **THEN** its preview says 10 km

### Requirement: The site's card
A link with no preview of its own SHALL get the site's card: title "Activity Tracker", the front page's one-line description, the site's image, and `og:url` the requested URL. The web app's own page SHALL carry the same tags, so a link to its origin reads the same.

#### Scenario: Unknown path
- **WHEN** a crawler fetches a link to Settings
- **THEN** the answer carries the site's card

### Requirement: The preview image
An activity's image SHALL be its first photo the signed-out page shows, else a route card. A segment's SHALL be a route card. A trail's SHALL be its official photo, else a route card of its path. A profile's SHALL be a small card with the avatar, else one with the athlete's initial. A route card is 1200 by 630: the web shell's violet sky over its two ranges, the wordmark, the title and the name and sport, up to three figures, and the route as a white line.

#### Scenario: Activity with photos
- **WHEN** a Public activity's first photo is Public
- **THEN** its `og:image` is that photo, sized for a link card

#### Scenario: Activity without photos
- **WHEN** a Public ride has a route and no photo
- **THEN** its `og:image` is its route card, with the ride's distance, time and elevation gain

#### Scenario: No route
- **WHEN** a Public strength session has no route and no photo
- **THEN** its route card shows the sport's icon where the route would be

#### Scenario: Trail without a photo
- **WHEN** a trail has no official photo
- **THEN** its `og:image` is a route card drawing its path, with its distance and segment count

### Requirement: The route card draws only the served route
A route card SHALL draw the route exactly as the signed-out page is served it, so a hidden start or end and the parts inside a privacy zone are never drawn, and it SHALL draw no basemap, place name or coordinate.

#### Scenario: Hidden ends
- **WHEN** a Public run hides its start and end
- **THEN** its route card draws the served line, without the hidden ends

### Requirement: Preview images change and go with the subject
A preview image SHALL be answered only while its subject is served signed out, by the same rule as the page, and SHALL NOT be stored past that: a subject made non-public, taken down, hidden or deleted SHALL stop answering its image within the image's cache lifetime, which SHALL be at most one hour.

#### Scenario: Made Followers only
- **WHEN** alice changes a Public ride to Followers
- **THEN** within an hour its preview image URL answers as not found

### Requirement: Browsers go on to the page
A browser that opens a shareable path on the AppView's host SHALL be taken to the same path on the web app, so the page opens as before; when no web app is configured, the page SHALL say what the link is and offer nothing else. Crawlers read the tags without following it.

#### Scenario: Web app configured
- **WHEN** a visitor's browser opens an activity link on the AppView's host
- **THEN** it opens the web app at the same path, which shows the signed-out activity page

#### Scenario: Phone with the app
- **WHEN** someone with the app taps the link on a phone
- **THEN** the app opens the page, as App Links and Universal Links do today

### Requirement: Previews are limited and not indexed
Preview pages and images SHALL be rate limited per client address like the AppView's other public routes, and every preview page SHALL keep `robots: noindex`.

#### Scenario: Indexing
- **WHEN** a search engine fetches an activity link
- **THEN** the page carries `noindex`
