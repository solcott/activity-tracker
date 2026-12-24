# Spec Delta

## ADDED Requirements

### Requirement: A quote's text may mention people and places
The quote sheet's field SHALL take mentions (`feed/mentions`), stored with the quote. The line about who won't see a mention SHALL go by the audience chosen for the quote alone, and SHALL say nothing about who can't see the quoted post.

#### Scenario: Quoting with a mention
- **WHEN** bob quotes alice's post with "@carol.test you called it", with Carol picked from the list
- **THEN** his quote shows "@carol.test" as a link at once, and still does once the AppView serves it

#### Scenario: Someone who can't see the quoted post
- **WHEN** he quotes alice's Followers post for Followers and mentions Dana, who follows him and not alice
- **THEN** the sheet says nothing about Dana, and Dana is neither shown the quote nor told of the mention

## MODIFIED Requirements

### Requirement: The quoted post in a quote
A quote's view SHALL show the quoted post one level deep: its author, text, visibility and creation time, with its proposal as it stands now when it shares one, or a link to the third post when it is itself a quote. Mentions in its text SHALL be coloured and not links, since the whole of it opens the post. It SHALL show "Post unavailable" in place of the quoted post once that post is served to no one, or once the quoter may no longer see it, and SHALL then reveal nothing about it.

#### Scenario: Quoted proposal
- **WHEN** bob's timeline shows his quote of alice's proposal post
- **THEN** the quote shows alice, her text and her proposal with its current name and status

#### Scenario: Quote of a quote
- **WHEN** carol quotes bob's quote of alice's post
- **THEN** carol's quote shows bob's quote with a link to alice's post in place of its embed

#### Scenario: Quoted post deleted
- **WHEN** alice deletes a post bob quoted
- **THEN** bob's quote is still served to those who may see it, showing "Post unavailable" in place of alice's post

#### Scenario: Quoter loses access
- **WHEN** bob quoted alice's Followers post, and alice blocks bob
- **THEN** bob's quote shows "Post unavailable" to every viewer still shown it

#### Scenario: A mention in the quoted text
- **WHEN** bob's quote shows alice's post, whose text mentions Carol, and dave taps Carol's name there
- **THEN** alice's post opens
