# Spec Delta

## ADDED Requirements

### Requirement: Native strips come from the design system
Every native page SHALL draw its strips from the design system's two strip views, never a screen's own copy.
- A summary strip SHALL be a system disclosure group whose label is the shared strip label.
- A figure strip SHALL be the shared card header, whose chevron is in the secondary colour and turns when open, with the shared strip motion.

#### Scenario: Threshold history on iOS
- **WHEN** Threshold history is opened on an iPhone
- **THEN** each group opens and closes as a disclosure group with the same label as the Training zones strips

#### Scenario: Strip labels alike
- **WHEN** Edit profile, Training zones and a sport's zones are compared on iOS
- **THEN** their strip titles, summaries and line limits look the same

### Requirement: Native stats, badges and capsules come from the design system
A native page SHALL draw a stat as the design system's stat block, with the value over a muted label. It SHALL draw a small badge (Follows you, PR, a count) as the design system's mark badge, and a profile's sport as the design system's sport capsule. The audience mark and the notice chip SHALL also live in the design system.

#### Scenario: Profile and activity badges alike
- **WHEN** a profile's "Follows you" badge and an activity card's mark are compared
- **THEN** they share one shape and fill

### Requirement: Native screens use no colour literals or fixed text sizes
A native screen SHALL take every colour from the asset catalog or the system's semantic colours, and every text size from the system's text styles, so it follows dark mode and Dynamic Type. A warning SHALL use the error colour, or secondary text with an icon.

#### Scenario: Larger text
- **WHEN** the athlete sets the largest accessibility text size and opens Edit profile
- **THEN** the photo badge's text grows with the rest

#### Scenario: Hidden detail
- **WHEN** Edit profile says a detail is now hidden
- **THEN** the line is in the secondary colour with an icon, not orange

### Requirement: The design gallery shows the shared views
The design gallery SHALL show, light and dark, with reference snapshots:
- a summary strip open and closed;
- a figure strip;
- a stat block;
- a mark badge;
- a sport capsule;
- an audience mark;
- a notice chip;
- a zone bar.

#### Scenario: Gallery snapshot
- **WHEN** the gallery's snapshot suite runs on the iOS 26.0 simulator
- **THEN** it compares an image for each of those views in both appearances
