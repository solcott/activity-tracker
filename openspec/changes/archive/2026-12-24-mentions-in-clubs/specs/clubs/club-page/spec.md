## ADDED Requirements

### Requirement: A club's description takes mentions
The description in Create club and Edit club SHALL take mentions (`feed/mentions`), and About SHALL show them as links to whoever they may be links for. Edit club SHALL open with every mention the description holds, and saving SHALL keep those whose words were left alone. The description SHALL be saved with its mentions as the rest of the profile is, whole or not at all.

#### Scenario: Naming who leads
- **WHEN** an admin writes "Tuesday rides are led by @dana.test" with Dana picked, and saves
- **THEN** a member who opens About can choose "@dana.test" to open Dana's profile

#### Scenario: Another word changed
- **WHEN** another admin later corrects a word elsewhere in it and saves
- **THEN** Dana's mention is as it was

#### Scenario: Creating a club
- **WHEN** an athlete mentions a trail in a new club's description and creates it
- **THEN** the new club's About shows the trail's name as a link

#### Scenario: Half the save is refused
- **WHEN** the host takes the mentions and refuses the description's new words
- **THEN** the form keeps the edit, and About shows the earlier words with their earlier mentions

#### Scenario: The connection drops halfway
- **WHEN** the mentions were written and the host can't be reached for the words, nor to undo it
- **THEN** About shows the earlier words with no links until the edit is saved again, and never a link over the wrong words

### Requirement: A description doesn't tell who is a member
To a reader who isn't a confirmed member of the club, a person mentioned in its description SHALL be a link only if they admit everyone's mentions, or if the club shows its members to that reader and the person is one who chose to be listed (`clubs/club-membership`). Otherwise the name SHALL be plain text, whether that is because the person is a member who isn't shown or because the mention doesn't count, and nothing SHALL tell the two apart. A place SHALL be a link as in any text.

#### Scenario: A member who isn't listed
- **WHEN** a non-member reads a description that mentions Dana, a member who admits only mutuals and isn't listed
- **THEN** "@dana.test" is plain text, as it would be had Dana left

#### Scenario: A listed member
- **WHEN** the club shows its members, Wanda chose to be listed, and a signed-in non-member reads the description that mentions them
- **THEN** "@wanda.test" is a link

#### Scenario: In a non-member's Inbox
- **WHEN** a description mentions Dana, who isn't listed, and someone outside the club who admits everyone's mentions
- **THEN** that person's Inbox lists it with their own name as a link and "@dana.test" as plain text

#### Scenario: Signed out
- **WHEN** someone signed out reads it
- **THEN** Wanda's name is plain text, and that of an organization that admits everyone is a link

#### Scenario: The club stops showing its members
- **WHEN** an owner turns off Show members to anyone
- **THEN** "@wanda.test" becomes plain text for non-members, and stays a link for members

### Requirement: The writer is told that anyone can read it
While a club that isn't Private has a person mentioned in its description, one line under the field SHALL read "Anyone can read this, including the names of people you mention." It SHALL follow the club's visibility as it's chosen in Create club, SHALL be the same whoever is mentioned, and SHALL NOT stop the club being saved.

#### Scenario: In a Public club
- **WHEN** an admin picks Dana in the description
- **THEN** the line shows, whether or not Dana lets non-members see them, and Save still works

#### Scenario: Only a trail
- **WHEN** the description mentions a trail and no person
- **THEN** no line shows

#### Scenario: Creating a Private club
- **WHEN** an athlete mentions someone in a new club's description and then chooses Private
- **THEN** the line goes, and returns if they choose Unlisted
