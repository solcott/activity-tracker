# feed/dive-editor Specification

## Purpose

Lets a diver type the depth, water, gas and tank figures of a dive nobody recorded, when adding it or later, and see their air use worked out from them.

## Requirements

### Requirement: The Dive strip
Add activity on a dive, and Edit activity on a manual entry that is a dive or holds dive figures, SHALL offer a Dive strip after Dive site. Every field in it SHALL be optional, and an empty one SHALL store nothing. Closed, it SHALL read the max depth, water temperature and number of tanks it has, or "None".

#### Scenario: A dive from a paper logbook
- **WHEN** alice adds a dive with a max depth of 30.2 m, a water temperature of 26 °C and two tanks
- **THEN** the closed strip reads "30.2 m · 26° · 2 tanks", and the saved dive's page shows the depth and temperature

#### Scenario: Nothing known
- **WHEN** alice adds a 40-minute dive and leaves the strip closed
- **THEN** it reads "None", and the dive is saved with no dive figures

#### Scenario: Sport changed later
- **WHEN** alice changes a saved typed dive with a max depth to a pool swim, then opens Edit again
- **THEN** the Dive strip is still offered, and she can clear the depth

#### Scenario: Recorded dive
- **WHEN** alice opens Edit on a dive imported from her dive computer
- **THEN** no Dive strip is offered

### Requirement: Common figures first
The open strip SHALL show max depth, average depth, water temperature and visibility, and, under More dive figures, bottom time, water (salt or fresh) and dive number. More dive figures SHALL be open when one of its figures is stored.

#### Scenario: Dive number
- **WHEN** alice opens More dive figures, enters 212 as the dive number and picks Salt
- **THEN** the saved dive's page shows dive number 212 and salt water

### Requirement: Dive figures follow the form's units
Depths and visibility SHALL be in meters or feet, temperature in °C or °F, and pressures in bar or psi, following the form's units. An unchanged figure SHALL keep its exact stored value whatever units are shown, and switching units SHALL leave typed digits as they are.

#### Scenario: Feet and psi
- **WHEN** alice, in imperial, enters a max depth of 100 ft and a tank from 3,000 to 700 psi
- **THEN** a metric viewer sees 30.5 m and 207 to 48 bar

#### Scenario: Opened in other units
- **WHEN** alice opens that dive in metric, changes only the visibility and saves
- **THEN** its depth and pressures are exactly as they were stored

### Requirement: Dive figures have limits
A figure SHALL be refused outside these limits: depth over 0 to 400 m, water temperature −5 to 45 °C, visibility 0 to 150 m, bottom time 1 minute to the dive's duration, dive number 1 to 100,000. Average depth SHALL NOT be above the max. A refused figure SHALL say why under its field, and Save SHALL wait.

#### Scenario: Average above max
- **WHEN** alice enters a max depth of 18 m and an average of 21 m
- **THEN** the average's field says it can't be deeper than the max, and Save is unavailable

#### Scenario: No visibility
- **WHEN** alice enters a visibility of 0
- **THEN** the dive is saved with a visibility of 0

#### Scenario: Bottom time over the duration
- **WHEN** alice enters a bottom time of 60 minutes on a 48-minute dive
- **THEN** its field says it can't be longer than the dive, and Save is unavailable

### Requirement: Tanks are typed one at a time
The strip SHALL list the dive's tanks, each with its size, gas and pressures, and Add tank until there are 8. A tank SHALL open a sheet with its gas, size, start and end pressure and Remove tank. Done SHALL keep the changes and Cancel SHALL drop them. Only a gas SHALL be required, and a new tank SHALL start on Air.

#### Scenario: Two tanks
- **WHEN** alice adds an AL80 of air from 200 to 60 bar and an AL40 of EAN50 from 190 to 120 bar
- **THEN** the strip lists "AL80 · Air" over "200 → 60 bar" and "AL40 · EAN50" over "190 → 120 bar"

#### Scenario: Only the gas is known
- **WHEN** alice adds a tank, picks EAN32 and taps Done
- **THEN** the strip lists the tank as EAN32, and the dive's page shows EAN32 as its gas

#### Scenario: Canceled
- **WHEN** alice opens a tank, changes its end pressure and taps Cancel
- **THEN** the tank is as it was

### Requirement: A tank's gas
A tank's gas SHALL be Air, EAN32, EAN36 or another mix typed as whole percents of oxygen and helium, with oxygen from 1 to 100 and the two together at most 100. The dive's gases SHALL be its tanks' gases, each once, in the tanks' order.

#### Scenario: Trimix
- **WHEN** alice picks Other mix and enters 18% oxygen and 45% helium
- **THEN** the tank reads "Tx 18/45"

#### Scenario: Too much gas
- **WHEN** alice enters 60% oxygen and 50% helium
- **THEN** the sheet says the two can't be over 100%, and Done is unavailable

#### Scenario: Twin tanks of one gas
- **WHEN** alice adds two tanks of EAN32
- **THEN** the dive's page lists EAN32 once

### Requirement: A tank's size
A tank's size SHALL be picked from common tanks, each shown with its water volume, or typed. In metric a typed size SHALL be in liters; in imperial it SHALL be cubic feet with the rated pressure, from which the water volume is worked out. A size SHALL be from 0.5 to 50 liters. A stored size that isn't a common tank's SHALL be shown in liters and kept until changed.

#### Scenario: Typed in cubic feet
- **WHEN** alice, in imperial, picks Other and enters 80 cubic feet at 3,000 psi
- **THEN** the tank's stored volume is about 11.1 liters

#### Scenario: Reopened
- **WHEN** alice opens a tank stored with 11.6 liters, changes its end pressure and taps Done
- **THEN** its volume is still 11.6 liters

### Requirement: A tank's pressures
A start pressure SHALL be over 0 and at most 400 bar, and an end pressure from 0 to the start. Either SHALL be allowed alone. A refused pressure SHALL say why under its field, and Done SHALL wait.

#### Scenario: Swapped
- **WHEN** alice enters a start of 60 bar and an end of 200
- **THEN** the end's field says it can't be above the start, and Done is unavailable

#### Scenario: Psi typed as bar
- **WHEN** alice, in metric, enters a start of 3000
- **THEN** the start's field says it takes at most 400 bar

### Requirement: Air use is worked out
When every tank has a size and both pressures, and the dive has an average depth, the form SHALL show the diver's air use at the surface, saying it is worked out, and the dive SHALL store it. It SHALL follow a change of any figure it comes from and SHALL be removed when it can no longer be worked out. It SHALL NOT be typed.

#### Scenario: Two tanks
- **WHEN** alice's 48-minute dive averages 14.5 m, on an 11.1 L tank from 200 to 60 bar and a 5.7 L tank from 190 to 120
- **THEN** the form shows an air use of about 16.6 L/min, and the saved dive's page shows an RMV of 16.6 L/min

#### Scenario: One tank incomplete
- **WHEN** alice clears the second tank's end pressure
- **THEN** no air use is shown or stored

#### Scenario: Duration corrected
- **WHEN** alice changes that dive's duration to 60 minutes in Figures and saves
- **THEN** its RMV is about 13.3 L/min

#### Scenario: Unrelated change
- **WHEN** alice changes only the visibility of a dive whose stored RMV came from a dive computer
- **THEN** the stored RMV stays

### Requirement: Freediving has no tanks
On an apnea dive the strip SHALL leave out tanks and bottom time, unless the dive holds some.

#### Scenario: Pool apnea
- **WHEN** alice picks Pool Apnea in Add activity and opens Dive
- **THEN** it offers depth, water temperature and visibility, and no tanks

### Requirement: A typed dive draws no depth line
A dive with typed figures and no samples SHALL show them on its page and card as an imported dive does, and SHALL show no depth, temperature or tank pressure chart.

#### Scenario: Typed dive's page
- **WHEN** bob opens alice's typed dive with a max depth, a gas and a tank
- **THEN** he sees the depth, the gas and the tank's pressures, and no depth chart

### Requirement: Typed dive figures are as visible as the dive
Typed dive figures SHALL be served to whoever may see the activity, as an imported dive's summary is. The form SHALL NOT offer Dive data under who sees it for them.

#### Scenario: Followers dive
- **WHEN** alice, whose Dive data default is Only me, adds a Followers dive with a max depth
- **THEN** a follower sees the max depth, a stranger is served nothing of the dive, and the form offered no Dive data choice

### Requirement: Dive edits are named and work offline
The save bar SHALL name a changed Dive strip as "Dive", and putting every figure back SHALL take it off the count. Changing dive figures SHALL work offline once they are on the device, and SHALL keep a dive site, title or other figure changed separately.

#### Scenario: Site and depth
- **WHEN** alice changes a typed dive's site and its max depth in one edit
- **THEN** the save bar names Dive site and Dive, and the saved dive has both

#### Scenario: Two offline edits
- **WHEN** alice corrects the max depth offline, then the average depth, and comes back online
- **THEN** the dive has both corrections

### Requirement: The Dive strip is native on iOS
On iOS each figure SHALL be a row with its value trailing, a tank SHALL open a system sheet of grouped rows, and a tank SHALL also be removed by swiping its row. A screen reader SHALL read each figure with its unit in full, and each tank as one element.

#### Scenario: Accessibility text size
- **WHEN** alice opens the strip and a tank on iPhone at an accessibility text size
- **THEN** every label and value is readable in full, and nothing overlaps
