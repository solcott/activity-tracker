## ADDED Requirements

### Requirement: Forms commit from one bar
Every full-screen form SHALL commit from a bar at thumb height: at the bottom of a phone or narrow window, or at the top of the side pane when the page has one. The form's top bar SHALL hold only the way out, and the commit action SHALL NOT also be in the top bar or after the form's last field. The bar SHALL show progress while it commits.

#### Scenario: Wide window with a side pane
- **WHEN** alice imports one file in a window wide enough for a side pane
- **THEN** the bar sits at the top of the side pane

### Requirement: The bar names an edit's changes or what a new thing makes
An edit form's bar SHALL count and name what changed, with Save unavailable while nothing has changed. A form that makes something new SHALL say what it makes over its parts, or why it can't be committed yet, beside one filled action named for what it does (Save, Publish, Join, Submit).

#### Scenario: An edit form
- **WHEN** alice changes her bio in Edit profile
- **THEN** the bar at the bottom reads "1 change" over "Bio", Save is available, and the top bar shows only Back

#### Scenario: A create form held
- **WHEN** alice opens Add activity and hasn't entered a duration
- **THEN** the bar says a duration is needed to save and Save is unavailable

### Requirement: Sheets commit from their header
A sheet that sends or saves something (Report, Propose a name, a quote, a trail report, a thread's post, a trail's status, an appeal) SHALL put Cancel at the leading end of its header and its one confirm action at the trailing end, unavailable until it can act. On iOS these SHALL be the toolbar's cancellation and confirmation actions.

#### Scenario: Reporting
- **WHEN** alice opens Report on a post and has chosen no reason
- **THEN** the sheet's header shows Cancel and an unavailable Send

### Requirement: The activity form says what it saves
The activity form's bar (the Save step, Add activity and a one-file import) SHALL read what it saves over the sport, the audience and, when there are any, how many photos. A batch import's bar SHALL read the batch's counts: how many will be saved, new, combined and ignored.

#### Scenario: Saving a recording
- **WHEN** alice finishes a ride with two photos and her audience set to Followers
- **THEN** the Save step's bar reads "Saves to your log" over "Ride · Followers · 2 photos"

#### Scenario: A batch
- **WHEN** alice imports 14 files, of which 2 combine and 1 is ignored
- **THEN** the bar reads "13 to save · 11 new · 2 combined · 1 ignored" beside "Save 13"

### Requirement: Edit forms ask before dropping changes
Leaving an edit form with unsaved changes SHALL ask whether to discard them. Leaving with none SHALL NOT ask.

#### Scenario: Leaving the zones with a change
- **WHEN** alice changes her threshold power and taps Back
- **THEN** she is asked whether to discard the change, and stays on the form if she keeps editing
