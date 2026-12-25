# Spec Delta

## MODIFIED Requirements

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
