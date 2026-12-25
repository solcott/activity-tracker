## ADDED Requirements

### Requirement: Mentions in a club reach only those who may read them
A mention in a club's thread, or in a comment on one, SHALL be listed only while the athlete may read that club's discussions, and only while the thread or comment is one they're shown there; one the club took down SHALL NOT be. Neither the list nor the count SHALL say that one was left out.

#### Scenario: Clubmates
- **WHEN** alice mentions Dana, a clubmate who admits only mutuals, in a thread
- **THEN** Dana's Inbox lists it as "Alice mentioned you"

#### Scenario: Leaving
- **WHEN** Dana leaves the club
- **THEN** the item leaves their Inbox and its count, and is back in its place if they rejoin

#### Scenario: The writer has left
- **WHEN** alice leaves the club, and Dana stays and admits only mutuals
- **THEN** the item leaves Dana's Inbox

#### Scenario: Someone who isn't in the club
- **WHEN** another app writes a thread that mentions Dan, who isn't a member
- **THEN** Dan's Inbox doesn't list it, and its count doesn't change

#### Scenario: A thread taken down
- **WHEN** the club takes down the thread that mentions Dana
- **THEN** the item leaves Dana's Inbox

### Requirement: A discussion's row keeps its club's name
Where a discussion's title, its club's name and the time are too long for a row's line, the title SHALL be cut, and never the club's name or the time. At large text sizes the club's name and the time SHALL wrap under the title instead.

#### Scenario: A long title
- **WHEN** the thread's title fills the line by itself
- **THEN** the title ends in an ellipsis, and the club's name and the time show whole

#### Scenario: Large text
- **WHEN** the device's text is at its largest
- **THEN** the club's name and the time are under the title, whole

### Requirement: A club's mention is the club's
A mention in a club's description SHALL be listed with the club's square picture and name, as "Lone Peak Riders mentioned you", over the words around the athlete's name and "In the club's description". The manager who wrote it SHALL NOT be named. Choosing it SHALL open the club's page on About. It SHALL be listed only while the athlete may open that page and the mention counts (`graph/mention-policy`).

#### Scenario: Named in the description
- **WHEN** an admin saves a description that mentions Dana, a member
- **THEN** Dana's Inbox lists the club's mention, naming no admin, and choosing it opens the club's About

#### Scenario: The admin names themselves
- **WHEN** an admin mentions themselves in the description
- **THEN** their own Inbox lists it, as it is the club that wrote it

#### Scenario: No longer a member
- **WHEN** Dana leaves the club, having chosen that only mutuals can mention them
- **THEN** the item leaves their Inbox

#### Scenario: An unrelated edit
- **WHEN** an admin changes the club's sports, its photo, or another part of the description
- **THEN** Dana's item stays where it was, and stays seen

## MODIFIED Requirements

### Requirement: What reaches the Inbox
The Inbox SHALL list, for an athlete, each activity's description, post, bio, trail, crag or water spot report's note, club thread and club's description that mentions them, and each comment that:
- mentions them, on an activity, on a post or in a club discussion, or
- answers a comment of theirs directly, on an activity, on a post or in a club discussion, or
- is on an activity or a post of theirs, replies between other people included.

The athlete's own comments and texts SHALL NOT be listed.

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

#### Scenario: A mention in a description
- **WHEN** carol mentions alice in the description of her own ride, which alice may see
- **THEN** alice's Inbox lists it as "Carol mentioned you"

#### Scenario: A mention in a report
- **WHEN** dan mentions alice in the note of a trail report
- **THEN** her Inbox lists it as "Dan mentioned you"

#### Scenario: A mention in a club discussion
- **WHEN** bob mentions alice in a comment on a thread of a club they're both in
- **THEN** her Inbox lists it as "Bob mentioned you"

#### Scenario: A comment on their own thread
- **WHEN** bob comments on alice's thread without mentioning or answering her
- **THEN** her Inbox doesn't list it, and the club's Discussions count it as before

### Requirement: What a row says
A row SHALL show the writer's picture and name, why it is listed, up to two lines of the comment, where it was written and when. An activity SHALL be named by its title, or its type when untitled, with whose it is; a post by whose it is; a discussion by its title and its club. Mentions in the text SHALL be coloured and not be links of their own. Each comment SHALL have a row of its own.

#### Scenario: On someone else's ride
- **WHEN** carol mentions alice on Dan's "Ridge loop" twenty minutes ago
- **THEN** the row reads "Carol mentioned you", her words, and "On Dan's Ridge loop · 20 minutes ago"

#### Scenario: On her own
- **WHEN** fay comments on alice's "Ridge loop"
- **THEN** the row says "On your Ridge loop"

#### Scenario: Three answers
- **WHEN** three people answer the same comment of alice's
- **THEN** there are three rows, each with its own words

#### Scenario: In a club thread
- **WHEN** alice mentions Dana in the thread "Saturday dawn patrol?" of Lone Peak Riders an hour ago
- **THEN** the row ends "In Saturday dawn patrol? · Lone Peak Riders · 1 hour ago"

#### Scenario: In a comment on a thread
- **WHEN** bob answers Dana in a comment there
- **THEN** the row ends "On Saturday dawn patrol? · Lone Peak Riders" and when

### Requirement: Choosing a row opens the comment
Choosing a row SHALL open the comment where it was written, as its link does (`feed/comments`, A comment has a link of its own). A mention in any other text SHALL open the page that text is on: the activity, the post, the profile, the list of reports with that report open, the club's thread, or the club's About. Going back SHALL return to the Inbox as it was left.

#### Scenario: Opening a mention
- **WHEN** alice chooses Carol's mention
- **THEN** the ride's comments open at Carol's, and Back returns her to the same place in the Inbox

#### Scenario: Opening a report's mention
- **WHEN** alice chooses Dan's mention in a report on Wiggly Woods that isn't the newest there
- **THEN** the segment's reports open with Dan's open to its note, and Back returns her to the same place in the Inbox

#### Scenario: Opening a mention in a crag report
- **WHEN** alice chooses Dan's mention in a report on Left Flank that isn't the newest there
- **THEN** the crag's reports open with Dan's open to its note

#### Scenario: Opening a mention in a thread
- **WHEN** Dana chooses alice's mention in a thread
- **THEN** the thread's page opens, and Back returns them to the same place in the Inbox

### Requirement: Older apps aren't sent what they can't show
An app SHALL be served and counted only the kinds of text it can show: one from before mentions in descriptions, posts, bios and reports comments alone, and one from before mentions in clubs no club's thread or description. Its list SHALL load as before, and its count SHALL match what it lists.

#### Scenario: An app not updated yet
- **WHEN** carol mentions alice in a ride's description, and alice's app is from before this
- **THEN** that app's Inbox loads without it and its count doesn't change, and the item is there, at its place, once she updates

#### Scenario: An app from before clubs' mentions
- **WHEN** alice mentions Dana in a thread, and Dana's app shows mentions in posts and not yet those in clubs
- **THEN** that app's list and count leave it out, and a mention in a comment on the thread is in both
