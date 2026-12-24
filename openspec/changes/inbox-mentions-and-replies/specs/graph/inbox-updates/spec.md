# graph/inbox-updates Specification

## Purpose

Tells an athlete who mentioned them, replied to them or commented on what they posted: which comments reach their Inbox, in what order, and what makes one seen.

## ADDED Requirements

### Requirement: What reaches the Inbox
The Inbox SHALL list, for an athlete, each comment that:
- mentions them, on an activity or a post, or
- answers a comment of theirs directly, on an activity, on a post or in a club discussion, or
- is on an activity or a post of theirs, replies between other people included.

The athlete's own comments SHALL NOT be listed.

#### Scenario: A mention
- **WHEN** carol mentions alice in a comment on Dan's ride
- **THEN** alice's Inbox lists it as "Carol mentioned you"

#### Scenario: A reply
- **WHEN** bob answers alice's comment on Bob's ride
- **THEN** her Inbox lists it as "Bob replied to you"

#### Scenario: A comment on their ride
- **WHEN** fay comments on alice's ride, and dan then answers fay there
- **THEN** alice's Inbox lists both, each as "commented"

#### Scenario: A reply further down
- **WHEN** alice's comment starts a thread on Dan's ride, bob answers it, and erin answers bob
- **THEN** alice's Inbox lists bob's reply and not erin's

#### Scenario: Her own comment
- **WHEN** alice comments on her own ride
- **THEN** her Inbox doesn't list it

#### Scenario: A reply in a club discussion
- **WHEN** a clubmate answers alice's comment in a club discussion she may read
- **THEN** her Inbox lists it, naming the discussion and the club

### Requirement: Each comment is listed once, with one reason
A comment SHALL be listed once, with the first reason that holds: a mention, then a reply, then a comment on the athlete's own activity or post. A mention SHALL count only while the athlete admits its writer's mentions (`graph/mention-policy`). A reply and a comment on their own SHALL NOT depend on that choice. A reason a client doesn't know SHALL be shown as a comment, and never hide the item.

#### Scenario: A reply that mentions
- **WHEN** bob answers alice's comment and mentions her in the answer
- **THEN** it is listed once, as "Bob mentioned you"

#### Scenario: A mention the setting refuses
- **WHEN** alice admits only mutuals, and gus, who isn't one, mentions her on Dan's ride
- **THEN** her Inbox doesn't list it

#### Scenario: A refused mention in a reply
- **WHEN** gus's comment there is also an answer to alice's own
- **THEN** it is listed, as "Gus replied to you"

### Requirement: Only what the athlete may read is listed
A comment SHALL be listed only while the athlete may read it where it was written, judged each time the list or the count is read: its audience and its thread's, the activity, post or discussion it is on, blocks and mutes, labels and take-downs. One the subject's athlete has hidden SHALL NOT be listed for anyone. Neither the list nor the count SHALL say that something was left out. A page MAY come back short, with more to follow, when it met many comments in a row that the athlete may not read; the app SHALL then read on, and the count SHALL count no further than the list looks in one page.

#### Scenario: Can't see the ride
- **WHEN** carol mentions alice on a Followers ride of Dan's, and alice doesn't follow Dan
- **THEN** alice's Inbox doesn't list it, the count doesn't change, and no page is short or empty because of it

#### Scenario: Let in later
- **WHEN** Dan then accepts alice as a follower
- **THEN** the mention is in her list, at its own time

#### Scenario: Muted
- **WHEN** alice mutes bob
- **THEN** bob's replies leave her Inbox and its count, and come back if she unmutes them

#### Scenario: Deleted
- **WHEN** a listed comment is deleted, or the ride it is on is
- **THEN** it leaves the list and the count

#### Scenario: Left the club
- **WHEN** alice leaves a club whose discussion held a reply to her
- **THEN** the reply leaves her Inbox

### Requirement: Newest first, a page at a time
Items SHALL be listed by when the AppView first held the comment, newest first, a page at a time. A comment it first holds more than 7 days after it was written SHALL take its place by when it was written, so older comments arriving together aren't listed as new. A later change to a comment SHALL NOT move it.

#### Scenario: Written offline
- **WHEN** bob answers alice at 9:00 AM without a connection and the reply is sent at 11:00 AM
- **THEN** it is listed above a comment that arrived at 10:00 AM

#### Scenario: Years of comments arrive
- **WHEN** an account's older comments are indexed for the first time
- **THEN** they take their places by when they were written

#### Scenario: More than a page
- **WHEN** alice scrolls to the end of the first page
- **THEN** the next page follows, without an item repeated or skipped

### Requirement: What a row says
A row SHALL show the writer's picture and name, why it is listed, up to two lines of the comment, where it was written and when. An activity SHALL be named by its title, or its type when untitled, with whose it is; a post by whose it is; a discussion by its title and club. Mentions in the text SHALL be coloured and not be links of their own. Each comment SHALL have a row of its own.

#### Scenario: On someone else's ride
- **WHEN** carol mentions alice on Dan's "Ridge loop" twenty minutes ago
- **THEN** the row reads "Carol mentioned you", her words, and "On Dan's Ridge loop · 20 minutes ago"

#### Scenario: On her own
- **WHEN** fay comments on alice's "Ridge loop"
- **THEN** the row says "On your Ridge loop"

#### Scenario: Three answers
- **WHEN** three people answer the same comment of alice's
- **THEN** there are three rows, each with its own words

### Requirement: Choosing a row opens the comment
Choosing a row SHALL open the comment where it was written, as its link does (`feed/comments`, A comment has a link of its own). Going back SHALL return to the Inbox as it was left.

#### Scenario: Opening a mention
- **WHEN** alice chooses Carol's mention
- **THEN** the ride's comments open at Carol's, and Back returns her to the same place in the Inbox

### Requirement: Opening the Inbox makes items seen
An item SHALL be new until the athlete has opened the Inbox with it listed. Once the list has loaded there, everything listed up to its newest item SHALL be seen. Items that were new when the Inbox opened SHALL keep their mark until the athlete leaves it. A list that failed to load SHALL make nothing seen. An item let in later whose place is before what was already seen SHALL NOT be new.

For an athlete who has seen nothing yet on any device, only items from the last 30 days SHALL be new.

#### Scenario: The first time
- **WHEN** an athlete with years of comments on their activities opens the app for the first time since this list came
- **THEN** only the last 30 days' items are new, and the older ones are listed as seen

#### Scenario: Three new
- **WHEN** alice opens the Inbox with three new items
- **THEN** all three are marked new while she is there, including after she opens one and comes back, and none is the next time she opens it

#### Scenario: One arrives while it's open
- **WHEN** she refreshes the open Inbox and another item has arrived
- **THEN** it is marked new with the others, and is seen from then on

#### Scenario: The list doesn't load
- **WHEN** the list fails to load and she leaves
- **THEN** the items are still new

### Requirement: Seen follows the account
What an athlete has seen SHALL be kept as one time in a private record in their `self` space, readable only by them and the AppView, and SHALL apply on all their devices. It SHALL only move later: a device that comes back online with an earlier time SHALL NOT make items new again. The time SHALL come from the items listed, never from the device's clock. On the device itself it SHALL apply at once, offline included.

#### Scenario: Phone, then desktop
- **WHEN** alice opens the Inbox on her phone, and later opens the app on her desktop
- **THEN** the desktop marks nothing the phone showed as new

#### Scenario: An old change arrives late
- **WHEN** her tablet, offline since Monday, sends what it had seen then, after she read the Inbox on Wednesday
- **THEN** nothing becomes new again

#### Scenario: A clock that is wrong
- **WHEN** her phone's clock is an hour ahead as she opens the Inbox
- **THEN** a comment that arrives ten minutes later is still new

### Requirement: A session from before this list
The Inbox SHALL ask once, above its sections, to sign in again, with Sign in again, when the session lacks a permission this list needs, whatever else in the Inbox needs it too. A session that may read the list but not write the seen record SHALL list, mark and count items by what was seen on that device. A session that may not read the list SHALL show the rest of the Inbox as usual, with no failure and no empty text where the list would be.

#### Scenario: May read, may not save
- **WHEN** alice's older session may ask for the list but not write the seen record
- **THEN** its items are listed and seen on this device, and Sign in again shows at the top

#### Scenario: May not read
- **WHEN** her older session may not ask for the list, and a follow request waits
- **THEN** she can answer the request, Sign in again shows at the top, and nothing says that comments failed to load

#### Scenario: Signed in again
- **WHEN** she signs in again
- **THEN** the list shows, and the notice is gone

### Requirement: The count of what's new
The AppView SHALL serve how many items are new for the athlete, by the same rules the list follows, and whether there are any at all. Past 100 it SHALL say that there are more. It SHALL count only for the signed-in athlete.

#### Scenario: The count matches the list
- **WHEN** alice has two new items she may read and one she may not
- **THEN** the count is 2

#### Scenario: Very many
- **WHEN** she has 140 new items
- **THEN** the app shows 100+

### Requirement: Nothing listed yet
While nothing is listed, the section SHALL say what will show there, in one line.

#### Scenario: A new athlete
- **WHEN** gus, whose Inbox entry shows because they approve followers, opens it with nothing listed
- **THEN** it reads "Comments on your activities, replies to you and mentions of you show here."

### Requirement: Screen readers read a row as one sentence
A row SHALL be read as one phrase, beginning with "New" when it is marked: who, why, their words, where and when. It SHALL be one button.

#### Scenario: A new mention
- **WHEN** a screen reader reaches Carol's new mention
- **THEN** it reads "New. Carol mentioned you", her words, "On Dan's Ridge loop, 20 minutes ago"
