# graph/inbox-updates Specification

## Purpose

Tells an athlete who mentioned them, replied to them or commented on what they posted: which comments reach their Inbox, in what order, and what makes one seen.

## Requirements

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
Items SHALL be listed by when the AppView first held the comment or the mention, newest first, a page at a time. A comment or a text it first holds more than 7 days after it was written SHALL take its place by when it was written, so older ones arriving together aren't listed as new. A later change to a comment SHALL NOT move it.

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
The AppView SHALL serve how many items are new for the athlete, by the same rules the list follows, club updates included (`clubs/club-updates`) and likes and reposts left out (`graph/inbox-reactions`), and whether anything is listed at all. Past 100 it SHALL say that there are more. It SHALL count only for the signed-in athlete.

#### Scenario: The count matches the list
- **WHEN** alice has two new items she may read and one she may not
- **THEN** the count is 2

#### Scenario: Very many
- **WHEN** she has 140 new items
- **THEN** the app shows 100+

#### Scenario: Likes aren't counted
- **WHEN** she has one new mention, and new likes on two rides
- **THEN** the count is 1

### Requirement: Nothing listed yet
While nothing is listed, the section SHALL say what will show there, in one line.

#### Scenario: A new athlete
- **WHEN** gus, whose Inbox entry shows because they approve followers, opens it with nothing listed
- **THEN** it reads "Comments, mentions, likes and new followers show here."

### Requirement: Screen readers read a row as one sentence
A row SHALL be read as one phrase, beginning with "New" when it is marked: who, why, their words, where and when. It SHALL be one button.

#### Scenario: A new mention
- **WHEN** a screen reader reaches Carol's new mention
- **THEN** it reads "New. Carol mentioned you", her words, "On Dan's Ridge loop, 20 minutes ago"

### Requirement: A mention in a text is announced once
A mention in a text that isn't a comment SHALL be listed once for each text. It SHALL stay at its place, and stay seen, when the rest of the text is edited, when the activity or post is shown to another audience, and when the activity becomes part of a combined activity that keeps its description. An account named later, by an edit, SHALL be listed at the time of that edit. A name taken out SHALL leave the list.

#### Scenario: Added by an edit
- **WHEN** carol edits last month's ride today and mentions alice in it
- **THEN** alice's Inbox lists it at the top, as new

#### Scenario: Another word changed
- **WHEN** carol then corrects a word elsewhere in the description
- **THEN** alice's item stays where it was, and stays seen

#### Scenario: Shown to fewer
- **WHEN** carol changes the ride from Public to Mutuals, and alice is one of hers
- **THEN** alice's item stays where it was, and stays seen

#### Scenario: Combined
- **WHEN** carol combines the ride with another recording and the combined activity takes its description
- **THEN** alice's Inbox holds one item, in the same place, which opens the combined activity

#### Scenario: Taken out
- **WHEN** carol takes alice's name out of the description
- **THEN** the item leaves alice's list and count

### Requirement: Older apps aren't sent what they can't show
An app SHALL be served and counted only the kinds of item it can show: one from before mentions in descriptions, posts, bios and reports comments alone, one from before mentions in clubs no club's thread or description, one from before likes and follows none of what `graph/inbox-reactions` lists, and one from before club updates none of what `clubs/club-updates` lists. Its list SHALL load as before, and its count SHALL match what it lists.

#### Scenario: An app not updated yet
- **WHEN** carol mentions alice in a ride's description, and alice's app is from before this
- **THEN** that app's Inbox loads without it and its count doesn't change, and the item is there, at its place, once she updates

#### Scenario: An app from before clubs' mentions
- **WHEN** alice mentions Dana in a thread, and Dana's app shows mentions in posts and not yet those in clubs
- **THEN** that app's list and count leave it out, and a mention in a comment on the thread is in both

#### Scenario: An app from before likes
- **WHEN** bob likes alice's ride and fay follows her, and alice's app is from before both were listed
- **THEN** that app's Inbox loads as before with neither, and its count doesn't change

### Requirement: A mention in a text is listed to who may read it
A mention in a text that isn't a comment SHALL be listed only while the athlete may read that text on its own page, judged each time as a comment is: its audience, blocks and mutes, labels and take-downs. Neither the list nor the count SHALL say that one was left out.

#### Scenario: A description they can't see
- **WHEN** carol mentions alice in a Mutuals ride, and alice isn't one of Carol's mutuals
- **THEN** alice's Inbox doesn't list it and the count doesn't change

#### Scenario: Muted
- **WHEN** alice mutes dan, whose post mentions her
- **THEN** the item leaves her list and count, and comes back if she unmutes them

#### Scenario: The report is deleted
- **WHEN** dan deletes the trail report that mentions alice
- **THEN** it leaves her list and the count

### Requirement: What a row says of a text
For a mention in a text that isn't a comment, a row SHALL show up to two lines of it from shortly before the athlete's own name, starting at a whole word, with an ellipsis when that isn't the text's start. Under them it SHALL name the activity as for a comment, the post or bio by whose it is, or a report by its trail, crag or spot, and say when the item was placed. A label that warns about the text without hiding it SHALL show on the row as it does on a comment's.

#### Scenario: Far into a description
- **WHEN** carol's "Tuesday lap" has a long description that mentions alice near its end
- **THEN** the row shows "…" and the words around alice's name, over "In Carol's Tuesday lap" and when

#### Scenario: At the start
- **WHEN** dan's post begins "@alice.test found this one"
- **THEN** the row shows it from its start, with no ellipsis before it, over "In Dan's post"

#### Scenario: Labelled as spam
- **WHEN** a labeler alice follows labels dan's post as spam, and her setting for spam is to warn
- **THEN** the row shows the same notice as on a comment with that label

#### Scenario: A report and a bio
- **WHEN** alice is mentioned in a report on Wiggly Woods and in Erin's bio
- **THEN** the rows say "In a report on Wiggly Woods" and "In Erin's bio"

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
