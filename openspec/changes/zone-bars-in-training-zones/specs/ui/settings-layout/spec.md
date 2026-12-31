# ui/settings-layout

## ADDED Requirements

### Requirement: A closed set of zones shows its zones as colour blocks
On the Training zones page each closed set, the defaults and every sport with its own, SHALL show one kind of its zones as a band of blocks under its name and thresholds. Each block SHALL hold the zone's number and its whole range, on the zone's colour from the training-zone palette, lowest first. On a phone the band SHALL run edge to edge. An open set SHALL show every kind it offers as it does today, and no band.

#### Scenario: The defaults
- **WHEN** an athlete whose threshold heart rate is 170 bpm opens Training zones
- **THEN** Default zones shows five blocks, reading 1 "0–115", 2 "116–142", 3 "143–160", 4 "161–179" and 5 "180+", from grey to red

#### Scenario: Opening a set
- **WHEN** the athlete taps the band or the name of Run zones
- **THEN** the set opens to its thresholds and each kind of zone with its list, and the band is gone until it closes

### Requirement: The band shows the kind a sport is trained by
The band SHALL show pace for running and swimming, power for riding and rowing, and heart rate for the defaults and every other sport. When that kind can't be worked out, it SHALL show another kind the set offers that can. The kind SHALL be told by the band's label for a screen reader.

#### Scenario: Riding by power
- **WHEN** an athlete's Ride zones have a threshold power of 265 W
- **THEN** its band shows the seven power zones in watts

#### Scenario: Running without a pace
- **WHEN** Run zones have a threshold heart rate and no threshold pace
- **THEN** the band shows the heart rate zones

### Requirement: Whole ranges always fit
Every block SHALL show its range whole, on one line, at every width and text size. The band SHALL wrap to more rows when the ranges don't fit on one, keeping the zones in order, with each row filling the band's width. A zone open at the end SHALL read "180+"; for pace, the slowest SHALL read "5:50+" and the fastest "<4:27". The unit SHALL be the one in the set's line of thresholds.

#### Scenario: Seven zones on a phone
- **WHEN** a set shows seven power zones on a phone 360dp wide
- **THEN** four blocks stand over three, each with its whole range

#### Scenario: Large text
- **WHEN** the text is at its largest size
- **THEN** the band takes the rows it needs and no range is cut off or overlaps

### Requirement: A set with no zones yet says what it needs
A closed set none of whose zones can be worked out SHALL show, in place of the band, the line saying which threshold to enter.

#### Scenario: No thresholds
- **WHEN** an athlete has entered no threshold
- **THEN** Default zones reads "No thresholds yet" over a line saying to enter a threshold heart rate, and shows no blocks

### Requirement: A screen reader hears the band's zones
The band SHALL be part of its set's one control, which SHALL be read as the set's name, its thresholds, whether it is open, and the kind of zone the band shows. The zones themselves SHALL be read one by one in the open set.

#### Scenario: VoiceOver on a closed set
- **WHEN** VoiceOver reaches Ride zones while closed
- **THEN** it reads the name, "265 W", "Power zones" and "collapsed" as one element

## MODIFIED Requirements

### Requirement: Training zones is native on iOS
On iOS the Training zones page SHALL be drawn with the system's own grouped list and navigation bar, and SHALL list the default zones and then each sport with its own, each with its heading, what it applies to, Edit, its thresholds, and each kind of zone it offers with its model and its zones, or what it needs to work them out, in the shared page's words. A closed set SHALL show its zones as colour blocks, as the shared page does. Its loading SHALL follow `ui/content-loading`.

#### Scenario: The defaults
- **WHEN** alice's threshold heart rate is 170 bpm, her max 190, her resting 55 and her threshold power 250 W, and she opens Training zones
- **THEN** the Default zones read "Threshold heart rate 170 bpm", "Max heart rate 190 bpm", "Resting heart rate 55 bpm" and "Threshold power 250 W", then her heart rate zones and her power zones, each with its model

#### Scenario: A sport's threshold from the defaults
- **WHEN** alice's running zones set only a threshold heart rate of 172 bpm
- **THEN** her Run zones read "Threshold heart rate 172 bpm" and "Max heart rate 190 bpm (default)"

#### Scenario: A threshold not set
- **WHEN** alice has no threshold power
- **THEN** it reads "Not set", and her power zones read "Enter your threshold power to see these zones."

#### Scenario: Opening the defaults
- **WHEN** alice taps Edit beside Default zones
- **THEN** the default zones' form opens
