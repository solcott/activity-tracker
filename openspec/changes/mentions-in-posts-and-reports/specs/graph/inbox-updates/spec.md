# Spec Delta

## ADDED Requirements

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
An app from before mentions in these texts SHALL be served and counted comments alone, so its list loads as before and its count matches what it lists.

#### Scenario: An app not updated yet
- **WHEN** carol mentions alice in a ride's description, and alice's app is from before this
- **THEN** that app's Inbox loads without it and its count doesn't change, and the item is there, at its place, once she updates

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

## MODIFIED Requirements

### Requirement: What reaches the Inbox
The Inbox SHALL list, for an athlete, each activity's description, post, bio and trail, crag or water spot report's note that mentions them, and each comment that:
- mentions them, on an activity or a post, or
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

### Requirement: Choosing a row opens the comment
Choosing a row SHALL open the comment where it was written, as its link does (`feed/comments`, A comment has a link of its own). A mention in any other text SHALL open the page that text is on: the activity, the post, the profile, or the list of reports with that report open. Going back SHALL return to the Inbox as it was left.

#### Scenario: Opening a mention
- **WHEN** alice chooses Carol's mention
- **THEN** the ride's comments open at Carol's, and Back returns her to the same place in the Inbox

#### Scenario: Opening a report's mention
- **WHEN** alice chooses Dan's mention in a report on Wiggly Woods that isn't the newest there
- **THEN** the segment's reports open with Dan's open to its note, and Back returns her to the same place in the Inbox

#### Scenario: Opening a mention in a crag report
- **WHEN** alice chooses Dan's mention in a report on Left Flank that isn't the newest there
- **THEN** the crag's reports open with Dan's open to its note
