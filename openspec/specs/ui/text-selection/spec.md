# ui/text-selection Specification

## Purpose

Lets people select and copy what others wrote, and the names of people, places and pages, with each platform's own selection, without getting in the way of anything that opens when pressed.

## Requirements

### Requirement: Written text read in full can be selected
Text someone wrote SHALL be selectable where it is shown in full to be read: an activity's description, a post on its own page, a club thread, a comment, a bio, a club's About, a club event's description, and a trail report's note on the trail's reports page. This SHALL hold for every viewer who can see the text, signed in or not.

#### Scenario: Part of a comment on Android
- **WHEN** bob long-presses a word in alice's comment on an Android phone and drags the handles over a sentence
- **THEN** that sentence is selected, and Copy puts it on the clipboard

#### Scenario: A post on the web
- **WHEN** bob drags the mouse over part of a post's text on the post's page in the web app
- **THEN** the words are selected and can be copied

#### Scenario: Signed out
- **WHEN** a visitor who isn't signed in opens a Public activity
- **THEN** its description can be selected

### Requirement: Page titles and profile handles can be selected
The title or name that heads a page's content SHALL be selectable: an activity's title, a thread's title, and the name of a club, club event, segment, trail, site, gear item, athlete or organization. The handle on a profile SHALL be selectable too. A name shown only in the system's title bar SHALL be left to the system.

#### Scenario: A trail's name
- **WHEN** alice selects the name on a trail's sign and copies it
- **THEN** the clipboard holds the trail's name

#### Scenario: A handle
- **WHEN** alice selects the handle on bob's profile
- **THEN** she can copy it

### Requirement: How much of a text is selected
On Android, desktop, web, and iOS 27 and later, a person SHALL be able to select any part of a selectable text. On iOS 18 to 26 a long press SHALL offer to copy the whole text.

#### Scenario: iOS 27
- **WHEN** alice long-presses a description on an iPhone with iOS 27
- **THEN** selection handles appear, and she can narrow the selection to a few words and copy them

#### Scenario: iOS 26
- **WHEN** alice long-presses a description on an iPhone with iOS 26
- **THEN** the system's menu offers Copy, which copies the whole description

### Requirement: What opens when pressed is not selectable
Text inside something that opens as a whole SHALL NOT be selectable: a feed or profile card, a list or Inbox row, a quoted post, and a comment preview. Nor SHALL the text of buttons, tabs, labels, section headings or figures.

#### Scenario: A post in the feed
- **WHEN** bob taps a post's text on its card in his feed
- **THEN** the post opens, and no text is selected

#### Scenario: A quoted post
- **WHEN** bob taps the text of a post quoted on another post's page
- **THEN** the quoted post opens

### Requirement: Mentions still open in selectable text
A mention in selectable text SHALL open what it mentions on a tap or click, as `feed/mentions` has it, and SHALL be part of what is copied when the selection covers it. A long press on it SHALL NOT open it.

#### Scenario: Tapping a mention
- **WHEN** bob taps "@carol.test" in a comment that can be selected
- **THEN** Carol's profile opens

#### Scenario: Copying across a mention
- **WHEN** bob selects "with @carol.test on Sunday" and copies it
- **THEN** the clipboard holds those words, the handle included

### Requirement: Selection leaves scrolling and screen readers as they were
A drag that starts on selectable text without a long press SHALL scroll the page on a phone. Screen readers SHALL read selectable text, its links and a title's heading role as they do without selection.

#### Scenario: Scrolling a thread
- **WHEN** bob swipes up with his finger starting on a long comment
- **THEN** the page scrolls and nothing is selected

#### Scenario: VoiceOver on a title
- **WHEN** alice moves VoiceOver to an activity's title
- **THEN** it is read once, as a heading

### Requirement: A post on its own page is not a button
On its own page a post SHALL NOT act as something that opens or be announced as such. Its author, mentions, place and quoted post SHALL still open.

#### Scenario: TalkBack on a post's page
- **WHEN** alice moves TalkBack to the post's text on its own page
- **THEN** the text is read with no offer to open the post

#### Scenario: The author
- **WHEN** alice taps the author on the post's page
- **THEN** the author's profile opens
