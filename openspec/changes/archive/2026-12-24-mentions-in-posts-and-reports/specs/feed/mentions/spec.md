# Spec Delta

## ADDED Requirements

### Requirement: Texts that take mentions
These texts SHALL take mentions: a comment on an activity or a post, an activity's description, a post's text, a bio, and the note on a trail, crag or water spot report. Each SHALL hold at most 20. No other text SHALL take them, titles included. A name in a text that came from a file, another service or another app SHALL stay plain text until the athlete picks it from the list.

#### Scenario: A description
- **WHEN** alice writes "Great lap with @bob.test on Wiggly Woods" as her ride's description, with both picked from the list, and saves
- **THEN** both are links on the ride's page

#### Scenario: A title
- **WHEN** she types "@bo" in the ride's title
- **THEN** no list opens

#### Scenario: An imported file's notes
- **WHEN** she imports a file whose notes read "with @bob.test"
- **THEN** the ride's description reads "with @bob.test" as plain text, and nobody is told of a mention

### Requirement: Trimming or cutting a text keeps its mentions in place
When a text is trimmed or cut to its limit before it is saved or stored, each mention SHALL stay on its own words, and one the cut runs through SHALL be left out.

#### Scenario: Blank lines before the text
- **WHEN** another app writes a post whose text starts with two blank lines before "@bob.test"
- **THEN** the post is served without them, and the link is on "@bob.test"

#### Scenario: Cut in the middle of a name
- **WHEN** a description is cut to its limit in the middle of "Wiggly Woods"
- **THEN** what is left of the name is plain text, and the mentions before it are links

### Requirement: Editing a saved text keeps its mentions
A form opened on a saved text SHALL hold every mention its record holds, also one that is plain text to readers at that moment. Saving SHALL keep those whose words the athlete left alone, whatever else in the form changed, also when what was saved is sent later. A save the connection stops SHALL leave the text and its mentions in the form. Once saved, the new text SHALL show and be what the next edit starts from. A text saved as it was SHALL keep its mentions exactly.

#### Scenario: Words added in front
- **WHEN** alice opens Edit on a ride that mentions Wiggly Woods, writes "Finally! " before the rest and saves
- **THEN** Wiggly Woods is still a link

#### Scenario: Only the photos change
- **WHEN** she adds a photo and saves
- **THEN** the description's mentions are as they were

#### Scenario: A mention that doesn't count just now
- **WHEN** bob, whom the ride mentions, has narrowed who can mention them so that alice can't, she edits another part of the description, and bob later allows her again
- **THEN** "@bob.test" is a link again

#### Scenario: The words and who sees them, in one save
- **WHEN** she writes "Finally! " before the rest, changes the ride from Only me to Public, and saves both together
- **THEN** the ride's page shows the new words with both mentions, and Edit opens with them

#### Scenario: The connection drops with Edit open
- **WHEN** she edits a saved ride's description, loses the connection and saves
- **THEN** the save says it couldn't reach the server, the words and mentions stay in the form, and saving once connected keeps them

#### Scenario: A new ride saved without a connection
- **WHEN** she picks bob in a new ride's description, loses the connection and saves
- **THEN** the ride that is sent later holds bob's mention on its words

#### Scenario: Two edits waiting to be sent
- **WHEN** two edits of the description wait to upload, bob mentioned in both
- **THEN** the record that is sent holds the second edit's text with bob's mention on its words

### Requirement: Suggestions without a conversation
In a post, a quote, a bio, a report's note, and the description of an activity that isn't saved yet, nothing SHALL show until the first letter after the @, and no place SHALL say how far away it is. The position of an activity that isn't saved yet SHALL NOT be sent to find any.

#### Scenario: A ride not saved yet
- **WHEN** alice types @ in the description of a ride she has just recorded
- **THEN** no list shows until she types a letter, and then no place says how far away it is

#### Scenario: Saved and still waiting to upload
- **WHEN** she types "@bo" in the description of a ride that hasn't been sent yet
- **THEN** the list offers bob, as in a ride not saved yet

### Requirement: The list in a form
In a form or a sheet on a phone or tablet, the list SHALL show over its foot, just above the keyboard and as wide as its cards, covering the save bar until it closes. The form SHALL scroll so that the line being written stays above the list, and nothing in it SHALL change size. It SHALL show at least one whole row. On desktop and web it SHALL show right under the field, or above it when there is no room below.

#### Scenario: Writing a description on a phone
- **WHEN** alice types "@wi" in a ride's description
- **THEN** the list shows above the keyboard over the save bar, with the line she is writing above it

#### Scenario: Picking
- **WHEN** she picks Wiggly Woods
- **THEN** the list closes and the save bar is back

#### Scenario: On desktop
- **WHEN** she types "@wi" in the description on desktop, presses Enter, and then Enter again
- **THEN** the first suggestion is put in the text, and the second Enter starts a new line

#### Scenario: A phone on its side
- **WHEN** there is room for two rows between the line being written and the keyboard
- **THEN** the list shows two rows and scrolls

### Requirement: A text cut short colours its mentions
Where a text is cut short, or is part of something that opens as a whole, its mentions SHALL be shown in the links' colour and weight and SHALL NOT be links. A mention the cut runs through SHALL be plain. A form's folded summary of a text SHALL show it plain.

#### Scenario: On a feed card
- **WHEN** bob taps "Wiggly Woods" in the two lines of a description on alice's card
- **THEN** her ride opens, as it does anywhere else on the card

#### Scenario: The cut runs through a name
- **WHEN** the card's second line ends "on Wiggly…"
- **THEN** "Wiggly" is in the text's own colour

### Requirement: Copies of a text hold no mentions
Where the app writes a text of the athlete's for other apps, as the shared copy of an activity (`feed/formy-mirror`) or a post on Bluesky (`feed/bluesky-cross-post`), it SHALL write the words alone.

#### Scenario: The shared copy
- **WHEN** alice shares activities with other apps and saves a Public ride that mentions bob
- **THEN** the shared copy's description reads "@bob.test" and holds nothing that names bob's account

## MODIFIED Requirements

### Requirement: Right after @ it suggests the conversation
With nothing typed after the @, in a comment or a saved activity's description, the list SHALL suggest the athlete whose activity or post it is, on the viewer's own activity the people on it with them, the people whose comments the viewer is shown, and the trails, segments and sites the activity covered that the viewer may see there. Each SHALL say why it is offered. Nobody who can't be mentioned SHALL be among them.

#### Scenario: On a ride
- **WHEN** alice types @ in a comment on Carol's ride, which bob commented on and which covered Wiggly Woods
- **THEN** the list offers Carol ("Rode this"), bob ("Commented") and Wiggly Woods ("On this ride")

#### Scenario: A hidden route
- **WHEN** Carol's ride keeps its map from alice
- **THEN** the list offers Carol and bob, and no trail as being on this ride

#### Scenario: On a post
- **WHEN** alice types @ in a comment on bob's post, which nobody else has commented on
- **THEN** the list offers bob alone

#### Scenario: Writing up her own ride
- **WHEN** alice types @ in the description of her saved ride, which Carol rode with her, bob commented on and which covered Wiggly Woods
- **THEN** the list offers Carol ("Rode with you"), bob ("Commented") and Wiggly Woods ("On this ride")

### Requirement: The list never moves the field
In a comment the list SHALL show directly above the field on every platform, over what is behind it, and the field SHALL NOT move when it opens, changes or closes. In a form it SHALL show as The list in a form says. Earlier suggestions SHALL stay while new ones load. A list that can't be loaded SHALL close without an error, and the text SHALL still be sendable.

#### Scenario: Over the keyboard
- **WHEN** alice types @ on her phone
- **THEN** the list shows between the bar and the field, and the field and the keyboard stay where they were

#### Scenario: Offline
- **WHEN** she types "@bo" with no connection
- **THEN** no list shows, nothing says it failed, and she can go on writing

### Requirement: The writer is told who won't see it
When someone mentioned isn't in the text's audience, the field SHALL say so in one line, above it in a comment and under it in a form, naming the person, or how many when more than one, and who can see it. In a form the line SHALL follow the audience as it is chosen, and count the mentions the text already had. It SHALL NOT stop the text being sent. Nothing SHALL be said when the audience is Public, as a bio's and a report's always is, or when the reason involves a block.

#### Scenario: Not a follower
- **WHEN** alice mentions Dana in a comment on Carol's Followers ride, and Dana doesn't follow Carol
- **THEN** a line reads "Dana won't see this. Only Carol's followers can.", and Send still works

#### Scenario: Two people
- **WHEN** she mentions Dana and Lee there, and neither follows Carol
- **THEN** the line says 2 people she mentioned won't see this

#### Scenario: Answering a narrower comment
- **WHEN** the ride is Public, Dana isn't in Carol's mutuals, and alice then chooses to answer a comment written for Mutuals
- **THEN** the line shows for Dana, and goes if she cancels the reply

#### Scenario: A block
- **WHEN** Dana follows Carol and Carol has blocked her
- **THEN** no line shows, and nothing tells alice of the block

#### Scenario: In a description
- **WHEN** alice mentions Dana, who isn't one of her mutuals, in a ride's description and sets the ride to Mutuals
- **THEN** a line under the description reads "Dana won't see this. Only your mutuals can.", and Save still works

#### Scenario: A quote
- **WHEN** she mentions Dana in a quote and chooses Followers, and Dana doesn't follow her
- **THEN** the line shows under the quote's text, and goes when she chooses Public

### Requirement: A mention is a link where it may be
Where a text is shown whole, a served mention SHALL be drawn as a link in it, and choosing it SHALL open the person's profile or the place's page. The rest of the text SHALL do what it does without mentions. A mention that isn't served SHALL read as the text around it, with nothing to mark it.

#### Scenario: Opening a trail
- **WHEN** bob taps "Wiggly Woods" in alice's comment
- **THEN** the trail's page opens, and going back returns him to the comment

#### Scenario: Dark theme
- **WHEN** he reads it in the dark theme
- **THEN** the link is in the theme's primary colour, at the contrast `ui/accessibility` requires

#### Scenario: In a post in the feed
- **WHEN** bob taps "@carol.test" in a post's text on its card in his feed
- **THEN** Carol's profile opens, and tapping the words beside it opens the post
