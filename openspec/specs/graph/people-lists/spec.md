# graph/people-lists Specification

## Purpose

Says what every listed account shows (who they are to the viewer, their sports, their latest activity the viewer may see, and one action), how follow lists and search results are sectioned by relationship, and what the AppView serves for each listed account.

## Requirements

### Requirement: Listed accounts carry their sports and relationship
Every account a people list serves SHALL carry the athlete's listed `sports` when they have any: search (`searchActors`), the follower and following lists, follow requests, the blocked and muted lists, and an activity's inviters (`feed/activity-invites`). For a signed-in caller, it SHALL also carry `viewer`, with `following`, `followedBy` and `followRequested` as `getProfile` reports them (`graph/follow-requests`).

#### Scenario: Relationship
- **WHEN** alice and bob effectively follow each other, and alice opens carol's Followers, which include bob
- **THEN** bob's entry carries `viewer.following` and `viewer.followedBy`

#### Scenario: Signed out
- **WHEN** a signed-out client opens carol's Followers, which include bob
- **THEN** bob's entry carries his sports and no `viewer` or `latestActivity`

### Requirement: Listed accounts are filled per page
A listed account's `sports` and `viewer` SHALL be filled for a whole page in a bounded number of queries, not one per account. Other `actor.defs#profileViewBasic`s, such as an activity's or a comment's author, SHALL NOT be required to carry `viewer` or `latestActivity`.

#### Scenario: A page of followers
- **WHEN** alice opens carol's Followers
- **THEN** the page's sports and `viewer` are filled in a bounded number of queries, not one per account

### Requirement: Listed accounts carry their latest activity the viewer may see
`latestActivity` SHALL be the newest activity of that athlete a feed would show the caller: one they may see under `visibleTo`, not labelled `!hide` (`moderation/labels`), and not a recording or member listed under another activity. It SHALL have its URI, sport and distance. It SHALL carry the activity's start only when the caller may see that activity's Start time category.

#### Scenario: A public ride
- **WHEN** bob's newest activity is a public 42 km ride with a public start, and alice searches for bob
- **THEN** bob's result carries `latestActivity` with that ride's URI, sport `ride`, its distance and its start

#### Scenario: A followers-only activity
- **WHEN** bob's newest activity is Followers-only, his previous one is public, and alice doesn't follow bob
- **THEN** alice sees bob's previous, public activity as `latestActivity`

#### Scenario: Start time narrower than the activity
- **WHEN** bob's newest activity is public with its Start time category Only me
- **THEN** the `latestActivity` alice is served has its sport and distance and no start

### Requirement: When latest activity is absent
`latestActivity` SHALL be absent when the caller may see none of the athlete's activities, when the caller is signed out, and in `getBlocks` and `getMutes`.

#### Scenario: Nothing visible
- **WHEN** alice may see none of bob's activities
- **THEN** bob's row has no `latestActivity`

#### Scenario: Blocked
- **WHEN** alice blocked bob and opens her blocked accounts
- **THEN** bob is listed with no `latestActivity`

### Requirement: One person row for every listed account
Find athletes, Followers, Following, the Inbox's requests and invites, Join activity's inviter, and the blocked and muted lists SHALL draw each account as the same person row on every platform:
- its avatar, display name and handle;
- a relationship badge where the list isn't sectioned by relationship;
- its sports as icons;
- its latest activity line, as sport, how long ago and distance in the viewer's units, without how long ago when the start isn't served;
- one trailing action.

#### Scenario: A mutual in search
- **WHEN** alice and bob follow each other and alice searches "bo"
- **THEN** bob's row shows his avatar, "Bob", "@bob.test", the Mutual badge, his sport icons and "Ride · 2 days ago · 42 km"

#### Scenario: No start served
- **WHEN** bob's latest activity has no start served to alice
- **THEN** his row reads "Ride · 42 km"

### Requirement: A person row's relationship
A person row's relationship SHALL be Mutual when the viewer and the account follow each other effectively, Follows you when only the account follows the viewer, You follow when only the viewer follows the account, and none otherwise. No row SHALL show the viewer's own relationship to themselves.

#### Scenario: Only the account follows
- **WHEN** bob follows alice, alice doesn't follow bob, and alice searches "bo"
- **THEN** bob's row shows the Follows you badge

### Requirement: Following from a row
In Find athletes and the follow lists, each account other than the viewer SHALL offer Follow, Following when the viewer follows them, or Requested while the viewer's follow waits for approval, at the row's trailing edge. A tap SHALL follow, unfollow or cancel the request as the profile's button does, showing progress and unavailable while that is written. The row SHALL stay where it is until the list loads again.

#### Scenario: Following from search
- **WHEN** alice taps Follow on carol's row in search
- **THEN** the row's button reads Following once written, and carol stays in Others until alice searches again

#### Scenario: Approve-policy account
- **WHEN** alice taps Follow on dave's row and dave's policy is `approve`
- **THEN** the row's button reads Requested, and a tap cancels the request

#### Scenario: The viewer's own row
- **WHEN** alice appears in a list she is viewing
- **THEN** her row has no follow action

### Requirement: A row's follow button is secondary
Following SHALL be drawn as the secondary button, and no list SHALL draw a filled button on every row.

#### Scenario: Following in a list
- **WHEN** alice opens her Following
- **THEN** each row's Following is drawn as the secondary button, and no row has a filled button

### Requirement: Follow lists are sectioned by relationship
Followers SHALL list its accounts under Mutual, then Follows you. Following SHALL list them under Mutual, then You follow. Each section SHALL show the number of its accounts loaded so far, and sections with none SHALL be left out. The list's total SHALL stay under its title. Paging, the empty message and Remove (`graph/follow-requests`) SHALL work as before.

#### Scenario: Alice's followers
- **WHEN** alice opens her Followers, and she follows bob back but not carol
- **THEN** Mutual (1) lists bob, and Follows you (1) lists carol

#### Scenario: No mutuals
- **WHEN** none of alice's followers is followed back
- **THEN** there's no Mutual section

### Requirement: Someone else's follow lists
On someone else's lists, accounts SHALL be sectioned by their relationship to the viewer, and accounts with none SHALL be under Others, last.

#### Scenario: Someone else's following
- **WHEN** alice opens bob's Following, which has carol (who follows alice back) and dave (no relation to alice)
- **THEN** Mutual lists carol, and Others lists dave

### Requirement: Search results are sectioned
Search results SHALL list accounts the viewer follows (Mutual and You follow) under You follow, then everyone else under Others, each keeping the search's order inside its section, and leaving out a section with none. Blocked accounts SHALL stay out of results (`graph/blocks`).

#### Scenario: Searching "an"
- **WHEN** alice follows ann, and search for "an" finds ann and andy
- **THEN** You follow lists ann, and Others lists andy

### Requirement: Blocked and muted lists use person rows
The blocked and muted accounts lists SHALL draw each account as the person row with no latest activity and no relationship badge, with Unblock or Unmute as its trailing action, keeping their existing behaviour and words (`graph/blocks`, `graph/mutes`).

#### Scenario: A muted account
- **WHEN** alice opens her muted accounts and has muted bob
- **THEN** bob's row shows his avatar, name, handle and sports, and Unmute

### Requirement: People lists are native on iOS
On iOS Find athletes, Followers, Following and the blocked and muted lists SHALL draw the person row with the system's own list, section headers and navigation bar, in the shared lists' words, sections and counts, and Find athletes' field SHALL be the system's search field.

#### Scenario: Followers on iOS
- **WHEN** alice opens her Followers on iOS, with one mutual and one follower she doesn't follow
- **THEN** the system list has a Mutual (1) section and a Follows you (1) section, each row with Follow or Following at its trailing edge

### Requirement: Find athletes offers Bluesky follows before typing
Before the athlete types, Find athletes SHALL show a "People you follow on Bluesky" section with up to five suggestions (`graph/bluesky-suggestions`), under Recent when there are recent searches and with See all and Dismiss beside its heading, while there are suggestions and they haven't been dismissed on this device. Once the athlete types, the section SHALL give way to results.

#### Scenario: Before typing
- **WHEN** alice opens Find athletes with two recent searches and eight Bluesky suggestions
- **THEN** Recent lists her two searches, and under it "People you follow on Bluesky" lists five suggestions with See all and Dismiss

#### Scenario: Typing
- **WHEN** alice types "an"
- **THEN** only the search results show, sectioned as before

#### Scenario: Dismissed
- **WHEN** alice dismissed the suggestions on her feed
- **THEN** Find athletes shows no Bluesky section on this device

### Requirement: Find athletes is a page of its own
Finding people SHALL be a page titled Find athletes with a back button, opened from the bar of the athlete's own feed and own profile, the feed's Find athletes card and empty message, and desktop's toolbar field, on the tab it was opened from. It SHALL hold recent searches, Bluesky suggestions and results, and no places.

#### Scenario: From the feed
- **WHEN** alice opens Find athletes from the feed's bar and opens bob
- **THEN** bob's profile opens on the Feed tab, and back returns to Find athletes, then to the feed
