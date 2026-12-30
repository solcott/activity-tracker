# Spec Delta

## MODIFIED Requirements

### Requirement: The Dive strip
Add activity on a dive, and Edit activity on a dive or on a manual entry that holds dive figures, but not on a combined activity, SHALL offer a Dive strip after Dive site. Every field in it SHALL be optional, and an empty one SHALL store nothing. Closed, it SHALL read the max depth, water temperature and number of tanks it has, or "None".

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
- **THEN** the Dive strip is offered with only the figures she can fill in or correct

### Requirement: Common figures first
On a typed dive the open strip SHALL show max depth, average depth, water temperature and visibility, and, under More dive figures, bottom time, water (salt or fresh) and dive number. More dive figures SHALL be open when one of its figures is stored.

#### Scenario: Dive number
- **WHEN** alice opens More dive figures, enters 212 as the dive number and picks Salt
- **THEN** the saved dive's page shows dive number 212 and salt water

### Requirement: Tanks are typed one at a time
The strip SHALL list the dive's tanks, each with its size, gas and pressures, and Add tank until there are 8. A tank SHALL open a sheet with its gas, size, start and end pressure and, for a tank the athlete added, Remove tank. Done SHALL keep the changes and Cancel SHALL drop them. Only a gas SHALL be required, and a new tank SHALL start on Air.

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
A tank's gas SHALL be Air, EAN32, EAN36 or another mix typed as whole percents of oxygen and helium, with oxygen from 1 to 100 and the two together at most 100. A typed dive's gases SHALL be its tanks' gases, each once, in the tanks' order.

#### Scenario: Trimix
- **WHEN** alice picks Other mix and enters 18% oxygen and 45% helium
- **THEN** the tank reads "Tx 18/45"

#### Scenario: Too much gas
- **WHEN** alice enters 60% oxygen and 50% helium
- **THEN** the sheet says the two can't be over 100%, and Done is unavailable

#### Scenario: Twin tanks of one gas
- **WHEN** alice adds two tanks of EAN32
- **THEN** the dive's page lists EAN32 once

### Requirement: Air use is worked out
On a typed dive, when every tank has a size and both pressures and there is an average depth, the form SHALL show the diver's air use at the surface, saying it is worked out, and the dive SHALL store it. It SHALL follow a change of any figure it comes from and SHALL be removed when it can no longer be worked out. It SHALL NOT be typed.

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

## ADDED Requirements

### Requirement: Fill in what a dive computer didn't record
On a recorded dive the strip SHALL offer visibility, dive number, water type, lowest water temperature, and each tank's size, gas and pressures where the computer recorded none, within the strip's limits. Clearing a filled-in figure SHALL leave the dive without it.

#### Scenario: Visibility and a tank
- **WHEN** alice adds a visibility of 25 m and an AL80 of air from 200 to 60 bar to a dive recorded with no gas or tank
- **THEN** its page shows both, and its depth, times and charts are as recorded

#### Scenario: Temperature recorded
- **WHEN** alice opens the strip on a dive with a temperature chart
- **THEN** water temperature isn't offered

### Requirement: Correct a dive computer's settings
On a recorded dive an athlete SHALL be able to correct the visibility, the dive number, and a tank's size and gas though the file holds them.

#### Scenario: New computer
- **WHEN** alice changes a recorded dive number of 14 to 212
- **THEN** the dive's page shows 212

### Requirement: What the computer measured stays
Depths, times, ascent and descent rates, deco and oxygen figures, alerts, and recorded water type, water temperature and tank pressures SHALL NOT be offered on a recorded dive. The strip SHALL say which of depth, time, water temperature and water type were recorded and stay as they are.

#### Scenario: Transmitter tank
- **WHEN** alice opens a tank whose transmitter recorded 200 to 60 bar
- **THEN** the sheet shows both pressures as text, and offers its gas and size

#### Scenario: One pressure recorded
- **WHEN** a tank has a recorded start pressure and no end
- **THEN** only its end pressure can be entered, and it can't be above the start

### Requirement: Recorded tanks and gases stay listed
A recorded dive's list SHALL show its recorded tanks, then each recorded gas that no recorded tank holds, then the tanks its athlete added. Opening a gas SHALL open the tank sheet on it, and entering anything SHALL give it a tank. Only an added tank SHALL offer Remove tank.

#### Scenario: No transmitter
- **WHEN** alice opens Air on a dive recorded with a gas and no tank, and enters an AL80 from 200 to 60 bar
- **THEN** the dive has one tank, an AL80 of air from 200 to 60 bar

#### Scenario: Pony bottle
- **WHEN** alice adds an AL40 of air to a dive with one recorded tank
- **THEN** the list shows the recorded tank first, and only the AL40 can be removed

### Requirement: A corrected gas doesn't change the deco figures
Correcting a recorded gas SHALL change the dive's gases and SHALL NOT change its deco, nitrogen or oxygen figures. While one is corrected, the dive's page SHALL say to everyone who sees the dive that the gas was edited, what the computer was set to, and that its deco and oxygen figures are for that gas.

#### Scenario: Computer left on air
- **WHEN** bob opens a dive whose gas alice corrected from Air to EAN32
- **THEN** the page shows EAN32, and says the dive computer was set to Air and its deco and oxygen figures are for Air

### Requirement: Air use beside a dive computer's own
A recorded SAC SHALL stay. A recorded RMV SHALL stay unless a recorded tank's size is corrected. Otherwise the RMV SHALL be worked out as on a typed dive, saying so, from the recorded average depth and time, and only when every tank and gas listed is complete. It SHALL NOT be worked out for a closed-circuit dive.

#### Scenario: Size corrected
- **WHEN** alice corrects a recorded tank from 11.1 to 12 L on a dive with a recorded RMV
- **THEN** the page shows an RMV worked out for 12 L, and restoring the size brings back the recorded one

#### Scenario: Only the visibility
- **WHEN** alice adds a visibility to a dive with a recorded RMV
- **THEN** the RMV is as recorded

### Requirement: Recorded dive values can be restored
While a recorded value is corrected, the form SHALL show the computer's under it and offer Restore. Restoring, or typing the recorded value, SHALL bring it back exactly, and the dive SHALL then no longer say it was edited.

#### Scenario: Corrected twice
- **WHEN** alice changes a recorded dive number of 14 to 212 and a week later to 213
- **THEN** the form still says the dive computer said 14, and Restore brings back 14

### Requirement: Typed values on a recorded dive say so
The dive's page SHALL say under its stats which dive figures were edited or added by hand, with the dive number and gas the computer had, to every viewer who sees the dive. Feed cards and links SHALL NOT.

#### Scenario: Another viewer
- **WHEN** bob opens alice's Public dive with its number corrected from 14 to 212 and a visibility added
- **THEN** the page says the dive number was edited, that the computer said 14, and that visibility was added by hand

### Requirement: What a computer recorded wins over a late edit
If a recorded value reached the dive before an edit is sent, the recorded one SHALL stay. If its recorded tanks or gases changed meanwhile, the tank edits SHALL be left out, the rest SHALL be saved, and the athlete SHALL be told.

#### Scenario: Offline
- **WHEN** alice adds a visibility offline, then changes the title, and comes back online
- **THEN** the dive has both
