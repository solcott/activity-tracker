# graph/inbox-reactions Specification

## Purpose
Tells an athlete what people did with what they shared, and who follows them now: which likes, reposts, quotes, follows, approvals and joined activities reach their Inbox, how they are grouped and placed, and what each opens.

## Requirements
### Requirement: Likes reach the Inbox as one row for each thing liked
The Inbox's Latest list SHALL hold one row for each activity, post, comment and club thread of the athlete's that others like, however many like it. The row SHALL name the athlete who liked it last and say how many others did. When more than 500 like one thing, only the latest 500 SHALL be counted and the row SHALL say there are more.

#### Scenario: One like
- **WHEN** bob likes alice's "Ridge loop"
- **THEN** her Inbox lists "Bob liked your activity" over "Ridge loop" and when

#### Scenario: Several likes
- **WHEN** six others had liked it before bob
- **THEN** the same one row reads "Bob and 6 others liked your activity"

#### Scenario: Very many likes
- **WHEN** 3,000 athletes like alice's ride, bob last
- **THEN** its row reads "Bob and 499+ others liked your activity"

#### Scenario: A liked comment
- **WHEN** fay likes alice's comment on Dan's ride
- **THEN** a row reads "Fay liked your comment", with the comment's words

#### Scenario: A liked thread
- **WHEN** a clubmate likes alice's thread in a club she may read
- **THEN** a row says they liked her thread, naming the thread and the club

### Requirement: Reposts are grouped apart from likes
The list SHALL hold one row for each of the athlete's posts that others repost, by the same rules as likes. A post both liked and reposted SHALL have two rows.

#### Scenario: Liked and reposted
- **WHEN** bob likes alice's post, and dan and erin repost it, erin last
- **THEN** one row reads "Bob liked your post" and another "Erin and 1 other reposted your post"

### Requirement: A grouped row takes the place of its latest like
A grouped row SHALL be placed and dated by the latest like or repost the athlete is shown, so a later one brings it back to the top. Taking one back SHALL lower the count and SHALL NOT move the row up. The row SHALL go when none is left.

#### Scenario: A later like
- **WHEN** hal likes a ride a day after seven others, and other items have come since
- **THEN** its row returns to the top as "Hal and 7 others liked your activity", marked new

#### Scenario: The latest is taken back
- **WHEN** hal takes the like back
- **THEN** the row reads "Bob and 6 others liked your activity", at the place and time of bob's like

#### Scenario: The only one is taken back
- **WHEN** the one athlete who liked a comment of alice's takes it back
- **THEN** the row leaves her list

### Requirement: Likes and reposts don't call for attention
A new like or repost SHALL mark its row as new and SHALL NOT be in the count of what's new, in the Inbox's lead, or in the mark on You. Opening the Inbox SHALL make it seen as it does any other item.

#### Scenario: Only a like
- **WHEN** bob likes alice's ride and nothing else is new or waiting
- **THEN** You isn't marked, the Inbox leads with "Nothing waiting", and the like's row has the dot

#### Scenario: Seen
- **WHEN** she leaves the Inbox and opens it again
- **THEN** the row has no dot

### Requirement: Quotes reach the Inbox
The list SHALL hold a row of its own for each quote of a post of the athlete's, with the quote's words as a mention's row has them. Choosing it SHALL open the quote. A quote that also mentions the athlete, by a mention that counts, SHALL be listed once, as the mention.

#### Scenario: Quoted
- **WHEN** dan quotes alice's post with "This is the line to ride"
- **THEN** a row reads "Dan quoted your post" with those words, and choosing it opens dan's quote

#### Scenario: Quoted and mentioned
- **WHEN** dan's quote also names alice, who lets everyone mention her
- **THEN** it is listed once, as "Dan mentioned you"

### Requirement: New followers reach the Inbox
While the athlete's follow policy is `open`, the list SHALL hold a row for each athlete who effectively follows them. While it is `approve`, it SHALL hold none, since each was a request they answered. Choosing the row SHALL open the follower's profile.

#### Scenario: A new follower
- **WHEN** fay follows alice, whose policy is `open`
- **THEN** a row reads "Fay followed you", and choosing it opens fay's profile

#### Scenario: Approving followers
- **WHEN** alice's policy is `approve` and she approves fay's request
- **THEN** her list has no row for it

#### Scenario: Unfollowed
- **WHEN** fay stops following alice
- **THEN** the row leaves the list and the count, and nothing says why

### Requirement: An approved follow reaches the Inbox
When an athlete whose policy is `approve` approves the reader's waiting follow, the reader's list SHALL hold a row for it, which opens that athlete's profile. Approvals written for people who already followed SHALL NOT be listed.

#### Scenario: Approved
- **WHEN** gus approves alice's request
- **THEN** her list reads "Gus approved your request to follow"

#### Scenario: Gus turns approval on
- **WHEN** gus, whom alice already follows, starts approving followers
- **THEN** her list has no row for it

### Requirement: A follow or an approval is listed once for each pair
A follow taken back and made again, and an approval taken back and given again, SHALL be listed at its first place and SHALL NOT be new again.

#### Scenario: Followed again
- **WHEN** fay unfollows alice and follows her again a week after alice saw the first
- **THEN** the row is back where it was, and isn't new

### Requirement: An accepted activity invite reaches the Inbox
When an athlete joins an activity from the reader's invite (`feed/activity-invites`), the reader's list SHALL hold a row naming the reader's activity, which opens it. The row SHALL show nothing of the new activity. It SHALL go when the two are no longer paired.

#### Scenario: Joined
- **WHEN** carol joins alice's "Ridge loop" from her invite and keeps the copy to herself
- **THEN** alice's list reads "Carol joined your activity" over "Ridge loop", and choosing it opens alice's own

### Requirement: Only what the athlete may know is listed
Each like, repost, quote, follow, approval and join SHALL be listed, counted and named only while the athlete would be shown it elsewhere in the app, judged each time: audiences, blocks, labels and take-downs. Those by someone they mute SHALL be left out too. Neither a row, its count nor its place SHALL say that one was left out.

#### Scenario: A muted athlete likes a ride
- **WHEN** alice mutes hal, whose like was the latest of eight
- **THEN** the row reads "Bob and 6 others liked your activity", at the place of bob's like

#### Scenario: A follower who can no longer see it
- **WHEN** an athlete who liked alice's Followers ride stops following her
- **THEN** their like isn't counted or named

#### Scenario: A club she left
- **WHEN** alice leaves a club where her thread was liked
- **THEN** the row leaves her list

### Requirement: What isn't told
The Inbox SHALL NOT tell an athlete that someone declined their request or invite, stopped following them, removed them as a follower, blocked or muted them, hid their comment, or took back a like or a repost.

#### Scenario: A declined invite
- **WHEN** carol declines alice's invite to join a ride
- **THEN** nothing in alice's Inbox changes

### Requirement: Choosing a grouped row opens what was liked
Choosing a like's or a repost's row SHALL open the thing itself: the activity, the post, the comment where it was written, or the club's thread. Going back SHALL return to the Inbox as it was left.

#### Scenario: A liked comment
- **WHEN** alice chooses "Fay liked your comment"
- **THEN** the ride's comments open at hers, and Back returns her to the same place in the Inbox

### Requirement: Screen readers read these rows as one sentence
Each of these rows SHALL be one button read as one phrase, beginning with "New" when it is marked: who and how many others, what they did, to what, and when.

#### Scenario: A grouped like
- **WHEN** a screen reader reaches a new row for seven likes
- **THEN** it reads "New. Bob and 6 others liked your activity, Ridge loop, 5 minutes ago"
