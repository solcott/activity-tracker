# feed/combined-activities Specification

## Purpose

Lets an athlete turn several of their own recordings of what was one activity into a single combined activity. The recordings may be at the same time on different devices, or one after another across a device change or a break. The combined activity counts once and is built from its members, and each member can still be opened on its own.

## Requirements

### Requirement: Combined activity lists its members
A combined activity SHALL be an activity of its own whose record lists between 2 and 10 members, each another activity by the same athlete. Combining SHALL NOT rewrite any member's record, streams, track, original file or devices.

#### Scenario: Combine two rides
- **WHEN** an athlete combines their watch's ride with their bike computer's recording of it
- **THEN** a new combined activity lists both as members, and each member's record and streams are unchanged

#### Scenario: Too many members
- **WHEN** an athlete tries to add an eleventh activity to a combined activity
- **THEN** the app refuses and the combined activity keeps its ten members

### Requirement: Membership links are checked
The AppView SHALL treat a combined activity's members as untrusted. It SHALL ignore a member that:
- belongs to another athlete;
- is itself a combined activity;
- is already a member of an earlier-created combined activity;
- has a different visibility from the combined activity.

An ignored member SHALL show as an activity in its own right.

#### Scenario: Someone else's activity
- **WHEN** a combined activity's record lists another athlete's activity as a member
- **THEN** that activity still shows in its athlete's feeds, and the combined activity's page doesn't list it

#### Scenario: Claimed twice
- **WHEN** two of an athlete's combined activities list the same member
- **THEN** it counts as a member of the one created first only

### Requirement: Feeds show the combined activity once
Feeds, the athlete's activity list and their activity count SHALL show a combined activity in place of its members. They SHALL NOT show a member on its own while it is a member. Queries by start time, which look for duplicates, SHALL still return members, each naming the combined activity it is part of.

#### Scenario: Timeline
- **WHEN** a follower's timeline covers a day on which the athlete combined two recordings of one ride
- **THEN** it shows one card, the combined activity's

#### Scenario: Activity count
- **WHEN** an athlete with three activities combines two of them
- **THEN** their profile counts two activities

#### Scenario: Looking for duplicates
- **WHEN** a client queries the athlete's activities by start time over the day of a combined ride
- **THEN** it gets the combined ride and both members, each member naming the combined ride

### Requirement: Members open on their own
A combined activity's page SHALL list its members, oldest first, each named by its device or start time, and each SHALL open on its own page with its own figures and charts. A member's page SHALL link to the combined activity.

#### Scenario: See the bike computer's recording
- **WHEN** an athlete opens the combined ride and taps its Edge 840 member
- **THEN** the Edge 840 recording's page shows its own figures and charts, with a link back to the combined ride

### Requirement: Each channel comes from its top-ranked member
For each channel, at each moment, the combined activity SHALL take the sample of the highest-ranked member with a sample then. With no ranking from the athlete, members SHALL rank by how much of the channel they recorded, most first.

#### Scenario: Strap heart rate and meter power
- **WHEN** an athlete combines a watch recording with heart rate only and a bike computer recording with power and heart rate that has more heart rate samples
- **THEN** the combined activity's heart rate is the bike computer's and its power is the bike computer's

#### Scenario: Device dies
- **WHEN** an athlete combines a watch ride that stops at 10:40 with a phone ride from 10:38 to 12:00
- **THEN** the combined activity's heart rate comes from the watch until 10:40, and from the phone after that

### Requirement: A member counts only while it recorded
A member SHALL count as recording only where it has samples (its streams, else its track), in stretches with no gap longer than two minutes. A stretch shorter than a minute, apart from the rest, SHALL be left out. Grouping members, legs, figures, charts and the map SHALL follow these stretches, not the span the member's file states. A member with no samples SHALL count for its whole span.

#### Scenario: Bike computer dies, watch finishes the ride
- **WHEN** an athlete combines an Edge ride whose file spans 19:31 to 21:04 but which recorded only until 20:05, plus a few points at 21:04, with a watch ride from 20:28 to 20:57
- **THEN** the combined ride runs 19:31 to 20:57, has two legs (the Edge's, then the watch's), and its moving time, distance and elevation gain add both up

#### Scenario: Both devices paused together
- **WHEN** an athlete combines a watch and a bike computer recording of one ride that both auto-paused for 10 minutes at a café
- **THEN** the combined ride has no legs, since the same devices recorded before and after the pause

### Requirement: Back-to-back members join end to end
Members that follow one another SHALL join into one timeline from the first start to the last end. Each member's distance SHALL continue from the combined distance at the moment it starts. The time between members SHALL hold no samples.

#### Scenario: Ski day with lunch
- **WHEN** an athlete combines a ski morning of 9:00 to 11:45 covering 22 km with an afternoon of 13:00 to 15:30 covering 18 km
- **THEN** the combined activity spans 9:00 to 15:30, its distance chart reaches 40 km, and no samples fall between 11:45 and 13:00

### Requirement: Back-to-back members show as legs
When members follow one another, the combined activity SHALL show each as a leg with its own times and distance. Its map line SHALL break between members instead of joining them.

#### Scenario: Shuttle runs
- **WHEN** an athlete combines three MTB runs taken by shuttle
- **THEN** the combined activity shows three legs, and its map draws three lines with no line along the shuttle road

### Requirement: Summary figures come from the combined data
The combined activity's summary figures SHALL reflect what it combines:
- **Elapsed time:** from when the first member started recording to when the last stopped.
- **Moving time:** the members' moving time added up, without counting overlapping time twice.
- **Distance and elevation gain:** each time counted once, taken from the member each comes from.
- **Averages and maxima:** worked out from the combined channels.

#### Scenario: Lunch counts in elapsed time
- **WHEN** an athlete combines a 2 h 45 min morning and a 2 h 30 min afternoon with a 1 h 15 min lunch between
- **THEN** the combined activity's elapsed time is 6 h 30 min, and its moving time is at most 5 h 15 min

#### Scenario: Two devices don't double distance
- **WHEN** an athlete combines a watch and a bike computer recording of the same 50 km ride
- **THEN** the combined distance is about 50 km, not 100 km

### Requirement: Laps, sets and dive data come from one member
For laps, legs, sets, pool lengths and dive data:
- When members overlap in time, the combined activity SHALL take each kind from the highest-ranked member that has it.
- When members are back to back, it SHALL take each member's in turn.

Dive data here covers alerts, gas switches, tanks and settings.

#### Scenario: Laps from the bike computer
- **WHEN** an athlete combines a watch ride without laps and a bike computer ride with five laps
- **THEN** the combined activity has the bike computer's five laps

### Requirement: Combined activity starts from the activity combined into
When the athlete combines another activity into one of theirs, the new combined activity SHALL take that activity's title, description, photos, sport and visibility. Editing them later SHALL change the combined activity only, not its members.

#### Scenario: Title kept
- **WHEN** an athlete, on their ride titled "Lunch loop", combines it with a bike computer recording titled "Morning Ride"
- **THEN** the combined activity is titled "Lunch loop", and the bike computer recording keeps "Morning Ride"

### Requirement: Members share the combined activity's visibility
Combining SHALL move each member to the combined activity's visibility. Changing a combined activity's visibility SHALL move its members with it. Each member's detail categories SHALL be capped at the combined activity's visibility.

#### Scenario: Combine a Public recording into a Followers activity
- **WHEN** an athlete combines a Public recording into their Followers activity
- **THEN** the recording becomes Followers

### Requirement: Combined detail categories never widen a member's
Each detail category of a new combined activity SHALL default to the narrowest visibility any member has for it.

#### Scenario: Heart rate kept private
- **WHEN** an athlete combines a ride whose heart rate is Only me with a ride whose heart rate is Public
- **THEN** the combined activity's heart rate is Only me

### Requirement: Likes and comments on members count
A combined activity's like count, comment count and comment list SHALL include those on its members, under the same rules for who may see them as on the combined activity.

#### Scenario: Like given before combining
- **WHEN** a follower liked a ride that the athlete later combines with another recording
- **THEN** the combined activity's like count includes that like

### Requirement: Combine with an activity from the same day
On their own activity's page, an athlete SHALL be able to combine it with another of their activities that started within 12 hours of it. They pick from a list of those activities, each showing its sport, start and device. An activity that is already a member of another combined activity, or is a combined activity itself, SHALL NOT be offered. On a combined activity, combining SHALL add the picked activity as a member.

#### Scenario: Combine after lunch
- **WHEN** an athlete opens their morning ski activity and picks their afternoon one from the list
- **THEN** a combined activity of the two replaces both in their feed

#### Scenario: Add a third
- **WHEN** an athlete adds a third recording to a combined activity of two
- **THEN** the combined activity lists three members and is rebuilt from all three

### Requirement: Remove a member or split
The athlete SHALL be able to remove one member from a combined activity of three or more members, which is rebuilt without it. They SHALL also be able to split a combined activity, which deletes it and leaves every member as an activity of its own. Removing a member from a combined activity of two SHALL split it.

#### Scenario: Split
- **WHEN** an athlete splits a combined activity of two rides
- **THEN** the combined activity is gone, and both rides show in their feed again with their own figures

### Requirement: Delete with or without members
Deleting a combined activity SHALL ask whether to delete its members too. Deleting with members SHALL delete each member with its streams, track, original file and devices. Deleting without members SHALL leave each as an activity of its own. Deleting a member SHALL rebuild the combined activity without it, or split it if one member would be left.

#### Scenario: Delete everything
- **WHEN** an athlete deletes a combined activity together with its members
- **THEN** the combined activity and every member are gone, with their streams and original files

#### Scenario: Delete one of two members
- **WHEN** an athlete deletes one member of a combined activity of two
- **THEN** the combined activity is gone, and the other member stands on its own

### Requirement: The combine picker is native on iOS
On iOS the combine picker SHALL be a native list under the system's bar: the explanation as one line with More, then each candidate with its type's icon, title, start and length, device, and its overlap with this activity as two lanes and in words, a tap on its Combine combining it with a spinner on that row while the others wait, why combining failed, and a message when there is none to combine with; its loading and failures as `ui/content-loading` says.

#### Scenario: Picking
- **WHEN** an athlete on iOS taps a candidate in the combine picker
- **THEN** that row shows a spinner, the other rows can't be tapped, and the two activities are combined

#### Scenario: Nothing to combine
- **WHEN** the athlete has no other activity within 12 hours
- **THEN** the picker says there is none to combine with

### Requirement: Combine candidates show how they overlap
The combine picker SHALL draw each candidate with a two-lane time bar on one axis for the whole list: this activity's span in one lane and the candidate's in the other, with when they overlap, or that they don't and how far apart they start, in words under it. The bar SHALL be decorative to screen readers, which read the words.

#### Scenario: A watch recording of the same ride
- **WHEN** alice opens Combine on her 7:12 to 8:31 AM ride and her watch recorded 7:10 to 8:15 AM
- **THEN** the watch's row shows the two lanes overlapping and reads "Overlaps 7:12 AM to 8:15 AM"

#### Scenario: A walk after the ride
- **WHEN** her walk started at 9:02 AM
- **THEN** its row shows no overlap and reads that it starts 31 min after the ride ends

### Requirement: Combining returns to the combined activity's page
After combining, the athlete SHALL land on the combined activity's page, with the pages they came through (the picker, Edit activity when it was opened from there, and the page of the activity combined) gone from the way back.

#### Scenario: Combined from Edit
- **WHEN** alice opens Combine from Edit and picks her watch recording
- **THEN** she lands on the combined activity's page, and Back goes where she was before opening the ride

### Requirement: A combined activity keeps the sets its athlete edited
Editing a combined activity's sets SHALL change the combined activity only, not its members. Once edited, a rebuild SHALL keep its sets, including when the athlete removed them all, rather than take its members' again. Recorded starts SHALL move with the activity's start. Whether its sets were edited SHALL be stored where the sets are, so only viewers the Sets detail admits can tell.

#### Scenario: Edited, then rebuilt
- **WHEN** alice corrects a weight on her combined workout and then adds a third recording to it
- **THEN** the combined workout keeps her corrected sets, and each member keeps the sets it recorded

#### Scenario: Not edited
- **WHEN** alice adds a recording to a combined workout whose sets she never edited
- **THEN** its sets come from its members by rank, as before

#### Scenario: All removed
- **WHEN** alice removes every set of a combined workout and later changes which recording its heart rate comes from
- **THEN** the combined workout still has no sets

### Requirement: Editing a manual entry rebuilds its combined activity
Changing the date or figures of a manual entry (`record/manual-entry`) that is a member of a combined activity SHALL change the member and rebuild the combined activity from its members, keeping its title, description, photos, chosen sources, edited sets and detail visibilities. Both SHALL change or neither SHALL.

#### Scenario: Corrected distance
- **WHEN** alice combined a typed 5 km warm-up with a recorded race, and corrects the warm-up to 3 km
- **THEN** the warm-up shows 3 km and the combined run's distance is 2 km less

#### Scenario: Can't be rebuilt now
- **WHEN** alice saves that correction with no connection
- **THEN** nothing is saved, and the form stays open and says why

### Requirement: A combined activity's own figures aren't edited
Edit activity SHALL NOT offer When or Figures on a combined activity, even when every member is a manual entry. Its figures SHALL come from its members.

#### Scenario: Two typed halves
- **WHEN** alice opens Edit on a combined activity made of two manual entries
- **THEN** it offers no When or Figures, and Edit on either member offers both

### Requirement: Correcting a member rebuilds its combined activity
Correcting or filling in a figure of a recording that is a member of a combined activity SHALL change the member and rebuild the combined activity, as editing a manual entry does. Both SHALL change or neither SHALL.

#### Scenario: Treadmill warm-up
- **WHEN** alice corrects the treadmill half of a combined run from 3 to 3.5 km
- **THEN** that member shows 3.5 km and the combined run's distance is 0.5 km more

### Requirement: Recorded figures come before added ones
Where members overlap, a combined activity SHALL take a figure a device recorded before one its athlete added by hand, whichever member ranks first. It SHALL say which of its figures were edited or added, and SHALL NOT offer to restore them.

#### Scenario: Two devices, one with calories
- **WHEN** alice added 600 kcal to her bike computer's ride, then combines it with her watch's ride, which recorded 540
- **THEN** the combined ride shows 540 kcal, with nothing saying calories were added

#### Scenario: Only an added figure
- **WHEN** neither recording has calories but alice added 600 kcal to one
- **THEN** the combined ride shows 600 kcal and says they were added by hand

### Requirement: Moving a member rebuilds its combined activity
Correcting the time or time zone of a recording that is a member of a combined activity SHALL change the member and rebuild the combined activity from its members at their new times. Both SHALL change or neither SHALL. While any member's start is moved, the combined activity SHALL say its time was edited, and SHALL NOT offer to restore it.

#### Scenario: Two clocks lined up
- **WHEN** alice combined her watch's ride with her bike computer's, whose clock was 3 minutes behind, and moves the bike computer's 3 minutes later
- **THEN** the combined ride's heart rate and power line up, and its page says its time was edited

#### Scenario: Can't be rebuilt now
- **WHEN** she saves that with no connection
- **THEN** nothing is saved, and the form stays open and says why

### Requirement: Correcting a member's lengths rebuilds its combined activity
Edit activity SHALL NOT offer Lengths on a combined activity, and SHALL offer it on its members. Correcting a member's lengths or pool SHALL change the member and rebuild the combined activity, with a connection. Both SHALL change or neither SHALL. A later rebuild SHALL keep the member's corrected lengths, and the combined activity SHALL say its lengths were edited while it shows corrected ones.

#### Scenario: Swim and heart rate strap
- **WHEN** alice splits a length of the watch swim in a swim combined from her watch and a heart rate strap
- **THEN** the watch swim and the combined swim both have one more length

#### Scenario: Rebuilt later
- **WHEN** she then adds a third recording that has no lengths
- **THEN** the combined swim still has the corrected lengths

### Requirement: Completing a member dive rebuilds its combined dive
Edit activity SHALL NOT offer Dive on a combined activity, and SHALL offer it on its members. Changing a member's dive figures SHALL change the member and rebuild the combined activity, with a connection. Both SHALL change or neither SHALL. A later rebuild SHALL keep them.

#### Scenario: Two computers on one dive
- **WHEN** alice adds a visibility of 25 m to the first-ranked of two recordings combined into one dive
- **THEN** that recording and the combined dive both show 25 m

#### Scenario: The other computer
- **WHEN** she adds it to the other recording instead
- **THEN** only that recording shows it
