# profile/profile-page

## ADDED Requirements

### Requirement: A profile opens on the athlete's portrait
Everywhere but the You tab, a profile SHALL open on a header filled by the athlete's photo, with their name as the page's headline, their handle and their badges in white over a shade at its foot. This SHALL hold for organizations too. On a phone it SHALL run edge to edge from the top of the screen, under the status bar and the page's bar, whose buttons SHALL read over any photo. The bio, sports, counts, Follow and About SHALL follow on the page's own ground. The You tab SHALL keep its sky.

#### Scenario: Bob's profile
- **WHEN** alice opens bob's profile on a phone
- **THEN** his photo fills the top of the screen with "Bob Tanaka", "@bob.test" and "Follows you" over its foot, and Follow is under it

#### Scenario: An organization that manages trails
- **WHEN** alice opens a land manager's profile on a phone
- **THEN** its "Manages trails in…" line is below the portrait, with the bio

#### Scenario: Scrolling
- **WHEN** the header has scrolled away
- **THEN** the bar is the page's own and holds the athlete's name

#### Scenario: Own profile elsewhere
- **WHEN** alice opens her own profile from an activity in the feed
- **THEN** it opens on her portrait, with Edit profile in Follow's place

### Requirement: A portrait without a photo
With no photo, or one that fails to load, the header SHALL be the app's dusk with the first letter of the name, very large, behind the words. While a photo loads the header SHALL be dusk alone, at the same size, so nothing moves when it arrives. The letter SHALL be decoration a screen reader skips.

#### Scenario: No photo
- **WHEN** a viewer opens the profile of Erin, who has no photo
- **THEN** the header is dusk with a large "E" behind her name

#### Scenario: Failed photo
- **WHEN** the photo can't be loaded
- **THEN** the header shows the letter, with no error

### Requirement: The portrait's words always read
The name, handle and badges SHALL keep a contrast of 4.5:1 or better over any photo. The name SHALL wrap and never be cut off, and the header SHALL grow, and its shade with it, when the words need more room. In a short window the header SHALL be a dusk band with the photo beside the words.

#### Scenario: A white photo
- **WHEN** the athlete's photo is plain white
- **THEN** the name, handle, badges and the bar's buttons all read

#### Scenario: Long name at the largest text size
- **WHEN** Erin Castellanos-Whitfield's profile opens with the largest text
- **THEN** her whole name shows over the shade

#### Scenario: Phone on its side
- **WHEN** a phone showing a profile is turned on its side
- **THEN** the header is a band with the photo beside the name, and the counts show without scrolling past a screen of photo

### Requirement: A labelled portrait stays covered
A photo the viewer's moderation settings blur SHALL be blurred across the whole header, with the way to show it that the avatar has today. Where the avatar isn't shown to the viewer at all, the header SHALL be as with no photo.

#### Scenario: Blurred photo
- **WHEN** an athlete's photo carries a label the viewer has set to blur
- **THEN** the header is blurred with Show, and choosing Show reveals the photo in the header

## MODIFIED Requirements

### Requirement: The header says who the athlete is
The profile header SHALL show the athlete's photo with their display name over it (on the You tab, in its sky with the name under it), with their handle under the name when they have a display name, followed by the labels' notices, their bio, with its mentions as links, and the sports they list. It SHALL show "Follows you" when the athlete effectively follows the viewer, never on the viewer's own profile, and "Approves followers" when the athlete's follow policy is approve.

#### Scenario: A mutual's profile
- **WHEN** bob opens alice's profile and alice follows bob back
- **THEN** the header shows "Follows you" under alice's name

#### Scenario: Own profile
- **WHEN** alice opens her own profile
- **THEN** the header shows no "Follows you" badge

#### Scenario: Sports listed
- **WHEN** alice's profile record lists run and ride
- **THEN** her header shows a Run chip and a Ride chip, in that order

#### Scenario: Signed out
- **WHEN** someone who isn't signed in reads erin's bio on the web, which mentions bob, who hides their profile from people who aren't
- **THEN** "@bob.test" is plain text for them

### Requirement: Wide windows put the header beside the list
From an Expanded width (840dp wide and 500dp tall) on Android, desktop and web, and from 840 points at a regular width on iOS, the header, counts, actions and About card SHALL sit in a 400dp pane scrolling on its own beside the Activities and Posts list. The portrait SHALL fill the pane's width with rounded corners, the words over its foot. Between 600dp and that width it SHALL be a dusk band across the page with the photo beside the words.

#### Scenario: Desktop window
- **WHEN** the profile opens in a desktop window 1200dp wide
- **THEN** the header, with the portrait 400dp wide, shows in a pane on the leading side and the activities list beside it
