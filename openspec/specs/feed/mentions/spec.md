# feed/mentions Specification

## Purpose

Lets an athlete name a person, a trail, a segment or a site in what they write by typing @, saves that name as a link other apps can read, and shows it as a link only to readers it may be a link for.

## Requirements

### Requirement: What can be mentioned
A mention SHALL name one of: an account that uses the app, a trail or road, a segment, or a site of any kind. A person's mention SHALL be saved by their DID, and a place's by its record's URI, so it follows a new handle or a renamed place. A mention SHALL carry no web address.

#### Scenario: A person changes handle
- **WHEN** alice's comment mentions bob as `@bob.test` and bob's handle becomes `bob.example.com`
- **THEN** the comment still reads `@bob.test`, and it opens bob's profile

#### Scenario: A trail is renamed
- **WHEN** a comment mentions Wiggly Woods and the trail's name becomes Wiggly Woods Loop
- **THEN** the comment still reads "Wiggly Woods", and it opens the renamed trail's page

### Requirement: Mentions are saved beside the text
A text's mentions SHALL be saved as facets over its UTF-8 bytes: a person's as `app.bsky.richtext.facet#mention`, and a place's as `app.activitytracker.richtext.facet#place`. The text itself SHALL read complete without them, and a text without mentions SHALL be saved without the field.

#### Scenario: A comment with both kinds
- **WHEN** alice sends "@bob.test try Wiggly Woods", with both picked from the list
- **THEN** the record's text is exactly that, with one facet for bob's DID over `@bob.test` and one for the trail's URI over `Wiggly Woods`

#### Scenario: Text outside ASCII before a mention
- **WHEN** she sends "Très bien 🚵 @bob.test"
- **THEN** the facet's bytes cover exactly `@bob.test`

#### Scenario: Spaces around the text
- **WHEN** the field holds "  @bob.test nice  " and she sends it
- **THEN** the saved text is "@bob.test nice", and the facet's bytes cover `@bob.test` in it

### Requirement: Typing @ opens the list
A field that takes mentions SHALL open a list of suggestions when the cursor follows an @ that starts the text or comes after a space, a line break or an opening bracket. It SHALL match what stands between the @ and the cursor, spaces included, on the same line. With nothing to suggest the list SHALL NOT show.

#### Scenario: A trail with a space in its name
- **WHEN** alice types "did you take @wiggly wo"
- **THEN** the list offers Wiggly Woods

#### Scenario: An email address
- **WHEN** she types "write to me@example.com"
- **THEN** no list opens

#### Scenario: In the middle of a text
- **WHEN** she puts the cursor before the last word of a written comment and types "@bo"
- **THEN** the list opens with matches for "bo"

#### Scenario: Ordinary words after an @
- **WHEN** she types "@ the top it was windy"
- **THEN** the list closes once nothing matches, and the text is as she typed it

### Requirement: The list is one list, people first
The list SHALL show people who can be mentioned, then people who can't, then places, without headings or tabs. A person's row SHALL show their picture, name and handle, and a place's its place mark, name and what it is. Better matches of the name SHALL come first, then those in the conversation or on the activity. The viewer, and an account whose handle can't be verified, SHALL NOT be offered.

#### Scenario: People and places match
- **WHEN** alice types "@wi", which matches Will, Winnie and three places
- **THEN** Will and Winnie show first with their pictures, then the places with their marks

#### Scenario: Far more matches than fit
- **WHEN** twenty people and thirty trails match
- **THEN** the list holds at most 6 people and 4 places, and typing more narrows it

#### Scenario: Two trails of one name
- **WHEN** two trails called Ridge Trail match in a comment on an activity whose trails alice may see
- **THEN** the one nearer that activity comes first, and each says how far from the activity it is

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

### Requirement: Someone who can't be mentioned is listed with why
Outside a club's texts, a person who matches what was typed but doesn't admit the viewer's mention (`graph/mention-policy`) SHALL be listed dimmed, with the reason, and SHALL NOT be selectable. At most two SHALL show. Someone in a block with the viewer, either way, SHALL NOT be listed at all.

#### Scenario: Mutuals only
- **WHEN** alice types "@dan", and Dan admits only mutuals and doesn't follow her
- **THEN** Dan's row is dimmed and says "Only mutuals can mention Dan", and choosing it does nothing

#### Scenario: Blocked
- **WHEN** Dan has blocked alice
- **THEN** typing "@dan" doesn't list him, and nothing says why

### Requirement: Picking puts the name in the text
Picking a person SHALL replace the @ and what follows it with `@` and their handle, and picking a place with its name and no @. The cursor SHALL follow it after a space, the list SHALL close, and the field SHALL keep the focus. Only a picked suggestion SHALL become a mention.

#### Scenario: A person
- **WHEN** alice types "Nice one @bo" and picks bob
- **THEN** the field reads "Nice one @bob.test " with the cursor at its end

#### Scenario: A place
- **WHEN** she types "Next time @wig" and picks Wiggly Woods
- **THEN** the field reads "Next time Wiggly Woods "

#### Scenario: A handle typed by hand
- **WHEN** she types "@bob.test " without picking, and sends it
- **THEN** the comment reads "@bob.test" as plain text

### Requirement: Editing keeps or drops a mention whole
Text changed outside a mention SHALL leave the mention on its own words. Text changed inside a mention, or a part of it removed, SHALL turn it back into plain text, keeping what's left. A mention SHALL survive the screen being restored, as the text does.

#### Scenario: Text added before
- **WHEN** a draft reads "@bob.test nice" and alice types "Hey " at its start
- **THEN** `@bob.test` is still a mention of bob

#### Scenario: Backspace into a mention
- **WHEN** the cursor is right after `@bob.test` and she deletes one character
- **THEN** the text reads "@bob.tes", it is no longer a mention, and the list opens for "bob.tes"

### Requirement: The list works by keyboard
On desktop and web, the first row that can be picked SHALL be highlighted when the list opens, Up and Down SHALL move through the rows that can be picked, Enter or Tab SHALL pick the highlighted one, and Escape SHALL close the list and keep the text. A click on a row SHALL pick it and leave the cursor in the field, after what was put in. While it is closed those keys SHALL do what they do today.

#### Scenario: Picking without a mouse
- **WHEN** alice types "@wi", presses Down twice and Enter
- **THEN** the third suggestion is put in the text, and the comment isn't sent

#### Scenario: Escape
- **WHEN** the list is open for "@wi" and she presses Escape
- **THEN** the list closes, the text still reads "@wi", and it stays closed until she types more

### Requirement: The list never moves the field
In a comment the list SHALL show directly above the field on every platform, over what is behind it, and the field SHALL NOT move when it opens, changes or closes. In a form it SHALL show as The list in a form says. Earlier suggestions SHALL stay while new ones load. A list that can't be loaded SHALL close without an error, and the text SHALL still be sendable.

#### Scenario: Over the keyboard
- **WHEN** alice types @ on her phone
- **THEN** the list shows between the bar and the field, and the field and the keyboard stay where they were

#### Scenario: Offline
- **WHEN** she types "@bo" with no connection
- **THEN** no list shows, nothing says it failed, and she can go on writing

### Requirement: The writer is told who won't see it
When someone mentioned isn't in the text's audience, the field SHALL say so in one line, above it in a comment and under it in a form, naming the person, or how many when more than one, and who can see it. In a form the line SHALL follow the audience as it is chosen, and count the mentions the text already had. It SHALL NOT stop the text being sent. Nothing SHALL be said when the audience is Public, as a bio's and a report's always is, in a club, or when the reason involves a block.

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

#### Scenario: In a club thread
- **WHEN** alice mentions Dana, a clubmate who follows nobody, in a thread
- **THEN** no line shows, since every member can read it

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

### Requirement: Who sees a person's mention as a link
A person's mention SHALL be served only while the account mentioned admits the writer's mention, or a club they share does (`graph/mention-policy`), no block stands between the two, and the reader may be shown the account. In a club's description it SHALL also depend on whether the reader is a member (`clubs/club-page`). It SHALL be judged each time the text is read. Otherwise the text SHALL be served without it, and nothing SHALL say why.

#### Scenario: The reader is blocked
- **WHEN** alice's comment mentions bob, and bob has blocked erin
- **THEN** erin reads "@bob.test" as plain text, and dave sees a link

#### Scenario: Signed out
- **WHEN** bob isn't shown to people who aren't signed in, and someone signed out reads the comment
- **THEN** "@bob.test" is plain text for them

#### Scenario: The account is gone
- **WHEN** bob's account has been deleted
- **THEN** "@bob.test" is plain text for everyone

#### Scenario: Clubmates who don't follow each other
- **WHEN** alice's thread mentions Dana, a member who admits only mutuals and isn't one of hers
- **THEN** every member reads "@dana.test" as a link

### Requirement: Who sees a place's mention as a link
A place's mention SHALL be served only to a reader for whom that place's page would open. Otherwise its name SHALL read as plain text.

#### Scenario: A place taken down
- **WHEN** a mentioned site has been taken down
- **THEN** its name in the comment is plain text

#### Scenario: Some other record
- **WHEN** a record's place mention names an activity
- **THEN** it is served as plain text

### Requirement: A mention never widens what someone sees
A mention SHALL give the person mentioned no access to the text or to what it is on, and SHALL NOT change who may read either.

#### Scenario: Mentioned on a Followers ride
- **WHEN** alice mentions Dana on Carol's Followers ride, and Dana doesn't follow Carol
- **THEN** Dana can open neither the ride nor the comment

### Requirement: Malformed mentions are left out
A mention whose range is empty, runs past the text, splits a character or overlaps an earlier one SHALL be left out when the text is served, and the rest of the text and its other mentions SHALL be served as usual.

#### Scenario: A range past the end
- **WHEN** another app writes a comment whose first mention ends past its text and whose second is sound
- **THEN** the comment is served whole, with the second mention alone

### Requirement: Screen readers read and open mentions
A text with mentions SHALL be read as one passage, with each mention reachable and opened as a link by its written words. The list SHALL announce how many suggestions it holds when it opens. Each row SHALL be read as one phrase, and one that can't be picked SHALL be read with its reason and as unavailable.

#### Scenario: Reading a comment
- **WHEN** a screen reader reads "@bob.test we should do Wiggly Woods again"
- **THEN** it reads the sentence once, and offers two links in it

#### Scenario: A row that can't be picked
- **WHEN** it reaches Dan's dimmed row
- **THEN** it says his name, "Only mutuals can mention Dan" and that it is unavailable

### Requirement: Texts that take mentions
These texts SHALL take mentions: a comment on an activity, a post or a club thread, an activity's description, a post's text, a bio, the note on a trail, crag or water spot report, a club thread's text, and a club's description. Each SHALL hold at most 20. No other text SHALL take them, titles included. A name in a text that came from a file, another service or another app SHALL stay plain text until the athlete picks it from the list.

#### Scenario: A description
- **WHEN** alice writes "Great lap with @bob.test on Wiggly Woods" as her ride's description, with both picked from the list, and saves
- **THEN** both are links on the ride's page

#### Scenario: A title
- **WHEN** she types "@bo" in the ride's title
- **THEN** no list opens

#### Scenario: An imported file's notes
- **WHEN** she imports a file whose notes read "with @bob.test"
- **THEN** the ride's description reads "with @bob.test" as plain text, and nobody is told of a mention

#### Scenario: A club thread
- **WHEN** alice types "@bo" in a new thread's title, and then in its text
- **THEN** the list opens for the text alone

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

### Requirement: In a club thread the list knows the club
In a new thread and in a comment on one, the list SHALL show the club's confirmed members, then at most two people who match and aren't in it, then places. A member's row SHALL say "Member" or their role, or in a comment that they started the thread or replied. Every member SHALL be selectable, whatever they chose for who can mention them. No place SHALL say how far away it is.

#### Scenario: A member who doesn't know the writer
- **WHEN** alice types "@da" in a Lone Peak Riders thread, where Dana is a member, admits only mutuals and doesn't follow alice
- **THEN** Dana's row says "Member", and picking it puts `@dana.test` in the text as a mention

#### Scenario: A club of thousands
- **WHEN** alice types "@da" in a club of 4,000 members
- **THEN** the list shows the best matches among them, as in any other field

### Requirement: Someone outside the club can't be picked in its threads
In a club's thread or a comment on one, someone who matches and isn't a confirmed member SHALL be dimmed, SHALL NOT be selectable, and SHALL say that they aren't in the club, whatever they chose for who can mention them. Someone in a block with the writer SHALL NOT be listed, member or not.

#### Scenario: Someone outside the club
- **WHEN** Dan, who isn't a member and admits everyone, also matches "@da"
- **THEN** his row is under Dana's, dimmed, says "Not in Lone Peak Riders", and choosing it does nothing

#### Scenario: A blocked member
- **WHEN** Dana has blocked alice
- **THEN** typing "@da" doesn't list them, and nothing says why

### Requirement: Right after @ in a club
With nothing typed after the @, a new thread's text SHALL suggest the club's owners, admins and moderators, in that order, each with their role, and a comment on a thread SHALL suggest the thread's author and then those who commented on it. The writer, and anyone who is no longer a member, SHALL NOT be among them. With nobody to suggest, no list SHALL show until the first letter. In a club's description no list SHALL show until the first letter.

#### Scenario: A new thread
- **WHEN** alice types @ in a new thread of a club that Bob owns and Carol moderates
- **THEN** the list offers Bob ("Owner") and Carol ("Moderator")

#### Scenario: She runs it alone
- **WHEN** alice owns the club and nobody else has a role in it
- **THEN** no list shows until she types a letter

#### Scenario: Answering in a thread
- **WHEN** bob types @ in a comment on alice's thread, which Carol commented on
- **THEN** the list offers alice ("Started this") and Carol ("Replied")

#### Scenario: The author has left
- **WHEN** alice has left the club since she wrote the thread
- **THEN** the list offers Carol alone

### Requirement: The list in a club's description
In a club's description the list SHALL show the club's confirmed members, then accounts that let everyone mention them, then places, and nobody else. It SHALL show the same for every member, whether or not they let non-members see them in the club. In Create club, where there are no members yet, it SHALL show such accounts and places.

#### Scenario: A member and a trail organization
- **WHEN** an admin types "@wa" in the description, which matches Wanda, a member, and Wasatch Trails, an organization that never chose who can mention it
- **THEN** the list offers Wanda, then Wasatch Trails

#### Scenario: Neither
- **WHEN** Walt also matches, isn't a member, and admits only mutuals
- **THEN** Walt isn't listed

#### Scenario: Members who chose differently
- **WHEN** Dana chose to be listed to non-members and Wanda didn't
- **THEN** their rows say the same, and nothing tells the admin of either choice
