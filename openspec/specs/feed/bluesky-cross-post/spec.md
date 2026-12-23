# feed/bluesky-cross-post Specification

## Purpose
Lets the owner of a Public activity post it to Bluesky, as a post of their own with the activity's link card, showing nothing beyond the activity's signed-out page, and keeps track of that post so the activity page can show it and offer to delete it when the activity stops being Public.

## Requirements

### Requirement: Only the owner of a Public activity can post it
The app SHALL offer Post to Bluesky only to the signed-in owner of an activity whose visibility is Public. It SHALL never post anything without the athlete pressing Post in the composer, and SHALL offer no setting that posts automatically.

#### Scenario: Own Public run
- **WHEN** alice opens her own Public run
- **THEN** its Share menu offers Post to Bluesky

#### Scenario: Own Followers ride
- **WHEN** alice opens her own Followers ride
- **THEN** nothing on its page offers Post to Bluesky

#### Scenario: Someone else's Public run
- **WHEN** bob opens alice's Public run
- **THEN** nothing on its page offers Post to Bluesky

### Requirement: The composer starts from the title and the link
Post to Bluesky SHALL open a composer whose text starts as the activity's title, a blank line, and the activity's canonical link (ui/share-link). An activity without a title SHALL use its link preview's title in its place, or start as the link alone while there is no preview to read, and the preview's title SHALL NOT replace text the athlete has typed. The athlete MAY edit the text freely. The composer SHALL count the text in graphemes against Bluesky's limit of 300, SHALL show the count, and SHALL hold Post back while the text is blank or over the limit.

#### Scenario: Prefilled text
- **WHEN** alice opens the composer on her run "Sunrise loop"
- **THEN** the text reads "Sunrise loop", a blank line, and the run's canonical link, and the count shows how many of 300 it uses

#### Scenario: Untitled run
- **WHEN** alice opens the composer on her indoor track run with no title
- **THEN** the text reads the preview's title "Indoor Track Run", a blank line, and the run's canonical link

#### Scenario: Over the limit
- **WHEN** alice's text reaches 301 graphemes
- **THEN** the count shows it is over, and Post is unavailable until she shortens it

#### Scenario: Link removed
- **WHEN** alice deletes the link from the text and presses Post
- **THEN** the post is written with her text and the link card, with no link facet

### Requirement: The card is the activity's signed-out preview
The composer SHALL show the link card as Bluesky draws one: an image, a title, a description and the link's host. The card's title, description and image SHALL be the ones the activity's link preview serves (feed/link-previews), so the post shows nothing the activity's signed-out page would not. When the preview can't be read, the composer SHALL show the card without an image and the post SHALL carry the card without one.

#### Scenario: Run with a route
- **WHEN** alice opens the composer on her Public run with a route
- **THEN** the card shows the run's route card image, its preview title and description, and the AppView's host

#### Scenario: Preview unreachable
- **WHEN** the preview can't be fetched while alice composes
- **THEN** the card shows the title and description with no image, and Post still works

### Requirement: What the post holds
Posting SHALL write one `app.bsky.feed.post` record to the athlete's own repo, through the app's outbox with a client-generated record key, holding the composer's text, a link facet over the canonical link wherever it appears in the text, the creation time, a language when the device names one, and an `app.bsky.embed.external` card with the canonical link, the card's title and description, and its image uploaded as a blob in the athlete's repo first. It SHALL hold nothing else from the activity.

#### Scenario: Post written
- **WHEN** alice presses Post with the prefilled text
- **THEN** her repo holds an `app.bsky.feed.post` whose text is the composer's, whose facet links the canonical link, and whose external embed carries the link, the title, the description and the uploaded image

#### Scenario: Offline
- **WHEN** alice presses Post while offline
- **THEN** the composer closes, the page shows the post as on its way, and the outbox writes it once she is back online

#### Scenario: App restarted while the post waits
- **WHEN** alice restarts the app before the post is written and opens the run
- **THEN** the page still shows the post as on its way, and doesn't offer Post to Bluesky again

### Requirement: The activity records its post
Once its post is written, the activity record SHALL name it in a public field holding the post's AT-URI and CID. The field SHALL stay on the record when the athlete edits the activity, and SHALL move with the record if its visibility changes. Rebuilding a combined activity SHALL keep the post it names, and SHALL never take a member's. Only the athlete's own `app.bsky.feed.post` records SHALL be named.

When the owner opens a posted activity, the app SHALL look for the named post in their own repo. When it isn't there, the app SHALL treat the activity as not posted: Post to Bluesky is offered again, and nothing offers to delete the post. A post still waiting to upload, or a repo that can't be read, SHALL NOT count as gone.

#### Scenario: Posted state
- **WHEN** alice has posted her run and opens it on another of her devices
- **THEN** its Share menu shows "Posted to Bluesky", which opens the post on Bluesky

#### Scenario: Edited after posting
- **WHEN** alice renames her posted run
- **THEN** the run still names its post, and the post on Bluesky is unchanged

#### Scenario: Recording added to a posted combined activity
- **WHEN** alice adds a third recording to her posted combined ride
- **THEN** the rebuilt ride still names its post

#### Scenario: Post deleted in Bluesky
- **WHEN** alice deletes the post in Bluesky's own app and opens her run again
- **THEN** its Share menu offers Post to Bluesky

#### Scenario: Offline
- **WHEN** alice opens her posted run while her PDS can't be reached
- **THEN** its Share menu still shows "Posted to Bluesky"

### Requirement: The app asks for the post scope when it first posts
Writing a Bluesky post SHALL need the scope `repo:app.bsky.feed.post` with create and delete. A session whose grant lacks it SHALL show the sign-in-again notice in the composer instead of posting, and SHALL keep the composer's text through signing in again. Such a session SHALL NOT be offered to delete a post: the still-posted notice offers Sign in again in its place, and the narrowing and delete questions say that deleting the post takes signing in again.

#### Scenario: First post on an older session
- **WHEN** alice, signed in before this change, presses Post
- **THEN** the composer asks her to sign in again to allow posting to Bluesky, and her text is kept

#### Scenario: Deleting a post on an older session
- **WHEN** alice, on a device signed in before this change, opens her narrowed run that is still posted
- **THEN** the notice offers Sign in again in place of Delete post, and no delete is queued

### Requirement: A post outlives its activity's Public visibility, and the app offers to delete it
A post SHALL stay on Bluesky when its activity is narrowed from Public or deleted; it is the athlete's. When the athlete narrows a posted activity from Public, or deletes it, the app SHALL offer to delete the Bluesky post as well, defaulting to keeping it. While a posted activity isn't Public, its page SHALL show the owner a notice offering to delete the post. Deleting it SHALL delete the post record through the outbox and clear the activity's field. The preview behind the post's card SHALL then show the site's card (feed/link-previews).

#### Scenario: Narrowed to Followers
- **WHEN** alice changes her posted run from Public to Followers
- **THEN** the app asks whether to also delete the Bluesky post, and keeping it leaves the post on Bluesky with the site's card behind its link

#### Scenario: Notice on a narrowed activity
- **WHEN** alice opens her posted run after narrowing it to Followers and keeping the post
- **THEN** the page shows her a notice that the run is still posted to Bluesky, with Delete post

#### Scenario: Deleted activity
- **WHEN** alice deletes her posted run and chooses to delete the post too
- **THEN** both the run and the Bluesky post are deleted

### Requirement: Replies stay on Bluesky
The app SHALL not read the post's likes, reposts or replies, and SHALL not show them on the activity. The composer SHALL say so in one line.

#### Scenario: Composer note
- **WHEN** alice opens the composer
- **THEN** it says that replies and likes stay on Bluesky
