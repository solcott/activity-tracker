## ADDED Requirements

### Requirement: Edit activity groups what it changes in three cards
Edit activity SHALL show three headed cards on every platform, each strip or row summarising its value on one line and folded until opened: About it (Sport, Title and description, Photos, Gear, and Dive site for a dive), Who sees it (the activity, then each detail category it offers), and The recording (Trim, Combine and People where offered, and Leave out of segment leaderboards where offered). A card with nothing offered SHALL be left out.

#### Scenario: A ride with heart rate and power
- **WHEN** alice opens Edit on her Followers ride with a route, heart rate and power, three photos and a bike
- **THEN** About it shows Sport "Ride", Title and description, Photos "3 of 10" and Gear with the bike's name, and Who sees it shows the activity as Followers above rows for Start time, Map, Heart rate, Power and the other categories it has data in

#### Scenario: A dive
- **WHEN** alice opens Edit on a dive
- **THEN** About it also shows Dive site, and The recording offers no Trim

#### Scenario: Nothing to open in The recording
- **WHEN** alice's manual entry can't be trimmed, combined or ranked on leaderboards, and invites can't be sent from this session
- **THEN** Edit shows no The recording card

### Requirement: Edit activity changes the sport
Edit activity SHALL let the athlete choose the activity's sport with the same picker the activity form uses. A dive SHALL be offered only dive types, and an activity that isn't a dive SHALL NOT be offered a dive type. Saving a new sport SHALL rewrite the activity with it, and its segment efforts and group pairs SHALL follow the new sport.

#### Scenario: A ride saved as a gravel ride
- **WHEN** alice changes her Ride to Gravel Ride and saves
- **THEN** her activity page and feed card read Gravel Ride, and its efforts are matched again for that sport

#### Scenario: A run can't become a dive
- **WHEN** alice opens the Sport strip on a run
- **THEN** no dive type is offered

### Requirement: Edit activity's save bar says what changed
While Edit activity has unsaved changes, its Save SHALL sit at thumb height (a bar at the bottom of a phone or narrow window; at the top of the side pane in a wide window) beside how many changes there are and what they are, by strip or row name. Undoing a change SHALL take it off the count. With no changes, Save SHALL be unavailable and the bar SHALL say there's nothing to save.

#### Scenario: Two changes
- **WHEN** alice edits the title and sets Who sees it to Mutuals
- **THEN** the bar reads "2 changes" over "Title, Who sees it", and Save can be tapped

#### Scenario: A change undone
- **WHEN** alice then types the title back as it was
- **THEN** the bar reads "1 change" over "Who sees it"

### Requirement: The recording opens from Edit activity
The recording's Trim, Combine and People rows SHALL open the trim screen, the combine picker and Add people for this activity, each summarising its state on one line. While Edit has unsaved changes they SHALL be unavailable, with a line saying to save first. Coming back from one, Edit SHALL show the activity as it now is.

#### Scenario: Trim from Edit
- **WHEN** alice, with nothing unsaved, opens Trim from Edit, trims the drive home and confirms
- **THEN** she comes back to Edit, whose page and figures show the trimmed ride

#### Scenario: Unsaved changes first
- **WHEN** alice has changed the title and looks at The recording
- **THEN** Trim, Combine and People can't be opened, and a line says to save her changes first

### Requirement: A wide Edit activity previews what its audience sees
In a window wide enough for a side pane, Edit activity SHALL show in the pane, under the save bar's content, the activity as its audience would see it with the changes made so far: its map only when the Map category is as wide as the activity, its title and three figures, headed with the audience ("As followers see it").

#### Scenario: Map narrowed
- **WHEN** alice, editing her Followers ride in a wide window, sets Map to Only me
- **THEN** the pane's preview drops the map and keeps the title and figures

## MODIFIED Requirements

### Requirement: Visibility editable after publishing
Editing an activity SHALL let the athlete change its visibility and each category's visibility, subject to the category cap. Edit SHALL show them in the Who sees it card: the activity's audience first, then each category the activity offers, each marked with its audience.

#### Scenario: Edit visibility
- **WHEN** an athlete opens edit for their Public activity and saves it as Only me
- **THEN** after confirming the warning, the activity is stored in their `self` space, every category is Only me, and other viewers no longer see it

#### Scenario: Audiences at a glance
- **WHEN** alice opens Edit on a Followers ride whose Heart rate is Only me
- **THEN** Who sees it shows the activity as Followers and the Heart rate row marked "Only me" without opening either

### Requirement: Editing an activity is native on iOS
On iOS editing an activity SHALL be drawn with the system's own grouped form in the sections Edit shows everywhere (About it, Who sees it, The recording). Cancel SHALL lead the bar, and Save SHALL sit in a bottom bar saying what changed. A failed save SHALL show at the top, and loading SHALL follow `ui/content-loading`.

#### Scenario: Photos
- **WHEN** alice's activity holds two of its four photos
- **THEN** each shows with Remove, and Add photos offers two more

#### Scenario: Unsaved changes
- **WHEN** alice changes the title on the native edit form and taps Cancel
- **THEN** she is asked whether to discard her changes, and Keep editing leaves the form as it was

#### Scenario: Narrowing a public activity
- **WHEN** alice makes a Public activity Followers and taps Save
- **THEN** she is warned that published copies can't be recalled before anything is saved

#### Scenario: Widening the core charts
- **WHEN** saving would make an older activity's core charts as visible as the activity
- **THEN** she is asked first, naming that visibility

#### Scenario: Save at thumb height
- **WHEN** alice changes the gear on her iPhone
- **THEN** the bottom bar reads "1 change" over "Gear" beside Save
