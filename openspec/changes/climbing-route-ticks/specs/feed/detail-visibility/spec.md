# Spec Delta

## MODIFIED Requirements

### Requirement: Every piece of activity data has one category
Every summary field, stream channel, and lap or leg field of an activity SHALL belong to exactly one detail category (Start time, Heart rate, Power, Pace/Speed, Calories, Map, Physiology, Cadence & running form, Dive, Gear or Ticks) or be core. Core data SHALL always be at the activity's visibility. Data in no category SHALL be core.

#### Scenario: Heart rate everywhere it appears
- **WHEN** an activity has average and max heart rate, a heart rate channel, and laps with heart rate
- **THEN** all of them are in the Heart rate category

#### Scenario: Power family
- **WHEN** an activity has average, max and normalized power, work, and power, left/right balance, torque effectiveness, pedal smoothness, platform center offset and form power channels
- **THEN** all of them are in the Power category

#### Scenario: Physiology
- **WHEN** an activity has respiration rate, core temperature, SmO2 or total hemoglobin channels
- **THEN** they are in the Physiology category

#### Scenario: Cadence and running form
- **WHEN** an activity has average and max cadence, a cadence channel, laps with cadence, and vertical oscillation, stance time, step length, vertical ratio, stance time balance or leg spring stiffness channels
- **THEN** all of them are in the Cadence & running form category

#### Scenario: Dive
- **WHEN** a dive has depth, ppO2, CNS, N2 load, NDL, deco stop depth and time, TTS, gas switch, dive alert or tank pressure data
- **THEN** all of them are in the Dive category, and the dive summary (such as max depth and bottom time) is core

#### Scenario: Gear
- **WHEN** an activity lists the gear it used
- **THEN** that list is in the Gear category

#### Scenario: Core fields aren't hidden
- **WHEN** an athlete sets every category of a Public activity to Only me
- **THEN** any viewer still sees its sport, title, date, distance, elapsed and moving time, elevation gain, and its distance, altitude and temperature charts

#### Scenario: Uncategorized data is core
- **WHEN** an activity has gears, e-bike, jumps, grit or flow data
- **THEN** it is stored and served at the activity's visibility

#### Scenario: Ticks
- **WHEN** a climb lists the routes the athlete ticked (`climbing/route-ticks`)
- **THEN** those ticks are in the Ticks category
