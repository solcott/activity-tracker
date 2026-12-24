# graph/bluesky-suggestions Specification

## Purpose

Suggests people to follow from the accounts an athlete already follows on Bluesky, among those who use the app, without storing or copying that graph anywhere.

## Requirements

### Requirement: Bluesky follows are read from the athlete's own repo
The client SHALL read the signed-in athlete's own `app.bsky.graph.follow` records from their PDS, newest first, reading at most 2,000 of them. It SHALL keep them only in memory for the session, and SHALL never write, change or delete an `app.bsky.*` record.

#### Scenario: An athlete following 300 accounts on Bluesky
- **WHEN** alice, who follows 300 accounts on Bluesky, opens her suggestions
- **THEN** the client reads her follow records from her PDS, newest first, and stores none of them

#### Scenario: Nothing written to Bluesky
- **WHEN** alice follows a suggested athlete
- **THEN** the client writes an `app.activitytracker.graph.follow` record and no `app.bsky.*` record

### Requirement: The AppView answers which of a batch use the app
A signed-in query SHALL take up to 50 DIDs and return, in the order given, a basic profile view of each that has an app profile and is served to the viewer. It SHALL leave out the viewer, accounts the viewer follows or has asked to follow, accounts blocked either way, accounts the viewer muted, and accounts withheld or taken down. A viewer-less call SHALL be refused.

#### Scenario: A mixed batch
- **WHEN** alice asks about bob (uses the app), carol (no app profile), dave (alice already follows him), erin (blocked alice) and frank (alice muted him)
- **THEN** the answer lists bob alone

#### Scenario: Too many DIDs
- **WHEN** a call names 51 DIDs
- **THEN** it is refused as an invalid request

#### Scenario: Signed out
- **WHEN** the query is called without service auth
- **THEN** it is refused

### Requirement: The AppView keeps nothing about the batch
The AppView SHALL store nothing from the query: not the DIDs asked about, not the answer and not who asked. Its call log SHALL record the path without the DIDs.

#### Scenario: After a call
- **WHEN** alice asks about 50 DIDs
- **THEN** no table holds any of them as a result of the call, and the logged call shows no DID

### Requirement: Suggestions are listed in Bluesky's order and paged
Suggestions SHALL list the matching accounts in the order the athlete followed them on Bluesky, newest first, each as the person row with its Follow button. The list SHALL load more as the athlete reaches its end, until the follows read are exhausted.

#### Scenario: Paging through
- **WHEN** alice follows 400 accounts on Bluesky and 60 of them use the app
- **THEN** the first page shows the newest matches, and scrolling to the end loads the rest

#### Scenario: Following from a suggestion
- **WHEN** alice taps Follow on bob's suggestion
- **THEN** bob's button reads Following (or Requested if he approves followers), and bob stays in the list until it next loads

### Requirement: The empty feed offers Bluesky suggestions
While the Following feed is empty with no filters, and the athlete has suggestions and hasn't dismissed them on this device, the feed SHALL show, under its empty message, a "People you follow on Bluesky" card of up to three suggestions, with See all and Dismiss.

#### Scenario: A new athlete's feed
- **WHEN** alice follows no one here yet and three of her Bluesky follows use the app
- **THEN** her empty feed shows those three under its message, with See all and Dismiss

#### Scenario: No suggestions
- **WHEN** none of alice's Bluesky follows use the app, or she has no Bluesky follows
- **THEN** the empty feed shows only its message and Find athletes, as before

### Requirement: See all opens the full list
See all SHALL open a page titled "People you follow on Bluesky" listing every suggestion, paged, with each row's Follow button.

#### Scenario: Seeing all
- **WHEN** alice chooses See all on the feed's card
- **THEN** a page titled "People you follow on Bluesky" lists all her suggestions

### Requirement: One dismissal hides suggestions on the device
Dismiss SHALL hide the Bluesky suggestions on the feed and in Find athletes for that account on that device, stored only on the device and removed with the account's other local data. Nothing SHALL be written to any record.

#### Scenario: Dismissing on the feed
- **WHEN** alice dismisses the suggestions on her empty feed
- **THEN** neither the feed nor Find athletes shows them again on this device, and her other devices still do

### Requirement: Failures leave the page as it was
When the follows or the AppView can't be read, the feed and Find athletes SHALL show no suggestions and no error, and the full list SHALL show the load failure with Retry.

#### Scenario: The PDS doesn't answer
- **WHEN** alice's PDS can't be reached while her feed is empty
- **THEN** the feed shows its usual empty message, with no suggestions and no error
