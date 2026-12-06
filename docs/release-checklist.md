# Pre-1.0 release checklist

Checks that need hardware or an environment CI and the simulators can't give, held until someone has it. Each names the change it came from; tick it here once done and note the device and OS.

## iOS on a real device

- [ ] **Heart rate strap** (record-heart-rate-sensors, tasks 1.4 and 6.2). On an iPhone with a Bluetooth heart rate strap:
  - Settings → Sensors: Look finds the strap, Pair keeps it, and the first scan asks for Bluetooth.
  - Record: the pill's heart goes from connecting to the rate within a few seconds of opening Record, and back to connecting when the strap is taken off and put on again.
  - Record a ride for 10+ minutes with the phone locked: the rate keeps arriving (check the saved activity's heart rate chart for no gap), and walking out of range then back gives a lost notice, then reconnects quietly with a gap in the stream.
  - Save: the strap's maker, model and serial show in the new-strap prompt; adding it as gear picks it on the next recording.
  - State restoration: force the app out mid-recording (or let iOS end it) and reopen: the strap is still paired and the recording is offered back, not resumed by itself.
  - Bluetooth refused in Settings: the Sensors page says so and Open Settings opens the app's page.

## Upstream

- [ ] **Ask the Lexicon Community about our collections in calendar spaces** (club-events-calendar-collection, task 1.3). A club's events space is a `community.lexicon.calendar.collection` space that also holds `app.activitytracker.club.eventDetails`, `club.rsvpDetails` and the club's `com.atproto.label.record` labels, which the protocol allows and the type's declaration doesn't list. Ask on [tangled.org/lexicon.community/lexicons](https://tangled.org/lexicon.community/lexicons) whether that's welcome, and whether a breaking change to the type (its key or collections) is planned. Record the link and the answer, or that none came. An objection means revisiting the change's decision 1, whose fallback is going back to our own space type.
