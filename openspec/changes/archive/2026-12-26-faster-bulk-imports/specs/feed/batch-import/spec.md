# Spec Delta

## MODIFIED Requirements

### Requirement: Reading shows progress and can be cancelled
While picked files are read, the import screen SHALL show how many files and activities have been read so far, counting files that turn out not to be activities. The athlete SHALL be able to cancel, which discards the batch and saves nothing.

#### Scenario: Cancel a long read
- **WHEN** an athlete cancels while a large export is still being read
- **THEN** the screen returns to picking a file, and nothing is saved

#### Scenario: Thousands of other files
- **WHEN** an export holds 10,000 wellness files before its first activity
- **THEN** the number of files read keeps rising while they are passed

### Requirement: One action for many duplicates
With the list filtered to duplicates, the athlete SHALL be able to set Ignore, Import anyway or Combine for every duplicate the filter shows at once. Choosing Combine SHALL set Import anyway for any shown duplicate that can't be combined yet, and SHALL leave each exact copy's action as it is. Each duplicate's action SHALL still be changeable on its own afterwards.

#### Scenario: Ignore every duplicate
- **WHEN** an athlete filters a batch of 2,300 activities to its 1,050 duplicates and chooses Ignore for all
- **THEN** every duplicate shows Ignore, and saving saves only the other 1,250

#### Scenario: Combine where possible
- **WHEN** an athlete chooses Combine for all shown duplicates, and one repeats a logged activity that is still uploading
- **THEN** that one shows Import anyway, and the rest show Combine

#### Scenario: Exact copies left out
- **WHEN** an athlete chooses Combine for all of a batch's 288 exact copies and 2 other duplicates
- **THEN** the 2 show Combine, the 288 still show Ignore, and saving saves each copied activity once

#### Scenario: One exact copy combined by choice
- **WHEN** an athlete sets Combine on one exact copy's own row
- **THEN** that copy is combined with what it repeats

## ADDED Requirements

### Requirement: A long save keeps its pace
The time a batch save takes to queue each activity, on its own or combined, SHALL NOT grow with how many the save has already queued. Queuing an activity SHALL NOT wait for earlier ones to upload, except a copy combined into a logged activity whose own changes are still queued.

#### Scenario: Late in a large import
- **WHEN** a save has queued 1,000 activities
- **THEN** queuing the next takes about as long as queuing one of the first did

#### Scenario: Combining while offline
- **WHEN** the connection drops while a batch's copies are being combined with each other
- **THEN** the rest are still queued, and they upload when the connection comes back

### Requirement: A save goes on in a hidden browser tab
On the web, a batch save SHALL go on while its tab is hidden. It MAY be slower than while the tab is shown, since browsers give hidden tabs less processor time, but it SHALL NOT wait on a timer, which they delay by up to a minute.

#### Scenario: Another tab in front
- **WHEN** the athlete switches to another tab for 10 minutes during a save
- **THEN** the save goes on queuing activities the whole time, though fewer than with its tab in front
