# Spec Delta

## ADDED Requirements

### Requirement: The feed's accessory on iOS
On iOS 26.1 and later the Feed tab SHALL show the tab bar's bottom accessory as a dusk pill: this week's time, seven mini bars (today white) and a white Add opening Add's choices as the system menu. The other tabs SHALL show no accessory while nothing is recording. While the feed shows the pill, the feed's navigation bar SHALL NOT show Add. Before iOS 26.1 there SHALL be no accessory, and the feed's navigation bar SHALL keep its Add.

#### Scenario: The feed on iOS 26.1
- **WHEN** the athlete opens the feed on an iPhone with iOS 26.1
- **THEN** a dusk pill above the tab bar reads this week's time with its bars and Add, and the feed's bar has no Add

#### Scenario: Clubs
- **WHEN** the athlete switches to Clubs
- **THEN** no accessory shows

#### Scenario: iOS 18
- **WHEN** the athlete opens the feed on iOS 18
- **THEN** the feed's navigation bar has Add and there is no pill

### Requirement: The recording as the accessory
On iOS 26.1 and later, while a recording runs, every tab SHALL show the accessory as the live recording: a red dot, the elapsed time, the distance and the sport, and a Pause button (Resume while paused). A tap on the pill outside the button SHALL open Record. When the recording is saved or discarded the accessory SHALL return to the feed's pill on Feed and go away on the other tabs.

#### Scenario: Pausing from Clubs
- **WHEN** the athlete, recording a run, taps Pause in the accessory on Clubs
- **THEN** the recording pauses, the button becomes Resume, and Clubs stays on screen

#### Scenario: Opening Record
- **WHEN** the athlete taps the recording pill's time
- **THEN** Record opens

#### Scenario: Screen reader
- **WHEN** a screen reader reaches the recording pill
- **THEN** it reads "Recording run, 24 minutes 31 seconds, 3.2 miles" and then the Pause button
