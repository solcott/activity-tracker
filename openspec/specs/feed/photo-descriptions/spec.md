# feed/photo-descriptions Specification

## Purpose

Defines how athletes describe the photos they publish, for people who can't see them: where a description is added and changed, the reminder for photos without one, how descriptions reach records, and how every photo is announced and shown.

## Requirements

### Requirement: Every photo strip offers a description
Every form that adds photos to a record SHALL let the athlete describe each photo: the activity forms (Edit, Add activity, the save after recording, a single import), the gear editor, trail and site reports, club threads, and stewards' trail updates. Each photo tile SHALL show a chip reading "+ ALT" while the photo has no description and "ALT" with a check once it has one; tapping the chip or the photo SHALL open the description sheet for that photo. The chip SHALL say which photo it describes to a screen reader ("Add description to photo 2", "Edit description of photo 2").

#### Scenario: Describing a new photo
- **WHEN** an athlete adds two photos on Add activity and taps the second one's "+ ALT"
- **THEN** a sheet opens showing that photo with an empty Description field, focused

#### Scenario: Described photo
- **WHEN** the athlete enters a description and taps Done
- **THEN** the sheet closes and the second tile's chip reads "ALT" with a check

#### Scenario: Club thread
- **WHEN** a member attaches a photo to a new club thread
- **THEN** its tile offers "+ ALT" as an activity photo's does

### Requirement: The description sheet keeps the lexicon's limit
The description sheet SHALL show the photo, a multiline Description field with a hint saying who it is for, and a live count against 300 characters as people read them (graphemes). Over 300 the count SHALL turn to the error colour and Done SHALL be held back; Cancel SHALL leave the photo's description as it was. A description SHALL be stored trimmed, and a blank one SHALL count as none.

#### Scenario: Too long
- **WHEN** an athlete pastes 320 characters into the field
- **THEN** the count reads 320 of 300 in the error colour and Done can't be tapped

#### Scenario: Cleared
- **WHEN** an athlete deletes a photo's whole description and taps Done
- **THEN** the photo has no description and its chip reads "+ ALT"

### Requirement: Descriptions can be changed later
An activity's and a gear item's saved photos SHALL show their descriptions on Edit, and changing one SHALL update the record without uploading the photo again.

#### Scenario: Fixing a description
- **WHEN** an athlete edits their ride and changes its first photo's description
- **THEN** on save the activity record's image keeps its blob and carries the new description

### Requirement: A reminder for photos without a description
While a form holds photos it will publish without a description, it SHALL show one note naming how many ("1 photo has no description", "2 photos have no description") with Describe, which opens the first such photo's sheet, and Don't remind me. The note SHALL sit just above the form's save bar, or under the photo strip in a sheet that saves from its header. It SHALL never stop the form from saving, and SHALL be drawn as a notice, not as an error.

#### Scenario: Two undescribed photos
- **WHEN** an athlete has three photos on Edit and one is described
- **THEN** a note above Save reads "2 photos have no description", and Save works

#### Scenario: All described
- **WHEN** the athlete describes the last photo
- **THEN** the note goes away

### Requirement: The reminder can be turned off on a device
Don't remind me SHALL hide the reminder on that device from then on, in every form. Activity defaults SHALL have a "Remind me to describe photos" toggle, saying it applies to this device, which turns it back on. The reminder SHALL be on by default.

#### Scenario: Turned off
- **WHEN** an athlete taps Don't remind me on Add activity, then opens a trail report with an undescribed photo
- **THEN** no reminder shows

#### Scenario: Turned back on
- **WHEN** they turn "Remind me to describe photos" on in Activity defaults
- **THEN** the reminder shows again in forms with undescribed photos

### Requirement: Descriptions reach the record
A photo's description SHALL be written as its image's `alt` in the record that holds the photo, through every write path: publishing and editing an activity in its repo or tier space, saving and moving a gear item, and posting a trail report, site report, club thread or trail update. A queued write SHALL keep its photos' descriptions until it is sent.

#### Scenario: Followers activity
- **WHEN** an athlete publishes a Followers ride with a described photo
- **THEN** the activity record in their Followers space holds the image with that `alt`

#### Scenario: Gear moved
- **WHEN** an athlete changes a described gear photo's item from Only me to Public
- **THEN** the item in their repo holds the photo with the same `alt`

### Requirement: Every photo is announced by its description
Wherever the app draws a photo (activity cards and pages, the gallery, gear rows and pages, trail and site report photos, club thread photos, form tiles), a screen reader SHALL read its description. A photo without one SHALL be read by its place and what it belongs to: "Photo 2 of 4 of Morning ride", "Photo of Trail bike" for a gear item, "Photo 2 of 3" when there is no title. A blank description SHALL count as none on every platform.

#### Scenario: Undescribed photo in a gallery
- **WHEN** a screen reader user pages to the second of four undescribed photos of "Morning ride"
- **THEN** it reads "Photo 2 of 4 of Morning ride"

#### Scenario: Gear photo
- **WHEN** a screen reader reaches a gear row whose photo has the description "Blue gravel bike"
- **THEN** it reads "Blue gravel bike", where before it read nothing

### Requirement: The gallery shows a described photo's ALT
A described photo SHALL show an "ALT" badge in its lower-leading corner in the gallery. Tapping it SHALL show the description over the bottom of the photo, scrolling when longer than half the photo; tapping it again or moving to another photo SHALL hide it. Photos without a description SHALL show no badge.

#### Scenario: Reading the description
- **WHEN** a viewer taps the ALT badge on a described photo in the gallery
- **THEN** its description shows over the photo until they tap the badge again

### Requirement: Descriptions are native on iOS
On iOS the chip, the description sheet (a system sheet with its own bar), the reminder note, the Activity defaults toggle and the gallery badge SHALL be drawn natively with the same text, limits and rules as the shared UI.

#### Scenario: iOS sheet
- **WHEN** an athlete taps "+ ALT" on a photo in the iOS Edit form
- **THEN** a system sheet opens with Cancel, "Describe photo" and Done in its bar, and its count follows the same 300-grapheme limit
