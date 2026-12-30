# Spec Delta

## ADDED Requirements

### Requirement: The Pool strip
Add activity on a Swim or Pool Swim, and Edit activity on a manual entry of either or one that holds a pool length or a number of lengths, SHALL offer a Pool strip after Venue: the pool (25 m, 50 m, 25 yd or another length in meters or yards) and the number of lengths. Both SHALL be optional, and a pool picked with no lengths SHALL offer Clear pool. Closed, it SHALL read the lengths and pool it has, or "None".

#### Scenario: A counted swim
- **WHEN** alice adds a pool swim, picks 25 yd and enters 64 lengths
- **THEN** the closed strip reads "64 × 25 yd"

#### Scenario: Pool alone
- **WHEN** alice picks 50 m and enters no lengths
- **THEN** the closed strip reads "50 m pool", and the saved swim's page shows a 50 m pool

#### Scenario: Open water
- **WHEN** alice picks Open Water Swim in Add activity
- **THEN** no Pool strip is offered

#### Scenario: Sport changed later
- **WHEN** alice changes a saved swim with 64 lengths to Water Fitness, then opens Edit again
- **THEN** the Pool strip is still offered, and she can clear the lengths

#### Scenario: Recorded swim
- **WHEN** alice opens Edit on a pool swim imported from her watch
- **THEN** no Pool strip is offered

### Requirement: Lengths give the distance
While a swim has a number of lengths, its distance SHALL be that number times the pool's length, to the nearest meter. The form SHALL show the sum and SHALL NOT let the distance be typed, saying it comes from the lengths. Clearing the lengths SHALL bring back the distance the form had before them. Pace SHALL follow.

#### Scenario: Yards
- **WHEN** alice enters 64 lengths of a 25 yd pool in 32:30, in metric
- **THEN** the strip reads "64 × 25 yd = 1,600 yd (1.46 km)", the distance shows 1.46 km and the pace 2:13 /100 m

#### Scenario: Lengths cleared
- **WHEN** alice typed a distance of 1.5 km, entered 40 lengths of 25 m, then clears the lengths
- **THEN** the distance reads 1.5 km again and can be typed

#### Scenario: Distance alone
- **WHEN** alice types a distance of 1.5 km and leaves the strip closed
- **THEN** the swim is saved with that distance, no pool length and no number of lengths

### Requirement: Typed lengths read back exactly
The number of lengths SHALL be stored as typed. Opening the swim again, in any units, and changing its title, venue, sport or who sees it SHALL leave the number, the pool length and the distance exactly as stored.

#### Scenario: Made private
- **WHEN** alice changes a swim typed as 64 × 25 yd from Public to Only me and opens Edit again
- **THEN** the strip still reads "64 × 25 yd"

#### Scenario: Pool corrected
- **WHEN** alice changes that swim's pool from 25 yd to 25 m and saves
- **THEN** it still has 64 lengths, and its distance is 1,600 m

### Requirement: Pool and lengths have limits
A pool SHALL be 5 to 100 meters long, or as much in yards, with up to two decimals. Lengths SHALL be a whole number from 1 to 10,000. Lengths with no pool chosen SHALL ask for one. A refused field SHALL say why under it, and Save SHALL wait.

#### Scenario: No pool chosen
- **WHEN** alice enters 40 lengths with no pool chosen
- **THEN** the strip asks her to choose a pool, and Save is unavailable

#### Scenario: Hotel pool
- **WHEN** alice picks Other and enters 12.5 m, then 30 lengths
- **THEN** the distance is 375 m

### Requirement: The pool starts from where the athlete swims
With no pool stored or picked, the strip SHALL start on the pool of the athlete's latest swim at the entry's venue, else the venue's pool length, else the pool of their latest pool swim, from the swims the device holds, and SHALL say which. It SHALL store it only once lengths are entered, or a pool is picked.

#### Scenario: Two pools at one center
- **WHEN** alice picks a venue whose pool length is 50 m, where she last swam in the 25 yd pool
- **THEN** the strip starts on 25 yd and says it is from her last swim there

#### Scenario: New venue
- **WHEN** alice picks a venue with a 25 m pool where she has never swum
- **THEN** the strip starts on 25 m and says it is the venue's

#### Scenario: Not used
- **WHEN** alice leaves the strip closed with a pool suggested
- **THEN** it reads "None", and the swim is saved with no pool length

### Requirement: A suggested pool doesn't change a distance
Once lengths are entered or a pool is picked, picking another venue SHALL NOT change the pool.

#### Scenario: Venue picked last
- **WHEN** alice enters 40 lengths on a suggested 25 m pool, then picks a venue with a 50 m pool
- **THEN** the pool stays 25 m and the distance 1,000 m

### Requirement: Pool changes are named and work offline
The save bar SHALL name a changed Pool strip as "Pool", and SHALL NOT also name Figures for the distance that followed. Changing the pool or lengths SHALL work offline once they are on the device.

#### Scenario: Lengths corrected
- **WHEN** alice changes a saved swim's lengths from 64 to 66
- **THEN** the save bar reads "1 change" over "Pool"

#### Scenario: Offline
- **WHEN** alice corrects the lengths offline, then changes the title, and comes back online
- **THEN** the swim has the new lengths, their distance and the new title

### Requirement: The Pool strip is native on iOS
On iOS the pool SHALL be the system's inline picker and the lengths a row with its value trailing. A screen reader SHALL read the pool's unit in full and the distance as coming from the lengths.

#### Scenario: Accessibility text size
- **WHEN** alice opens the strip on iPhone at an accessibility text size
- **THEN** every choice, label and value is readable in full, and nothing overlaps

## MODIFIED Requirements

### Requirement: Add activity offers what the sport brings
Add activity SHALL offer, in one card with Sport and under the rules Edit activity follows: Crag for a climb, Routes for a climb that isn't indoors, Venue for a sport some venue facility admits, Pool for a Swim or Pool Swim, Dive site and Dive for a dive, and Sets for a workout. All SHALL be optional. A sport that brings none SHALL show Sport alone.

#### Scenario: A climb
- **WHEN** alice picks Climb in Add activity
- **THEN** Crag, Routes and Venue appear under Sport, each reading "None"

#### Scenario: An indoor climb
- **WHEN** alice picks Indoor Climb
- **THEN** the card offers Crag and Venue, and no Routes

#### Scenario: A pool swim
- **WHEN** alice picks a pool swim
- **THEN** the card offers Venue, then Pool

#### Scenario: A dive
- **WHEN** alice picks a dive and enters "Ginnie Springs" as its site
- **THEN** the saved dive's page names Ginnie Springs

#### Scenario: A run
- **WHEN** alice picks Trail Run
- **THEN** the card holds Sport alone
