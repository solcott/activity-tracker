## MODIFIED Requirements

### Requirement: The athlete chooses what to do with each duplicate
For each flagged import, the athlete SHALL choose one of three actions:
- **Ignore:** don't save it.
- **Import anyway:** save it as an activity of its own.
- **Combine:** save it and combine it with the activity it repeats.

The default action SHALL depend on the duplicate:
- **An exact copy:** Ignore.
- **Otherwise, in a batch, a duplicate whose sport differs from the activity it repeats:** Import anyway.
- **Otherwise:** Combine.

An import isn't saved until the search of the log has finished. Each duplicate SHALL offer Compare (`feed/duplicate-compare`), and a choice made there SHALL be the duplicate's choice.

#### Scenario: Default
- **WHEN** an import is flagged as a duplicate of a logged activity of the same sport, and isn't an exact copy
- **THEN** Combine is selected, and Ignore and Import anyway can be chosen instead

#### Scenario: Ignore
- **WHEN** an athlete ignores a flagged ride and saves the rest of the import
- **THEN** the ride is not saved, and their log is unchanged

#### Scenario: Walk during a ski day in a batch
- **WHEN** a batch holds a ski day from 9:00 to 15:00 and a walk from 12:00 to 12:30 recorded on a phone
- **THEN** the walk is flagged as overlapping the ski day, with Import anyway selected, and saving with the defaults keeps them as two activities

#### Scenario: Different sport in a single import
- **WHEN** an athlete imports one run file that overlaps a walk in their log
- **THEN** the run is flagged with Combine selected, as before

#### Scenario: Chosen in Compare
- **WHEN** an athlete opens Compare on a flagged ride and chooses Ignore
- **THEN** the ride's card shows Ignore, and saving leaves it out

### Requirement: Duplicates and Add a recording on the native import screen
On iOS the native import screen SHALL show the duplicate search's progress and failure with Retry, each duplicate's warning with Ignore, Import anyway and Combine (Combine left out while the logged activity is still uploading), and, opened with Add a recording, the activity the recording is added to with no visibility choices, refusing a file that starts too far from it. Each duplicate and the Add a recording preview SHALL open the native Compare page.

#### Scenario: Retrying the search
- **WHEN** the log search failed and alice taps Retry
- **THEN** the search runs again

#### Scenario: Adding a recording
- **WHEN** alice opens Add a recording from her activity's page and picks a file starting 20 hours later
- **THEN** the screen names her activity, says the file is too far from it, and Save is held back

#### Scenario: Comparing on iOS
- **WHEN** alice taps Compare on a duplicate's warning on iOS
- **THEN** the native Compare page opens, and choosing there sets the duplicate's choice
