## ADDED Requirements

### Requirement: Add people finds a follower by name or handle
Add people SHALL offer a search field over the athlete's followers that narrows the list to those whose name or handle has a word starting with what's typed, ignoring case and accents. The field SHALL start empty, so every follower is listed until the athlete types. When nothing matches, the list SHALL say so with Clear search.

#### Scenario: Finding Erin
- **WHEN** alice types "er" on Add people with Bob, Erin and Femi following her
- **THEN** only Erin is listed under Your followers

#### Scenario: No match
- **WHEN** alice types "zz"
- **THEN** the list says no follower matches, with Clear search

## MODIFIED Requirements

### Requirement: Add people is native on iOS
On iOS the Add people page SHALL be drawn with the system's own list and navigation bar, and SHALL show what the shared page shows, in the same words: the note on what people added can see as one line with More, the people added with their pictures, names, handles and Pending or Joined, the athlete's followers not yet added under the system's search field, and the notes that the activity is full or that only followers can be added. Its loading SHALL follow `ui/content-loading`.

#### Scenario: One joined, one to add
- **WHEN** alice added bob, who joined, and carol follows her
- **THEN** Added lists Bob as Joined with Remove, and Your followers lists Carol with Add

#### Scenario: No followers
- **WHEN** no one follows alice
- **THEN** Your followers reads "Only people who follow you can be added."

#### Scenario: Searching on iOS
- **WHEN** alice searches "car" on Add people on iOS
- **THEN** Your followers lists only Carol
