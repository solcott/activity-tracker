# feed/set-editor Specification

## Purpose
Lets an athlete add, correct and remove the sets of a strength, HIIT or cardio workout by hand, when editing an activity or adding one, so a session keeps its exercises, reps and weights whether or not a watch recorded them.

## Requirements
### Requirement: The Sets strip
Edit activity's About it card and Add activity SHALL show a Sets strip for Strength, HIIT and Cardio, and for any activity that has sets. Closed, it SHALL read the number of sets and, when known, their total weight in the athlete's units, or "None". Open, it SHALL list one row per exercise, in the order first done, with its name and the summary the sets picture gives it, then Add exercise.

#### Scenario: Strip closed
- **WHEN** alice opens Edit activity on a workout of 8 sets totalling 4,900 kg
- **THEN** the Sets strip reads "8 sets · 4,900 kg"

#### Scenario: Nothing yet
- **WHEN** alice picks Strength in Add activity
- **THEN** the form shows a Sets strip reading "None", and opening it offers Add exercise

#### Scenario: A sport without sets
- **WHEN** alice opens Edit activity on a ride with no sets
- **THEN** no Sets strip is shown

#### Scenario: Sport changed after sets were typed
- **WHEN** alice types two sets in Add activity and then changes the sport to Yoga
- **THEN** the Sets strip stays, with its two sets

#### Scenario: Circuit
- **WHEN** a workout goes round squats and rows three times
- **THEN** the open strip lists one Squat row and one Row row, of three sets each

### Requirement: One sheet per exercise
Choosing an exercise's row SHALL open a sheet with its sets, numbered from 1, each with its reps or time and its weight. Done SHALL keep what was changed, and Cancel SHALL drop it. A wide window SHALL show the sheet as a dialog in which Tab moves through the fields in order. Nothing SHALL be saved to the activity until the form is.

#### Scenario: Fix a rep count
- **WHEN** alice opens Squat, changes its second set from 9 reps to 10 and chooses Done
- **THEN** the Squat row's summary counts 10 reps for that set, and the save bar names "Sets"

#### Scenario: Cancel
- **WHEN** alice changes a weight in the sheet and chooses Cancel
- **THEN** the set keeps its weight, and the form has no change

#### Scenario: Keyboard
- **WHEN** alice, in a wide window, presses Tab in the first set's reps
- **THEN** the focus moves to that set's weight, then to the second set's reps

### Requirement: Adding and removing sets
Add set SHALL add a set right after the exercise's last one with the same reps or time and weight, and no recorded time. Each set SHALL be removable. Remove exercise SHALL remove all of the exercise's sets, and so SHALL removing its last set and choosing Done. An activity SHALL hold at most 500 sets, rests included, and Add set and Add exercise SHALL be unavailable once it does.

#### Scenario: Copy the last set
- **WHEN** alice types a first set of 10 reps at 80 kg and chooses Add set twice
- **THEN** the exercise has three sets of 10 reps at 80 kg

#### Scenario: A set added to a circuit
- **WHEN** alice adds a squat set to a circuit whose last sets are a squat, then a row
- **THEN** the new set comes between them, and every other set stays where it was

#### Scenario: Remove an exercise
- **WHEN** alice chooses Remove exercise on Row
- **THEN** the strip no longer lists Row, and the other exercises are unchanged

### Requirement: Adding an exercise
Add exercise SHALL open a searchable list of the FIT profile's exercises, with those of the athlete's recent activities on the device first. An exercise the profile lists both plain and weighted SHALL be listed once. Search SHALL also find exercise categories, so a set can be logged by category alone. Choosing one SHALL open its sheet with one empty set, or, when the activity already has it, its existing sheet with a set added.

#### Scenario: Recent first
- **WHEN** alice, whose last workout had squats and rows, chooses Add exercise
- **THEN** Squat and Row are listed under Recent, above all exercises

#### Scenario: Search
- **WHEN** alice searches "calf"
- **THEN** the calf raise exercises and the Calf raise category are listed

#### Scenario: Exercise missing from the list
- **WHEN** alice can't find her sled carry and picks the Carry category
- **THEN** the set is stored with the carry category and no exercise name

#### Scenario: Already in the workout
- **WHEN** alice adds Squat to a workout with three squat sets
- **THEN** the Squat sheet opens with four sets, the last a copy of the third

### Requirement: Reps or a time
Each exercise's sheet SHALL offer Reps or Time. On Reps, a typed set SHALL need 1 to 9,999 reps. On Time, it SHALL need a time above zero and at most 24 hours, and SHALL store no reps. Done SHALL be unavailable while a typed set lacks its reps or time. A recorded set without reps SHALL be kept as it is.

#### Scenario: A plank
- **WHEN** alice adds Plank, chooses Time and types 0:45
- **THEN** the set is stored with 45 seconds and no reps

#### Scenario: Reps missing
- **WHEN** alice clears a typed set's reps
- **THEN** Done is unavailable until she types reps or removes the set

### Requirement: Weight is optional
A set's weight SHALL be typed in kg, or in lb for an athlete who reads imperial, up to 2,000 kg, and stored in grams. A blank weight SHALL store none, meaning bodyweight. A weight the athlete didn't change SHALL keep its stored grams exactly.

#### Scenario: Bodyweight
- **WHEN** alice types 20 push-ups and leaves the weight blank
- **THEN** the set is stored with 20 reps and no weight

#### Scenario: Unchanged in pounds
- **WHEN** alice, who reads pounds, corrects only the reps of a set recorded at 60 kg
- **THEN** the set's weight is still 60000 g

### Requirement: Recorded times and rests are kept
Correcting a recorded set's reps, weight or exercise SHALL keep its recorded start and time. The sheet SHALL show recorded times and SHALL NOT let them be changed. Recorded rests SHALL stay where they are, except that they SHALL be removed when no active set is left.

#### Scenario: Weight added to a watch's set
- **WHEN** alice adds 80 kg to a set her watch recorded at 12:30 lasting 41 seconds
- **THEN** the set has 80000 g and still starts at 12:30 and lasts 41 seconds, and the rests around it are unchanged

#### Scenario: Every set removed
- **WHEN** alice removes every exercise of an imported workout and saves
- **THEN** the activity has no sets and no rests, and its page shows no sets table

### Requirement: Changing an exercise
The sheet SHALL let the athlete change the exercise, from the same list Add exercise opens, and SHALL give every set in the sheet the new one. When the activity already has that exercise, the two SHALL become one row, each set staying where it was in the workout.

#### Scenario: The watch guessed wrong
- **WHEN** alice's watch recorded three deadlift sets as squats and she changes the exercise to Deadlift
- **THEN** the three sets are deadlifts with the same reps, weights and recorded times

#### Scenario: A set with no exercise
- **WHEN** alice opens the "Exercise" row of sets recorded with no exercise and changes it to Bench press
- **THEN** those sets are stored as bench presses

### Requirement: Saving sets
Saving the form SHALL store the sets at the Sets detail's visibility and rewrite the summary its picture is drawn from. The athlete's own views SHALL show the change at once. A change of sets SHALL be queued with the activity's other changes and sent in order, with no connection needed. Opening the editor again before it is sent SHALL start from the queued sets.

#### Scenario: Typed session
- **WHEN** alice saves a 52-minute Strength activity in Add activity with 8 typed sets
- **THEN** its page shows a sets table of 8 sets, and its feed card opens with the sets picture

#### Scenario: Offline, twice
- **WHEN** alice, offline, adds a set and saves, then opens Edit activity again and adds another
- **THEN** both sets are on the activity, and both are stored once she is back online

#### Scenario: Title edited while waiting
- **WHEN** alice changes the title while a change of sets is still waiting to upload
- **THEN** once both are sent, the activity has the new title and the new sets

### Requirement: Sets that can't be read aren't edited
When an activity's stored sets can't be loaded, the Sets strip SHALL say so and SHALL NOT open, and saving the form SHALL leave the sets as they are.

#### Scenario: Streams fail to load
- **WHEN** alice opens Edit activity and her workout's charts data can't be loaded
- **THEN** the Sets strip says its sets couldn't be loaded, and saving a new title keeps every set

### Requirement: Sets visibility offered with sets
Edit activity and Add activity SHALL offer the Sets detail under who sees the activity from the first set on, prefilled from the athlete's default, and SHALL stop offering it when no set is left.

#### Scenario: First set typed
- **WHEN** alice, whose Sets default is Followers, adds a set to a Public manual entry
- **THEN** Who sees it offers Sets, at Followers

### Requirement: The set editor is native on iOS
On iOS the exercise list and the exercise's sheet SHALL be the system's own sheets: grouped rows, a set removed by swiping, Cancel and Done (Add for a new exercise) in the bar, and Remove exercise in a group of its own. Each field SHALL be read by a screen reader with its set's number and what it holds.

#### Scenario: Swipe to remove
- **WHEN** alice swipes the third set on iOS and chooses Delete
- **THEN** the set is removed and the sheet lists two sets

#### Scenario: VoiceOver
- **WHEN** VoiceOver reaches the second set's weight
- **THEN** it reads the set's number, the weight and its unit
