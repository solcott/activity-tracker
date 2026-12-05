# feed/duplicate-compare Specification

## Purpose

Defines Compare: the side-by-side view of a duplicate import and the activity it repeats, opened from every duplicate. It says why they match, whether they cover the same ground, which is longer and what each recording adds, and choosing there is the duplicate's choice. It still works when the other activity can't be read, and shows beside the batch on wide windows.

## Requirements

### Requirement: Compare opens from every duplicate
An athlete SHALL be able to open Compare for one duplicate and what it repeats from:
- the batch's duplicate card
- the single-file import's duplicate notice
- the opened row of a batch

From Add a recording, they SHALL be able to compare the file with the activity it's added to. Compare SHALL open as a page of the import, never with a link of its own.

#### Scenario: From the batch
- **WHEN** alice's batch flags her Sep 8 Edge 840 ride as a duplicate of Morning Ride and she taps Compare on its card
- **THEN** the Compare page opens for that ride and Morning Ride

#### Scenario: From Add a recording
- **WHEN** alice opens Add a recording on Morning Ride, picks a file and taps Compare with Morning Ride
- **THEN** the Compare page opens without a choice bar, and Back returns to the import

### Requirement: Compare says why it's a duplicate
The Compare page SHALL open on the duplicate's reason, the same as its warning, with its start time:
- an exact copy
- another device
- recorded twice in the batch
- hours apart with the same length, which suggests the wrong time zone

#### Scenario: Zone-shifted
- **WHEN** a dive file reads 3 hours after a logged dive of the same length
- **THEN** the page opens saying they start 3 hours apart with the same length, and to check the time zone

### Requirement: Compare shows whether they cover the same ground
The page SHALL show both routes on one map, the other activity's in the athlete's route colour and the file's dashed in ink, with a legend naming each by where it is and its device. Its heading SHALL say:
- how much of the file's route lies along the other's, as a whole percent rounded down
- "The same route" for an exact copy

With no route on either side, it SHALL show both recordings' time spans as two lanes, with when they overlap in words.

#### Scenario: Another device
- **WHEN** 96% of the Edge 840 ride's length lies along Morning Ride's route
- **THEN** the card reads "96% of the route overlaps" over both lines

#### Scenario: Indoor rides
- **WHEN** neither recording has a route
- **THEN** the card shows two time lanes and reads when they overlap, with no map

### Requirement: Compare shows which is longer
The page SHALL show the two recordings' figures in two columns: distance, moving time, climb, the sport's speed or pace, and average heart rate, each only where either has it. Each difference SHALL be shown under the file's value. The heading SHALL name the longer one and by how much, or say they're identical.

#### Scenario: Longer file
- **WHEN** the file is 43.1 km and Morning Ride 42.3 km
- **THEN** the file's distance shows "+0.8 km" under it, and the heading reads "This file, by 0.8 km"

### Requirement: Compare shows what each recording adds
The page SHALL list each data channel either recording has (heart rate, power, cadence, altitude, temperature, and a dive's depth and water temperature) with a mark for each recording that has it. Its heading SHALL say how many channels the file adds, or that it adds nothing new. With Combine chosen, the page SHALL say what Combine keeps, as `feed/combined-activities` defines it.

#### Scenario: Power from the bike computer
- **WHEN** the Edge 840 file has power, cadence and temperature and Morning Ride doesn't
- **THEN** the heading reads that Edge 840 adds 3, and with Combine chosen the page says each stream comes from the recording with the most of it and the activity keeps Morning Ride's title, photos and who sees it

### Requirement: Choosing in Compare is the duplicate's choice
The page SHALL offer the duplicate's actions (Ignore, Import anyway, Combine) with its current choice selected, leaving out Combine while the other activity is still uploading. Choosing one SHALL set the duplicate's choice and close the page.

#### Scenario: Choosing Import anyway
- **WHEN** alice chooses Import anyway on the Compare page
- **THEN** the page closes and the duplicate's card shows Import anyway

### Requirement: Compare works when the other activity can't be read
If the other activity's data can't be loaded, each card SHALL say so with Retry, and the choice SHALL still work.

#### Scenario: Offline
- **WHEN** alice opens Compare offline for a duplicate of an activity in her log
- **THEN** the cards say Morning Ride couldn't be loaded, with Retry, and she can still choose Ignore

### Requirement: Compare beside the batch on wide windows
On a wide window the batch SHALL open Compare in its side pane, in place of its month grid, with the list beside it. Closing it, or choosing, SHALL put the grid back.

#### Scenario: Desktop
- **WHEN** alice taps Compare on a duplicate card in a desktop window 1200dp wide
- **THEN** the comparison fills the side pane while the batch list stays beside it
